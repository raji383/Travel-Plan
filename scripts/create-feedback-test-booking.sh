#!/usr/bin/env bash
set -Eeuo pipefail

# Create a disposable Travel, subscribe a Traveler, then prepare it for
# Feedback testing in the DEVELOPMENT database only.
# The current repository has no real payment transaction endpoint, so the
# script marks this one test subscription CONFIRMED directly in travel_db.

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd -- "$SCRIPT_DIR/.." && pwd)"
COMPOSE_FILE="${COMPOSE_FILE:-$ROOT_DIR/compose.dev.yaml}"
API_BASE_URL="${API_BASE_URL:-http://localhost:8081}"
API_BASE_URL="${API_BASE_URL%/}"

fail() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

[[ -f "$COMPOSE_FILE" ]] || fail "Compose file not found: $COMPOSE_FILE"
[[ "$(basename -- "$COMPOSE_FILE")" == "compose.dev.yaml" ]] || \
  fail "This test helper is restricted to compose.dev.yaml; refusing to touch another environment."

command -v curl >/dev/null 2>&1 || fail "curl is required."
command -v jq >/dev/null 2>&1 || fail "jq is required. Install it and retry."

if [[ -n "${CONTAINER_CLI:-}" ]]; then
  command -v "$CONTAINER_CLI" >/dev/null 2>&1 || fail "Container CLI not found: $CONTAINER_CLI"
elif command -v podman >/dev/null 2>&1; then
  CONTAINER_CLI=podman
elif command -v docker >/dev/null 2>&1; then
  CONTAINER_CLI=docker
else
  fail "Neither Podman nor Docker was found."
fi

compose() {
  "$CONTAINER_CLI" compose -f "$COMPOSE_FILE" "$@"
}

prompt_secret() {
  local prompt="$1" value
  read -r -s -p "$prompt" value
  printf '\n' >&2
  [[ -n "$value" ]] || fail "A token cannot be empty."
  value="${value#Bearer }"
  printf '%s' "$value"
}

MANAGER_TOKEN="${MANAGER_TOKEN:-}"
TRAVELER_TOKEN="${TRAVELER_TOKEN:-}"
[[ -n "$MANAGER_TOKEN" ]] || MANAGER_TOKEN="$(prompt_secret 'Paste a TRAVEL_MANAGER (or ADMIN) JWT: ')"
[[ -n "$TRAVELER_TOKEN" ]] || TRAVELER_TOKEN="$(prompt_secret 'Paste a TRAVELER JWT: ')"
MANAGER_TOKEN="${MANAGER_TOKEN#Bearer }"
TRAVELER_TOKEN="${TRAVELER_TOKEN#Bearer }"

api() {
  local method="$1" path="$2" token="$3" body="${4:-}"
  local tmp status
  tmp="$(mktemp)"

  if [[ -n "$body" ]]; then
    status="$(curl -sS -o "$tmp" -w '%{http_code}' \
      -X "$method" "$API_BASE_URL$path" \
      -H "Authorization: Bearer $token" \
      -H 'Content-Type: application/json' \
      -H 'Accept: application/json' \
      --data "$body")" || {
        cat "$tmp" >&2 || true
        rm -f "$tmp"
        fail "Network error calling $method $path"
      }
  else
    status="$(curl -sS -o "$tmp" -w '%{http_code}' \
      -X "$method" "$API_BASE_URL$path" \
      -H "Authorization: Bearer $token" \
      -H 'Accept: application/json')" || {
        cat "$tmp" >&2 || true
        rm -f "$tmp"
        fail "Network error calling $method $path"
      }
  fi

  if [[ ! "$status" =~ ^2[0-9][0-9]$ ]]; then
    printf 'Request failed: %s %s (HTTP %s)\n' "$method" "$path" "$status" >&2
    cat "$tmp" >&2
    printf '\n' >&2
    rm -f "$tmp"
    return 1
  fi

  cat "$tmp"
  rm -f "$tmp"
}

printf '\nThis will create a test Travel, book it, and update only that test\n'
printf 'subscription in the DEVELOPMENT Postgres database for Feedback testing.\n'
printf 'No real payment will be taken.\n\n'
read -r -p 'Continue? [y/N] ' confirm
[[ "$confirm" =~ ^[Yy]$ ]] || fail "Cancelled by user."

cd "$ROOT_DIR"
printf '\n[1/6] Checking the development database container...\n'
compose exec -T postgres sh -lc \
  'test -n "${TRAVEL_DB_PASSWORD:-}" && command -v psql >/dev/null' >/dev/null \
  || fail "Postgres is not running or TRAVEL_DB_PASSWORD is missing. Start the dev stack and check .env."

printf '[2/6] Creating a future-dated draft Travel...\n'
START_DATE="$(date -d '+10 days' +%F)"
END_DATE="$(date -d '+12 days' +%F)"
TRAVEL_TITLE="Feedback test $(date +%Y%m%d-%H%M%S)"
TRAVEL_BODY="$(jq -n \
  --arg title "$TRAVEL_TITLE" \
  --arg description 'Disposable test travel created by create-feedback-test-booking.sh' \
  --arg startDate "$START_DATE" \
  --arg endDate "$END_DATE" \
  '{title:$title, description:$description, startDate:$startDate, endDate:$endDate, basePrice:100.00}')"
TRAVEL_RESPONSE="$(api POST '/api/travels' "$MANAGER_TOKEN" "$TRAVEL_BODY")" \
  || fail "Could not create Travel. Use a valid TRAVEL_MANAGER or ADMIN token."
TRAVEL_ID="$(jq -er '.id' <<< "$TRAVEL_RESPONSE")" || fail "Travel response did not contain .id"
[[ "$TRAVEL_ID" =~ ^[0-9a-fA-F-]{36}$ ]] || fail "Unexpected Travel ID: $TRAVEL_ID"
printf '      Travel ID: %s\n' "$TRAVEL_ID"

