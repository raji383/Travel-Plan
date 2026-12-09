#!/usr/bin/env python3
"""Generate representative API traffic and verify monitoring and request correlation.

Run from the repository root with:
  python3 scripts/monitoring_smoke_test.py

The script uses a fresh admin login from .env (or TEST_JWT), exercises CRUD
against uniquely named temporary records, and removes those records afterward.
It sends a known request ID and W3C trace ID through the gateway to Travel and
verifies both IDs are searchable in both services' Loki logs. It never prints
credentials, tokens, or response bodies.
"""

from __future__ import annotations

import argparse
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid
from datetime import date, timedelta
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]


def read_env_file(path: Path) -> dict[str, str]:
    values: dict[str, str] = {}
    if not path.exists():
        return values
    for raw_line in path.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        value = value.strip().strip("'\"")
        values[key.strip()] = value
    return values


ENV = {**read_env_file(ROOT / ".env"), **os.environ}


class SmokeTest:
    def __init__(self, base_url: str, timeout: float) -> None:
        self.base_url = base_url.rstrip("/")
        self.timeout = timeout
        self.passed = 0
        self.failed = 0
        self.skipped = 0
        self.auth: str | None = None
        self.marker = f"monitoring-smoke-{uuid.uuid4()}"
        self.correlation_id: str | None = None
        self.trace_id: str | None = None
        self.temp_user_id: str | None = None
        self.temp_payment_id: str | None = None
        self.temp_travel_id: str | None = None
        self.temp_destination_id: str | None = None
        self.temp_activity_id: str | None = None
        self.temp_accommodation_id: str | None = None
        self.temp_transportation_id: str | None = None

    def call(self, method: str, path: str, *, body=None, authenticated=True,
             token: str | None = None, base_url: str | None = None,
             request_id: str | None = None, traceparent: str | None = None):
        url = (base_url or self.base_url).rstrip("/") + path
        headers = {"Accept": "application/json", "User-Agent": "travel-plan-monitoring-smoke-test"}
        if body is not None:
            headers["Content-Type"] = "application/json"
        if request_id:
            headers["X-Request-ID"] = request_id
        if traceparent:
            headers["traceparent"] = traceparent
        bearer = token if token is not None else (self.auth if authenticated else None)
        if bearer:
            headers["Authorization"] = f"Bearer {bearer}"
        data = json.dumps(body).encode("utf-8") if body is not None else None
        req = urllib.request.Request(url, data=data, headers=headers, method=method)
        try:
            with urllib.request.urlopen(req, timeout=self.timeout) as response:
                raw = response.read()
                status = response.status
        except urllib.error.HTTPError as exc:
            raw = exc.read()
            status = exc.code
        except (urllib.error.URLError, TimeoutError, OSError) as exc:
            return None, None, str(exc)
        try:
            parsed = json.loads(raw.decode("utf-8")) if raw else None
        except (UnicodeDecodeError, json.JSONDecodeError):
            parsed = None
        return status, parsed, None

    def check(self, name: str, method: str, path: str, expected,
              *, body=None, authenticated=True, token=None, base_url=None,
              request_id=None, traceparent=None):
        status, payload, error = self.call(method, path, body=body,
                                           authenticated=authenticated, token=token,
                                           base_url=base_url, request_id=request_id,
                                           traceparent=traceparent)
        ok = status in expected if isinstance(expected, tuple) else status == expected
        if error:
            detail = "connection failed"
        else:
            detail = f"HTTP {status}"
        if ok:
            self.passed += 1
            print(f"PASS {name}: {detail}")
        else:
            self.failed += 1
            wanted = ",".join(map(str, expected)) if isinstance(expected, tuple) else str(expected)
            print(f"FAIL {name}: got {detail}; expected HTTP {wanted}")
        return status, payload, ok

    def authenticate(self) -> bool:
        supplied = ENV.get("TEST_JWT", "").strip()
        if supplied:
            status, _, _ = self.call("GET", "/api/payment-gateway", token=supplied)
            if status == 200:
                self.auth = supplied
                print("PASS authentication: TEST_JWT accepted")
                self.passed += 1
                return True
            print(f"INFO TEST_JWT was not accepted (HTTP {status}); trying .env admin login")

        email = ENV.get("ADMIN_EMAIL", "").strip()
        password = ENV.get("ADMIN_PASSWORD", "")
        if not email or not password:
            self.failed += 1
            print("FAIL authentication: set TEST_JWT or ADMIN_EMAIL and ADMIN_PASSWORD in .env")
            return False
        status, payload, error = self.call(
            "POST", "/api/auth/login", authenticated=False,
            body={"username": email, "password": password})
        token = payload.get("token") if isinstance(payload, dict) else None
        if status == 200 and token:
            self.auth = token
            self.passed += 1
            print("PASS authentication: admin login succeeded (token hidden)")
            return True
        self.failed += 1
        print(f"FAIL authentication: login returned HTTP {status if status is not None else 'unreachable'}")
        if error:
            print("  Check API_BASE_URL and confirm the API gateway is running.")
        return False

    def public_and_auth_cases(self) -> None:
        self.check("Gateway readiness", "GET", "/actuator/health/readiness", 200,
                   authenticated=False)
        self.check("Travel list rejects missing JWT", "GET", "/api/travels?page=0&size=5", 401,
                   authenticated=False)
        self.check("Missing JWT is rejected", "GET", "/api/payment-gateway", 401,
                   authenticated=False)
        self.check("Invalid JWT is rejected", "GET", "/api/payment-gateway", 401,
                   token="invalid.smoke.test")

        if not self.auth:
            self.skipped += 6
            print("SKIP authenticated API checks: no valid admin token")
            return
        self.check("Admin can list travels", "GET", "/api/travels?page=0&size=5", 200)
        self.check("Bad travel id produces a client error", "GET",
                   f"/api/travels/{self.marker}", (400, 404))
        self.check("Admin can list payment methods", "GET", "/api/payment-gateway", 200)
        self.check("Admin can list users", "GET", "/api/users", 200)
        self.check("Invalid payment payload returns validation error", "POST",
                   "/api/payment-gateway", (400, 422), body={})
        self.check("Invalid travel payload returns validation error", "POST",
                   "/api/travels", (400, 422), body={})

    def correlation_case(self) -> None:
        if not self.auth:
            self.skipped += 1
            print("SKIP request correlation check: no valid admin token")
            return

        self.correlation_id = f"smoke-{uuid.uuid4()}"
        self.trace_id = uuid.uuid4().hex
        parent_span_id = uuid.uuid4().hex[:16]
        self.check(
            "Travel request accepts known request and trace IDs",
            "GET",
            "/api/travels?page=0&size=5",
            200,
            token=self.auth,
            request_id=self.correlation_id,
            traceparent=f"00-{self.trace_id}-{parent_span_id}-01",
        )
        print(f"Search IDs for Grafana: request_id={self.correlation_id} trace_id={self.trace_id}")

    def crud_cases(self) -> None:
        if not self.auth:
            self.skipped += 3
            print("SKIP CRUD cases: no valid admin token")
            return

        # Payment gateway CRUD: the test record is uniquely named and deleted below.
        status, payment, ok = self.check(
            "Create temporary payment method", "POST", "/api/payment-gateway", 201,
            body={"provider": "STRIPE", "displayName": self.marker,
                  "environment": "SANDBOX", "enabled": True})
        if ok and isinstance(payment, dict) and payment.get("id"):
            self.temp_payment_id = str(payment["id"])
            path = f"/api/payment-gateway/{self.temp_payment_id}"
            self.check("Read temporary payment method", "GET", path, 200)
            self.check("Update temporary payment method", "PUT", path, 200,
                       body={"provider": "PAYPAL", "displayName": self.marker + "-updated",
                             "environment": "SANDBOX", "enabled": False})

        # User CRUD uses a disposable non-admin account; never touches the configured admin.
        suffix = uuid.uuid4().hex[:10]
        email = f"{self.marker}-{suffix}@example.invalid"
        username = f"smoke-{suffix}"
        password = f"Smoke-{uuid.uuid4().hex[:16]}!"
        status, user, ok = self.check(
            "Create temporary user", "POST", "/api/users", 201,
            body={"username": username, "email": email, "password": password,
                  "confirmPassword": password, "lastName": "Test", "phone": "0000000000",
                  "role": "USER"})
        if ok and isinstance(user, dict) and user.get("id"):
            self.temp_user_id = str(user["id"])
            user_path = f"/api/users/{self.temp_user_id}"
            self.check("Read temporary user", "GET", user_path, 200)
            self.check("Update temporary user", "PUT", user_path, 200,
                       body={"username": username + "x", "email": email,
                             "lastName": "Updated", "phone": "0000000000", "role": "USER"})

        # Travel and related entities exercise the travel service request paths.
        start = date.today() + timedelta(days=10)
        end = start + timedelta(days=3)
        status, travel, ok = self.check(
            "Create temporary travel", "POST", "/api/travels", 201,
            body={"title": self.marker, "description": "Monitoring smoke test",
                  "startDate": start.isoformat(), "endDate": end.isoformat(),
                  "basePrice": 100.00, "discountPercent": 0})
        if ok and isinstance(travel, dict) and travel.get("id"):
            self.temp_travel_id = str(travel["id"])
            travel_path = f"/api/travels/{self.temp_travel_id}"
            self.check("Read temporary travel", "GET", travel_path, 200)
            self.check("Update temporary travel", "PUT", travel_path, 200,
                       body={"title": self.marker + " updated", "description": "Updated",
                             "startDate": start.isoformat(), "endDate": end.isoformat(),
                             "basePrice": 101.00})

            status, destination, dest_ok = self.check(
                "Create temporary destination", "POST",
                f"{travel_path}/destinations", 201,
                body={"city": "Smoke City", "country": "Test", "position": 0})
            if dest_ok and isinstance(destination, dict) and destination.get("id"):
                self.temp_destination_id = str(destination["id"])
                dest_id = self.temp_destination_id
                self.check("Update temporary destination", "PUT",
                           f"/api/travels/{dest_id}/destinations", 200,
                           body={"city": "Updated City", "country": "Test", "position": 0})

                status, activity, activity_ok = self.check(
                    "Create temporary activity", "POST",
                    f"/api/travels/{dest_id}/activities", 201,
                    body={"name": self.marker, "description": "Smoke test",
                          "price": 10.00, "optional": False})
                if activity_ok and isinstance(activity, dict) and activity.get("id"):
                    self.temp_activity_id = str(activity["id"])
                    activity_id = self.temp_activity_id
                    self.check("Update temporary activity", "PUT",
                               f"/api/travels/{activity_id}/activities", 200,
                               body={"name": self.marker + " updated", "description": "Updated",
                                     "price": 12.00, "optional": False})

                status, accommodation, accommodation_ok = self.check(
                    "Create temporary accommodation", "POST",
                    f"/api/travels/{dest_id}/accommodations", 201,
                    body={"name": self.marker, "address": "Test address", "price": 50.00})
                if accommodation_ok and isinstance(accommodation, dict) and accommodation.get("id"):
                    self.temp_accommodation_id = str(accommodation["id"])
                    accommodation_id = self.temp_accommodation_id
                    self.check("Update temporary accommodation", "PUT",
                               f"/api/travels/{accommodation_id}/accommodations", 200,
                               body={"name": self.marker + " updated", "address": "Updated",
                                     "price": 55.00})

            status, transport, transport_ok = self.check(
                "Create temporary transportation", "POST",
                f"{travel_path}/transportations", 201,
                body={"type": "FLIGHT", "origin": "AAA", "destination": "BBB",
                      "price": 25.00})
            if transport_ok and isinstance(transport, dict) and transport.get("id"):
                self.temp_transportation_id = str(transport["id"])
                transport_id = self.temp_transportation_id
                self.check("Update temporary transportation", "PUT",
                           f"/api/travels/{transport_id}/transportations", 200,
                           body={"type": "FLIGHT", "origin": "AAA", "destination": "CCC",
                                 "price": 30.00})

    def cleanup(self) -> None:
        if not self.auth:
            return
        records = [
            ("temporary activity cleanup", "DELETE", f"/api/travels/{self.temp_activity_id}/activities", 204),
            ("temporary accommodation cleanup", "DELETE", f"/api/travels/{self.temp_accommodation_id}/accommodations", 204),
            ("temporary transportation cleanup", "DELETE", f"/api/travels/{self.temp_transportation_id}/transportations", 204),
            ("temporary destination cleanup", "DELETE", f"/api/travels/{self.temp_destination_id}/destinations", 204),
            ("temporary travel cleanup", "DELETE", f"/api/travels/{self.temp_travel_id}", (200, 204)),
            ("temporary payment method cleanup", "DELETE", f"/api/payment-gateway/{self.temp_payment_id}", 204),
            ("temporary user cleanup", "DELETE", f"/api/users/{self.temp_user_id}", 204),
        ]
        for name, method, path, expected in records:
            if "None" not in path:
                self.check(name, method, path, expected)

    def monitoring_cases(self, loki_url: str, prometheus_url: str,
                         grafana_url: str, wait_seconds: int) -> None:
        self.check("Grafana health", "GET", "/api/health", 200,
                   authenticated=False, base_url=grafana_url)
        self.check("Prometheus ready", "GET", "/-/ready", 200,
                   authenticated=False, base_url=prometheus_url)
        status, targets, ok = self.check("Prometheus has scrape targets", "GET",
                                         "/api/v1/targets", 200,
                                         authenticated=False, base_url=prometheus_url)
        if ok:
            active_targets = (
                targets.get("data", {}).get("activeTargets", [])
                if isinstance(targets, dict) else []
            )
            target_health = {
                target.get("labels", {}).get("job", ""): target.get("health")
                for target in active_targets
            }
            expected_targets = {"api-gateway", "eureka", "users", "travel", "payment"}
            unhealthy = {
                job for job in expected_targets
                if target_health.get(job) != "up"
            }
            if not unhealthy:
                self.passed += 1
                print("PASS all five application Prometheus targets are UP")
            else:
                self.failed += 1
                print("FAIL Prometheus targets are missing or down: " + ", ".join(sorted(unhealthy)))
        self.check("Loki ready", "GET", "/ready", 200,
                   authenticated=False, base_url=loki_url)
        self.check("Loki exposes labels", "GET", "/loki/api/v1/labels", 200,
                   authenticated=False, base_url=loki_url)
        status, service_labels, ok = self.check(
            "Loki exposes Compose service labels", "GET",
            "/loki/api/v1/label/service/values", 200,
            authenticated=False, base_url=loki_url)
        if ok:
            values = set(service_labels.get("data", [])) if isinstance(service_labels, dict) else set()
            expected = {"api-gateway", "users", "travel", "payment", "eureka"}
            missing = expected - values
            if not missing:
                self.passed += 1
                print("PASS Loki has service labels for all five application containers")
            else:
                self.failed += 1
                print("FAIL Loki is missing service labels for: " + ", ".join(sorted(missing)))

        if not self.correlation_id or not self.trace_id:
            self.skipped += 2
            print("SKIP Loki cross-service correlation checks: no correlated API request was sent")
        else:
            expected_services = {"api-gateway", "travel"}
            for field, identifier in (("request_id", self.correlation_id),
                                      ("trace_id", self.trace_id)):
                term = f'"{field}":"{identifier}"'
                query = (
                    '{service=~"^(api-gateway|travel)$"} '
                    '|= "http_request_completed" '
                    f'|= {json.dumps(term)}'
                )
                deadline = time.monotonic() + wait_seconds
                observed_services: set[str] = set()
                last_status = None
                while time.monotonic() <= deadline:
                    end_ns = int(time.time() * 1_000_000_000)
                    encoded = urllib.parse.urlencode({
                        "query": query,
                        "start": str(end_ns - max(wait_seconds, 60) * 1_000_000_000),
                        "end": str(end_ns),
                        "limit": "100",
                        "direction": "backward",
                    })
                    status, payload, _ = self.call(
                        "GET", "/loki/api/v1/query_range?" + encoded,
                        authenticated=False, base_url=loki_url)
                    last_status = status
                    if status == 200 and isinstance(payload, dict):
                        results = payload.get("data", {}).get("result", [])
                        observed_services.update(
                            stream.get("stream", {}).get("service", "")
                            for stream in results
                            if stream.get("values")
                        )
                        if expected_services.issubset(observed_services):
                            break
                    time.sleep(2)
                missing = expected_services - observed_services
                if not missing:
                    self.passed += 1
                    print(f"PASS Loki finds {field} in gateway and travel logs")
                else:
                    self.failed += 1
                    print(f"FAIL Loki did not find {field} in: {', '.join(sorted(missing))} "
                          f"(last HTTP {last_status}); check header propagation and Alloy ingestion")

        prom_query = urllib.parse.urlencode({
            "query": 'sum by (job) (http_server_requests_seconds_count{job=~"api-gateway|users|travel|payment"})'
        })
        sample_value = None
        observed_jobs: set[str] = set()
        deadline = time.monotonic() + wait_seconds
        status = None
        while time.monotonic() <= deadline:
            status, payload, error = self.call("GET", "/api/v1/query?" + prom_query,
                                               authenticated=False, base_url=prometheus_url)
            if status == 200 and isinstance(payload, dict):
                result = payload.get("data", {}).get("result", [])
                if result:
                    observed_jobs = {item.get("metric", {}).get("job", "") for item in result}
                    sample_value = sum(float(item.get("value", [None, "0"])[1]) for item in result)
                    if observed_jobs.issuperset({"api-gateway", "users", "travel", "payment"}):
                        break
            time.sleep(2)
        if (sample_value is not None and sample_value > 0
                and observed_jobs.issuperset({"api-gateway", "users", "travel", "payment"})):
            self.passed += 1
            print("PASS Prometheus has HTTP request metrics for gateway, users, travel, and payment "
                  f"(counter total: {sample_value:g})")
        else:
            self.failed += 1
            missing = {"api-gateway", "users", "travel", "payment"} - observed_jobs
            print(f"FAIL Prometheus is missing request metrics for {', '.join(sorted(missing))} "
                  f"(HTTP {status}); check traffic, Actuator exposure, and scrape targets")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-url", default=ENV.get("API_BASE_URL", "http://127.0.0.1:8081"),
                        help="API gateway base URL (default: API_BASE_URL or localhost:8081)")
    parser.add_argument("--loki-url", default=ENV.get("LOKI_URL", "http://127.0.0.1:3100"))
    parser.add_argument("--prometheus-url", default=ENV.get("PROMETHEUS_URL", "http://127.0.0.1:9090"))
    parser.add_argument("--grafana-url", default=ENV.get("GRAFANA_URL", "http://127.0.0.1:3000"))
    parser.add_argument("--timeout", type=float, default=5.0)
    parser.add_argument("--log-wait", type=int, default=30,
                        help="Seconds to wait for this run's request to appear in Loki")
    args = parser.parse_args()

    test = SmokeTest(args.base_url, args.timeout)
    print(f"API: {args.base_url} | marker: {test.marker}")
    test.authenticate()
    test.public_and_auth_cases()
    test.correlation_case()
    test.crud_cases()
    test.cleanup()
    test.monitoring_cases(args.loki_url, args.prometheus_url, args.grafana_url,
                          max(args.log_wait, 0))
    if test.trace_id:
        print("Grafana: select Service=All, paste either printed ID into Search request / trace ID, "
              "then use Method, HTTP status, Log level, and Min duration filters.")
    print(f"\nResult: {test.passed} passed, {test.failed} failed, {test.skipped} skipped")
    if test.failed:
        print("A failed connection to a monitoring endpoint can mean that its host port is not published.")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
