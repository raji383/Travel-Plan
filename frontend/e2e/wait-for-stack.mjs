import { readFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const workspaceRoot = path.resolve(here, '../..');

export function loadDevEnv() {
  return readFile(path.join(workspaceRoot, '.env'), 'utf8').then((text) => {
    for (const line of text.split(/\r?\n/)) {
      const match = line.match(/^([A-Z][A-Z0-9_]*)=(.*)$/);
      if (!match) continue;
      const [, name, rawValue] = match;
      if (process.env[name] === undefined) {
        let value = rawValue.trim();
        if ((value.startsWith('"') && value.endsWith('"'))
          || (value.startsWith("'") && value.endsWith("'"))) {
          value = value.slice(1, -1);
        }
        process.env[name] = value;
      }
    }

    process.env.E2E_API_URL ??= 'http://127.0.0.1:8081/';
    process.env.E2E_FRONTEND_URL ??= 'http://127.0.0.1:4201/';
    process.env.E2E_ADMIN_EMAIL ??= process.env.ADMIN_EMAIL;
    process.env.E2E_ADMIN_PASSWORD ??= process.env.ADMIN_PASSWORD;
  });
}

const sleep = (milliseconds) => new Promise((resolve) => setTimeout(resolve, milliseconds));

async function isReady(url) {
  try {
    const response = await fetch(url, { signal: AbortSignal.timeout(3_000) });
    return response.ok;
  } catch {
    return false;
  }
}

async function waitForUrl(name, url, timeoutMilliseconds) {
  const deadline = Date.now() + timeoutMilliseconds;
  while (Date.now() < deadline) {
    if (await isReady(url)) return;
    await sleep(500);
  }
  throw new Error(`Timed out waiting for ${name}: ${url}`);
}

async function waitForEurekaApp(appName, eurekaUrl, timeoutMilliseconds) {
  const deadline = Date.now() + timeoutMilliseconds;
  while (Date.now() < deadline) {
    try {
      const response = await fetch(`${eurekaUrl}/apps/${appName}`, {
        headers: { Accept: 'application/xml' },
        signal: AbortSignal.timeout(3_000),
      });
      if (response.ok) {
        const xml = await response.text();
        if (/<status>UP<\/status>/.test(xml)) return;
      }
    } catch {
      // Eureka may still be starting.
    }
    await sleep(500);
  }
  throw new Error(`Timed out waiting for Eureka application ${appName}`);
}

export async function waitForDevStack(options = {}) {
  await loadDevEnv();

  const timeoutMilliseconds = options.timeoutMilliseconds ?? 180_000;
  const eurekaUrl = process.env.EUREKA_HOST_URL
    ?? 'http://127.0.0.1:8761/eureka';

  await waitForUrl('Eureka', `${eurekaUrl}/apps`, timeoutMilliseconds);
  await waitForEurekaApp('USERS', eurekaUrl, timeoutMilliseconds);
  await waitForEurekaApp('TRAVEL', eurekaUrl, timeoutMilliseconds);
  await waitForEurekaApp('PAYMENT', eurekaUrl, timeoutMilliseconds);
  await waitForEurekaApp('SEARCH-SERVICE', eurekaUrl, timeoutMilliseconds);
  await waitForUrl('API gateway', `${process.env.E2E_API_URL}actuator/health/readiness`, timeoutMilliseconds);
  await waitForUrl('Frontend', `${process.env.E2E_FRONTEND_URL}login`, timeoutMilliseconds);

  console.log('Dev stack is ready in Eureka.');
}

export default waitForDevStack;

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  waitForDevStack().catch((error) => {
    console.error(error.message);
    process.exitCode = 1;
  });
}