printf '[3/6] Adding a destination and publishing the Travel...\n'
DESTINATION_BODY="$(jq -n \
  --arg city 'Marrakech' \
  --arg country 'Morocco' \
  --arg arrivalDate "$START_DATE" \
  --arg departureDate "$END_DATE" \
  '{city:$city, country:$country, arrivalDate:$arrivalDate, departureDate:$departureDate, position:0}')"
api POST "/api/travels/$TRAVEL_ID/destinations" "$MANAGER_TOKEN" "$DESTINATION_BODY" >/dev/null
api PATCH "/api/travels/$TRAVEL_ID/status" "$MANAGER_TOKEN" '{"status":"PUBLISHED"}' >/dev/null

printf '[4/6] Creating a Traveler subscription...\n'
SUBSCRIPTION_RESPONSE="$(api POST "/api/travels/$TRAVEL_ID/subscriptions" "$TRAVELER_TOKEN" '{}')" \
  || fail "Could not book the Travel. Check that the Traveler token has SUBSCRIPTION_CREATE and the Travel is published."
SUBSCRIPTION_ID="$(jq -er '.id' <<< "$SUBSCRIPTION_RESPONSE")" || fail "Subscription response did not contain .id"
[[ "$SUBSCRIPTION_ID" =~ ^[0-9a-fA-F-]{36}$ ]] || fail "Unexpected Subscription ID: $SUBSCRIPTION_ID"
printf '      Subscription ID: %s\n' "$SUBSCRIPTION_ID"
printf '      Initial status: %s\n' "$(jq -r '.status // "unknown"' <<< "$SUBSCRIPTION_RESPONSE")"

printf '[5/6] Preparing this test booking for Feedback eligibility...\n'
printf '      The repository currently has no real payment transaction endpoint.\n'
printf '      Applying a test-only CONFIRMED status and past travel dates in travel_db.\n'

# Verify UUIDs before interpolating them into SQL.
[[ "$TRAVEL_ID" =~ ^[0-9a-fA-F-]{36}$ ]] || fail "Invalid Travel UUID."
[[ "$SUBSCRIPTION_ID" =~ ^[0-9a-fA-F-]{36}$ ]] || fail "Invalid Subscription UUID."

compose exec -T postgres sh -lc \
  'PGPASSWORD="$TRAVEL_DB_PASSWORD" psql -v ON_ERROR_STOP=1 -U travel_user -d travel_db' <<SQL
BEGIN;
UPDATE travel
   SET start_date = CURRENT_DATE - 5,
       end_date   = CURRENT_DATE - 2,
       status     = 'PUBLISHED'
 WHERE id = '$TRAVEL_ID'::uuid;

UPDATE subscription
   SET status       = 'CONFIRMED',
       payment_id   = 'TEST-MANUAL-$SUBSCRIPTION_ID',
       confirmed_at = CURRENT_TIMESTAMP,
       expires_at   = NULL
 WHERE id = '$SUBSCRIPTION_ID'::uuid
   AND travel_id = '$TRAVEL_ID'::uuid
   AND status = 'PENDING_PAYMENT';

DO \$\$
DECLARE
  travel_rows integer;
  subscription_rows integer;
BEGIN
  SELECT COUNT(*) INTO travel_rows
    FROM travel
   WHERE id = '$TRAVEL_ID'::uuid
     AND status = 'PUBLISHED'
     AND end_date < CURRENT_DATE;

  SELECT COUNT(*) INTO subscription_rows
    FROM subscription
   WHERE id = '$SUBSCRIPTION_ID'::uuid
     AND travel_id = '$TRAVEL_ID'::uuid
     AND status = 'CONFIRMED'
     AND payment_id = 'TEST-MANUAL-$SUBSCRIPTION_ID';

  IF travel_rows <> 1 OR subscription_rows <> 1 THEN
    RAISE EXCEPTION 'Feedback test preparation failed (travel rows %, subscription rows %)',
      travel_rows, subscription_rows;
  END IF;
END
\$\$;
COMMIT;
SQL

printf '[6/6] Verifying the booking through the API...\n'
VERIFY_SUBSCRIPTION="$(api GET "/api/subscriptions/$SUBSCRIPTION_ID" "$TRAVELER_TOKEN")" \
  || fail "DB setup completed, but subscription API verification failed."
VERIFY_STATUS="$(jq -r '.status // empty' <<< "$VERIFY_SUBSCRIPTION")"
[[ "$VERIFY_STATUS" == 'CONFIRMED' ]] || fail "Expected CONFIRMED subscription, got: ${VERIFY_STATUS:-empty}"
api GET "/api/feedback/travels/$TRAVEL_ID" "$TRAVELER_TOKEN" >/dev/null \
  || fail "Subscription is confirmed, but Feedback API verification failed."

printf '\nSUCCESS: Test booking is ready for Feedback.\n'
printf 'Travel ID:       %s\n' "$TRAVEL_ID"
printf 'Subscription ID: %s\n' "$SUBSCRIPTION_ID"
printf 'Subscription:    CONFIRMED (test-only DB setup; no payment was made)\n'
printf 'Travel dates:    %s to %s (past dates; status remains PUBLISHED for Traveler access)\n' \
  "$(date -d '5 days ago' +%F)" "$(date -d '2 days ago' +%F)"
printf '\nNow sign in to Angular as the Traveler used above and open:\n'
printf '  /travels/%s\n' "$TRAVEL_ID"
printf 'The Feedback form should now be eligible. Submit the feedback from the UI.\n'
printf '\nNote: use this only in development. Do not run against production data.\n'
