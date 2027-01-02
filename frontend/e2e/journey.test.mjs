import assert from 'node:assert/strict';
import test from 'node:test';

const apiUrl = new URL(process.env.E2E_API_URL ?? 'http://127.0.0.1:8081/');

const sleep = (milliseconds) => new Promise((resolve) => setTimeout(resolve, milliseconds));

async function apiRequest(path, token, options = {}) {
  const headers = new Headers(options.headers);
  if (token) headers.set('Authorization', `Bearer ${token}`);
  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const response = await fetch(new URL(path, apiUrl), {
    ...options,
    headers,
    signal: AbortSignal.timeout(15_000),
  });

  const text = await response.text();
  let body = null;
  if (text) {
    try {
      body = JSON.parse(text);
    } catch {
      body = text;
    }
  }

  return { response, body };
}

async function jsonRequest(path, token, options = {}) {
  const requestOptions = {
    ...options,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
  };

  for (let attempt = 0; attempt < 20; attempt += 1) {
    const result = await apiRequest(path, token, requestOptions);
    if (![502, 503, 504].includes(result.response.status) || attempt === 19) {
      return result;
    }
    await sleep(250);
  }
}

async function register(username, email, password) {
  return jsonRequest('/api/auth/register', null, {
    method: 'POST',
    body: {
      username,
      password,
      confirmPassword: password,
      email,
      lastName: 'Journey',
      phone: '+212600000001',
    },
  });
}

async function login(username, password) {
  const { response, body } = await jsonRequest('/api/auth/login', null, {
    method: 'POST',
    body: { username, password },
  });
  assert.equal(response.status, 200, `Login failed for ${username}: ${JSON.stringify(body)}`);
  assert.ok(body.token, 'Login response did not contain a token');
  return body.token;
}

function tokenRole(token) {
  const payload = token.split('.')[1];
  const json = Buffer.from(payload.replace(/-/g, '+').replace(/_/g, '/'), 'base64').toString('utf8');
  return JSON.parse(json).role;
}

async function retrySearch(path, predicate, token, attempts = 12) {
  let last = null;
  for (let attempt = 0; attempt < attempts; attempt += 1) {
    const result = await apiRequest(path, token);
    last = result;
    if (result.response.status === 200 && predicate(result.body)) return result.body;
    await sleep(500);
  }
  return last?.body;
}

function dateAfterDays(days) {
  const date = new Date();
  date.setUTCDate(date.getUTCDate() + days);
  return date.toISOString().slice(0, 10);
}

