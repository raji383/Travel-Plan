import assert from 'node:assert/strict';
import test from 'node:test';

const frontendUrl = new URL(
  process.env.E2E_FRONTEND_URL ?? 'http://127.0.0.1:4200/',
);
const apiUrl = new URL(process.env.E2E_API_URL ?? 'http://127.0.0.1:8081/');

const apiRequest = (path, options = {}) =>
  fetch(new URL(path, apiUrl), {
    ...options,
    signal: AbortSignal.timeout(10_000),
  });

test('frontend serves the login route', async () => {
  const response = await fetch(new URL('/login', frontendUrl), {
    signal: AbortSignal.timeout(10_000),
  });

  assert.equal(response.status, 200);
  assert.match(response.headers.get('content-type') ?? '', /text\/html/i);
});

test('invalid credentials return a generic authentication error', async () => {
  const response = await apiRequest('/api/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      username: 'qa-notfound@example.test',
      password: 'BadPass123!',
    }),
  });
  const body = await response.json();

  assert.equal(response.status, 401);
  assert.equal(body.message, 'Invalid email or password');
  assert.equal('token' in body, false);
});

test('gateway rejects unauthenticated and client-forged identity requests', async (t) => {
  const cases = [
    {
      name: 'user collection without a token',
      path: '/api/users',
      headers: {},
    },
    {
      name: 'current user without a token',
      path: '/api/auth/me',
      headers: {},
    },
    {
      name: 'client-supplied admin identity headers',
      path: '/api/users',
      headers: {
        'X-Authenticated-User-Id': 'e2e-user',
        'X-Authenticated-Role': 'ADMIN',
      },
    },
    {
      name: 'invalid bearer token',
      path: '/api/users',
      headers: { Authorization: 'Bearer invalid' },
    },
  ];

  for (const scenario of cases) {
    await t.test(scenario.name, async () => {
      const response = await apiRequest(scenario.path, {
        headers: scenario.headers,
      });
      const body = await response.json();

      assert.equal(response.status, 401);
      assert.equal(body.code, 'UNAUTHORIZED');
    });
  }
});
