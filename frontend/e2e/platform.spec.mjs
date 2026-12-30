import { randomUUID } from 'node:crypto';
import { test, expect } from '@playwright/test';

const env = process.env;
const admin = { email: env.E2E_ADMIN_EMAIL, password: env.E2E_ADMIN_PASSWORD };
const traveler = { email: env.E2E_TRAVELER_EMAIL, password: env.E2E_TRAVELER_PASSWORD };

async function signIn(page, account) {
  await page.goto('/login');
  await page.getByLabel('Email address').fill(account.email);
  await page.getByLabel('Password').fill(account.password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page).toHaveURL(/\/home(?:\?|$)/);
}

function skipUnless(testInfo, names) {
  const missing = names.filter((name) => !env[name]);
  test.skip(missing.length > 0, `Set ${missing.join(', ')} to run this stack journey`);
}

async function registerTraveler(page, email, password) {
  await page.goto('/register');
  await page.getByLabel('First name').fill('E2E Traveler');
  await page.getByLabel('Last name').fill('Journey');
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Phone number').fill('+212600000001');
  await page.getByLabel('Password', { exact: true }).fill(password);
  await page.getByLabel('Confirm password').fill(password);
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('heading', { name: "You're ready to travel" })).toBeVisible();
}

test('traveler searches, explores recommendations, reviews a completed trip, and checks stats', async ({ page }, testInfo) => {
  skipUnless(testInfo, [
    'E2E_TRAVELER_EMAIL',
    'E2E_TRAVELER_PASSWORD',
    'E2E_TRAVEL_ID',
    'E2E_TRAVEL_TITLE',
    'E2E_COMPLETED_TRAVEL_ID',
  ]);
  await signIn(page, traveler);

  await expect(page.getByRole('heading', { name: 'Explore travels' })).toBeVisible();
  const search = page.getByRole('combobox', { name: 'Search travels' });
  await search.fill(env.E2E_TRAVEL_TITLE);
  const suggestion = page.getByRole('option', { name: new RegExp(env.E2E_TRAVEL_TITLE, 'i') });
  await expect(suggestion).toBeVisible();
  await suggestion.click();
  await expect(page).toHaveURL(new RegExp(`/travels/${env.E2E_TRAVEL_ID}$`));
  await expect(page.getByRole('heading', { name: env.E2E_TRAVEL_TITLE })).toBeVisible();

  await page.goto('/recommendations');
  await expect(page.getByRole('heading', { name: 'Recommended for you' })).toBeVisible();
  await expect(page.getByRole('tab', { name: 'Travel history' })).toBeVisible();
  await page.getByRole('tab', { name: 'Travel history' }).click();

  await page.goto(`/travels/${env.E2E_COMPLETED_TRAVEL_ID}`);
  await page.getByRole('button', { name: /Write a review/ }).click();
  await page.getByRole('radio', { name: '5 stars' }).click();
  await page.getByPlaceholder('What did you like? What could be better?').fill('E2E review: a smooth and memorable trip.');
  await page.getByRole('button', { name: 'Submit review' }).click();
  await expect(page.getByText('E2E review: a smooth and memorable trip.')).toBeVisible();

  await page.goto('/my-stats');
  await expect(page.getByRole('heading', { name: 'My dashboard' })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Your submitted reports' })).toBeVisible();
  await expect(page.getByText('Report tracking is not available yet')).toBeVisible();
});

test('new traveler requests manager access, manager creates and publishes a trip, and admin reviews platform areas', async ({ browser, page }, testInfo) => {
  skipUnless(testInfo, [
    'E2E_ADMIN_EMAIL',
    'E2E_ADMIN_PASSWORD',
    'E2E_TRAVELER_EMAIL',
    'E2E_TRAVELER_PASSWORD',
  ]);

  const email = `e2e-${randomUUID().slice(0, 8)}@e2e.test`;
  const password = 'E2E-Travel-Plan-123!';
  await registerTraveler(page, email, password);

  await signIn(page, { email, password });
  await page.goto('/profile');
  await page.getByRole('button', { name: 'Become a travel manager' }).click();
  await expect(page.getByText('Request under review')).toBeVisible();

  const adminPage = await browser.newPage();
  await signIn(adminPage, admin);
  await adminPage.goto('/dashboard/role-requests');
  const request = adminPage.locator('article.request-card').filter({ hasText: email });
  await expect(request).toBeVisible();
  await request.getByRole('button', { name: 'Approve' }).click();
  await expect(adminPage.getByRole('status').getByText('Request approved.')).toBeVisible();

  const managerPage = await browser.newPage();
  await signIn(managerPage, { email, password });
  await managerPage.goto('/profile');
  await managerPage.locator('#paypal-email').fill(email);
  await managerPage.getByRole('button', { name: 'Save payout account' }).click();
  await expect(managerPage.getByRole('status').filter({ hasText: /saved/i })).toBeVisible();

  await managerPage.goto('/dashboard/travels');
  await managerPage.getByRole('button', { name: 'Create travel' }).click();
  const dialog = managerPage.getByRole('dialog', { name: 'Create travel' });
  const startDate = new Date();
  startDate.setDate(startDate.getDate() + 45);
  const endDate = new Date(startDate);
  endDate.setDate(endDate.getDate() + 3);
  const asDateInput = (date) => {
    const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
    return local.toISOString().slice(0, 10);
  };
  const title = `E2E Morocco ${randomUUID().slice(0, 8)}`;
  await dialog.getByLabel('Title').fill(title);
  await dialog.getByLabel('Description').fill('A Playwright managed travel journey.');
  await dialog.getByLabel('Start date').fill(asDateInput(startDate));
  await dialog.getByLabel('End date').fill(asDateInput(endDate));
  await dialog.getByLabel('Base price').fill('1200');
  await dialog.getByRole('button', { name: 'Create travel' }).click();

  await managerPage.getByRole('button', { name: title }).click();
  await managerPage.getByRole('button', { name: /Edit travel/ }).click();
  const edit = managerPage.getByRole('dialog').filter({ has: managerPage.getByLabel('Title') });
  await edit.getByLabel('Title').fill(`${title} Updated`);
  await edit.getByRole('button', { name: 'Save' }).click();
  await expect(managerPage.getByRole('heading', { name: `${title} Updated` })).toBeVisible();

  await managerPage.getByRole('button', { name: 'Add destination' }).click();
  const destinationDialog = managerPage.getByRole('dialog');
  await destinationDialog.getByLabel('City').fill('Marrakech');
  await destinationDialog.getByLabel('Country').fill('Morocco');
  await destinationDialog.getByLabel('Arrival date').fill(asDateInput(startDate));
  await destinationDialog.getByLabel('Departure date').fill(asDateInput(endDate));
  await destinationDialog.getByLabel('Position').fill('1');
  await destinationDialog.getByRole('button', { name: 'Save' }).click();

  await managerPage.getByRole('button', { name: 'Status' }).click();
  const statusDialog = managerPage.getByRole('dialog');
  await statusDialog.getByLabel('Status').selectOption('PUBLISHED');
  await statusDialog.getByRole('button', { name: 'Save' }).click();
  await expect(managerPage.getByText('Published', { exact: true })).toBeVisible();
  await expect(managerPage.getByRole('heading', { name: 'Subscribers' })).toBeVisible();

  const managerTravelId = new URL(managerPage.url()).pathname.split('/').at(-1);
  const travelerPage = await browser.newPage();
  await signIn(travelerPage, traveler);
  await travelerPage.goto(`/travels/${managerTravelId}`);
  await travelerPage.getByRole('button', { name: 'Reserve your place' }).click();
  await expect(travelerPage.getByRole('heading', { name: 'Your place is reserved' })).toBeVisible();
  await managerPage.getByRole('button', { name: 'Refresh', exact: true }).click();
  const subscriber = managerPage.locator('tbody tr').filter({ hasText: traveler.email });
  await expect(subscriber).toBeVisible();
  await subscriber.getByRole('button', { name: 'Unsubscribe' }).click();
  await managerPage.getByRole('button', { name: 'Cancel subscription' }).last().click();
  await expect(subscriber).not.toBeVisible();

  await managerPage.goto('/dashboard/manager-stats');
  await expect(managerPage.getByRole('heading', { name: 'Business overview' })).toBeVisible();
  await managerPage.goto('/dashboard/manager-feedback');
  await expect(managerPage.getByRole('heading', { name: 'Manager dashboard' })).toBeVisible();

  for (const [path, heading] of [
    ['/dashboard/users', 'Users'],
    ['/dashboard/role-requests', 'Travel manager requests'],
    ['/dashboard/travels', 'Travels'],
    ['/dashboard/feedback', 'Feedback'],
    ['/dashboard/travel-history', 'Travel history'],
    ['/dashboard/admin-stats', 'Platform overview'],
    ['/dashboard/payment', 'Payment Gateways'],
  ]) {
    await adminPage.goto(path);
    await expect(adminPage.getByRole('heading', { name: heading }).first()).toBeVisible();
  }
  await adminPage.close();
  await managerPage.close();
  await travelerPage.close();
});

test('PayPal payment confirms a reservation and cancellation produces a refund', async ({ browser, page }, testInfo) => {
  skipUnless(testInfo, [
    'E2E_TRAVEL_ID',
    'E2E_PAYPAL_EMAIL',
    'E2E_PAYPAL_PASSWORD',
    'E2E_ADMIN_EMAIL',
    'E2E_ADMIN_PASSWORD',
  ]);
  const email = `e2epay-${randomUUID().slice(0, 8)}@e2e.test`;
  const password = 'E2E-Travel-Plan-123!';
  await registerTraveler(page, email, password);
  await signIn(page, { email, password });

  await page.goto(`/travels/${env.E2E_TRAVEL_ID}`);
  await page.getByRole('button', { name: 'Reserve your place' }).click();
  await expect(page.getByRole('heading', { name: 'Your place is reserved' })).toBeVisible();
  await page.getByRole('button', { name: /PayPal.*Pay with your PayPal account/ }).click();
  await page.waitForURL(/paypal\.com/, { timeout: 30_000 });

  await page.locator('#email').fill(env.E2E_PAYPAL_EMAIL);
  await page.getByRole('button', { name: /next/i }).click();
  await page.locator('#password').fill(env.E2E_PAYPAL_PASSWORD);
  await page.getByRole('button', { name: /log in/i }).click();
  await page.getByRole('button', { name: /pay now|complete purchase|agree and continue/i }).click();

  await page.waitForURL(/\/checkout\/return\?/, { timeout: 60_000 });
  await expect(page.getByText('Your payment is complete and your travel place is confirmed.')).toBeVisible({ timeout: 60_000 });
  await page.goto('/profile');
  await page.getByRole('button', { name: 'Cancel submission' }).last().click();
  await page.getByRole('button', { name: 'Cancel submission' }).last().click();
  await expect(page.getByText('Cancelled', { exact: true })).toBeVisible();

  const adminPage = await browser.newPage();
  await signIn(adminPage, admin);
  await adminPage.goto('/dashboard/admin-stats');
  const refunds = adminPage.locator('article').filter({ hasText: 'Total refunds' }).first();
  await expect.poll(async () => {
    await adminPage.getByRole('button', { name: 'Refresh' }).click();
    await page.waitForTimeout(1500);
    return refunds.locator('strong').innerText();
  }, { timeout: 60_000 }).not.toMatch(/(?:MAD|USD)?\s*0(?:\.00)?/);
  await adminPage.close();
});