test('one dev-stack journey covers manager, travel, booking, and admin flows', async () => {
  const adminEmail = process.env.E2E_ADMIN_EMAIL;
  const adminPassword = process.env.E2E_ADMIN_PASSWORD;
  assert.ok(adminEmail, 'Set E2E_ADMIN_EMAIL to run this stack journey');
  assert.ok(adminPassword, 'Set E2E_ADMIN_PASSWORD to run this stack journey');

  const timestamp = Date.now();
  const password = 'E2E-Travel-Plan-123!';
  const managerUsername = `e2emgr${timestamp}`.slice(0, 30);
  const managerEmail = `e2e-manager-${timestamp}@e2e.test`;
  const travelerUsername = `e2etrv${timestamp}`.slice(0, 30);
  const travelerEmail = `e2e-traveler-${timestamp}@e2e.test`;

  const managerRegistration = await register(managerUsername, managerEmail, password);
  assert.equal(managerRegistration.response.status, 201, JSON.stringify(managerRegistration.body));

  const managerTravelerToken = await login(managerEmail, password);
  assert.equal(tokenRole(managerTravelerToken), 'TRAVELER');

  const roleRequest = await jsonRequest('/api/traveler/role-request', managerTravelerToken, {
    method: 'POST',
  });
  assert.equal(roleRequest.response.status, 201, JSON.stringify(roleRequest.body));

  const adminToken = await login(adminEmail, adminPassword);
  assert.equal(tokenRole(adminToken), 'ADMIN');

  const requests = await apiRequest('/api/users/role-requests', adminToken);
  assert.equal(requests.response.status, 200, JSON.stringify(requests.body));
  const matchingRequest = requests.body.find((request) => request.email === managerEmail);
  assert.ok(matchingRequest, `No role request found for ${managerEmail}`);

  const approved = await jsonRequest(`/api/users/role-requests/${matchingRequest.id}/approve`, adminToken, {
    method: 'POST',
  });
  assert.equal(approved.response.status, 200, JSON.stringify(approved.body));

  const managerToken = await login(managerEmail, password);
  assert.equal(tokenRole(managerToken), 'TRAVEL_MANAGER');

  const gateways = await apiRequest('/api/payment-gateway', adminToken);
  assert.equal(gateways.response.status, 200, JSON.stringify(gateways.body));
  const paypalGateway = gateways.body.find((gateway) => gateway.provider === 'PAYPAL');
  if (paypalGateway) {
    const gatewayUpdate = await jsonRequest(`/api/payment-gateway/${paypalGateway.id}`, adminToken, {
      method: 'PUT',
      body: {
        provider: 'PAYPAL',
        displayName: 'PayPal Sandbox',
        environment: 'SANDBOX',
        enabled: true,
      },
    });
    assert.equal(gatewayUpdate.response.status, 200, JSON.stringify(gatewayUpdate.body));
  } else {
    const gatewayCreate = await jsonRequest('/api/payment-gateway', adminToken, {
      method: 'POST',
      body: {
        provider: 'PAYPAL',
        displayName: 'PayPal Sandbox',
        environment: 'SANDBOX',
        enabled: true,
      },
    });
    assert.equal(gatewayCreate.response.status, 201, JSON.stringify(gatewayCreate.body));
  }

  const payout = await jsonRequest('/api/users/me/paypal-email', managerToken, {
    method: 'PUT',
    body: { paypalEmail: managerEmail },
  });
  assert.equal(payout.response.status, 200, JSON.stringify(payout.body));

  const startDate = dateAfterDays(45);
  const endDate = dateAfterDays(48);
  const title = `E2E Journey ${timestamp}`;
  const created = await jsonRequest('/api/travels', managerToken, {
    method: 'POST',
    body: {
      title,
      description: 'A complete API journey created by the E2E stack test.',
      startDate,
      endDate,
      basePrice: 1200,
      discountPercent: 0,
    },
  });
  assert.equal(created.response.status, 201, JSON.stringify(created.body));
  const travelId = created.body.id;

  const destination = await jsonRequest(`/api/travels/${travelId}/destinations`, managerToken, {
    method: 'POST',
    body: {
      city: 'Marrakech',
      country: 'Morocco',
      arrivalDate: startDate,
      departureDate: endDate,
      position: 1,
    },
  });
  assert.equal(destination.response.status, 201, JSON.stringify(destination.body));

  const published = await jsonRequest(`/api/travels/${travelId}/status`, managerToken, {
    method: 'PATCH',
    body: { status: 'PUBLISHED' },
  });
  assert.equal(published.response.status, 200, JSON.stringify(published.body));

  const publicTravels = await retrySearch(
    `/api/travels?q=${encodeURIComponent(title)}&status=PUBLISHED`,
    (body) => body?.content?.some((travel) => travel.id === travelId),
    managerToken,
    30,
  );
  assert.ok(publicTravels?.content?.some((travel) => travel.id === travelId), 'Published travel was not returned by GET /api/travels');

  await retrySearch(
    `/api/travels/suggestions?q=${encodeURIComponent(title)}`,
    (body) => Array.isArray(body) && body.some((item) => JSON.stringify(item).includes(title)),
    managerToken,
    30,
  );

  const travelerRegistration = await register(travelerUsername, travelerEmail, password);
  assert.equal(travelerRegistration.response.status, 201, JSON.stringify(travelerRegistration.body));
  const travelerToken = await login(travelerEmail, password);

  const subscription = await jsonRequest(`/api/travels/${travelId}/subscriptions`, travelerToken, {
    method: 'POST',
  });
  assert.equal(subscription.response.status, 201, JSON.stringify(subscription.body));
  const subscriptionId = subscription.body.id;

  const payment = await jsonRequest('/api/payments', travelerToken, {
    method: 'POST',
    body: {
      subscriptionId,
      method: 'PAYPAL',
      provider: 'PAYPAL',
    },
  });
  assert.equal(payment.response.status, 201, JSON.stringify(payment.body));
  assert.ok(payment.body.approveUrl, 'PayPal payment did not return an approval URL');

  const cancelled = await jsonRequest(`/api/subscriptions/${subscriptionId}/cancel`, travelerToken, {
    method: 'POST',
  });
  assert.equal(cancelled.response.status, 200, JSON.stringify(cancelled.body));
  assert.equal(cancelled.body.status, 'CANCELLED');

  const cancelledLookup = await apiRequest(`/api/subscriptions/${subscriptionId}`, travelerToken);
  assert.equal(cancelledLookup.response.status, 200, JSON.stringify(cancelledLookup.body));
  assert.equal(cancelledLookup.body.status, 'CANCELLED');

  const travelerCreate = await jsonRequest('/api/travels', travelerToken, {
    method: 'POST',
    body: {
      title: `Forbidden ${timestamp}`,
      description: 'This request must be denied.',
      startDate,
      endDate,
      basePrice: 100,
      discountPercent: 0,
    },
  });
  assert.equal(travelerCreate.response.status, 403, JSON.stringify(travelerCreate.body));

  const draftQuery = await apiRequest('/api/travels?status=DRAFT', travelerToken);
  assert.equal(draftQuery.response.status, 200, JSON.stringify(draftQuery.body));
  assert.ok(!draftQuery.body.content?.some((travel) => travel.title?.startsWith('Forbidden ')), 'Traveler can see forbidden draft travel');

  const managerRankings = await apiRequest('/api/travels/admin/rankings', managerToken);
  assert.equal(managerRankings.response.status, 403, JSON.stringify(managerRankings.body));

  const rankings = await apiRequest('/api/travels/admin/rankings', adminToken);
  assert.equal(rankings.response.status, 200, JSON.stringify(rankings.body));
  assert.ok(rankings.body.some((travel) => travel.travelId === travelId), 'New travel was not returned in admin rankings');

  const paymentOverview = await apiRequest('/api/payments/admin/overview', adminToken);
  assert.equal(paymentOverview.response.status, 200, JSON.stringify(paymentOverview.body));
});
