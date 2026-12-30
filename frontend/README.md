# Frontend

This project was generated using [Angular CLI](https://github.com/angular/angular-cli) version 22.2.7.

## Development server

To start a local development server, run:

```bash
ng serve
```

Once the server is running, open your browser and navigate to `http://localhost:4200/`. The application will automatically reload whenever you modify any of the source files.

## Code scaffolding

Angular CLI includes powerful code scaffolding tools. To generate a new component, run:

```bash
ng generate component component-name
```

For a complete list of available schematics (such as `components`, `directives`, or `pipes`), run:

```bash
ng generate --help
```

## Building

To build the project run:

```bash
ng build
```

This will compile your project and store the build artifacts in the `dist/` directory. By default, the production build optimizes your application for performance and speed.

## Running unit tests

To execute unit tests with the [Vitest](https://vitest.dev/) test runner, use the following command:

```bash
ng test
```

## Running stack smoke tests

Start the Docker Compose stack from the repository root, then run:

```bash
cd frontend
npm run test:e2e:stack
```

The smoke tests exercise the login route and authentication boundary through the running frontend and API gateway. They use synthetic invalid credentials and do not create or modify application records.

## Playwright platform journeys

Install the Chromium browser once with `npx playwright install chromium`, then start the full Docker Compose stack. Configure test accounts and trip fixtures before running the browser journeys:

```bash
export E2E_ADMIN_EMAIL=admin@example.test
export E2E_ADMIN_PASSWORD='...'
export E2E_TRAVELER_EMAIL=traveler@example.test
export E2E_TRAVELER_PASSWORD='...'
export E2E_TRAVEL_ID=<published-trip-id>
export E2E_TRAVEL_TITLE='Published trip title'
export E2E_COMPLETED_TRAVEL_ID=<completed-trip-id>
export E2E_PAYPAL_EMAIL=<sandbox-buyer-email>
export E2E_PAYPAL_PASSWORD=<sandbox-buyer-password>
npm run test:e2e
```

Set `E2E_FRONTEND_URL` when the frontend is not at `http://127.0.0.1:4200`. The traveler journey needs a published trip and a completed trip that the traveler can review. The manager and admin journey registers a new synthetic traveler, approves its manager request, and creates a published trip; it leaves those E2E records in the stack. Use a disposable test environment.

The payment and refund journey runs when the PayPal sandbox buyer credentials are set. It uses the provider checkout page, confirms the captured payment in the app, cancels the booking, and polls the admin financial overview for the refund. The product has no report submission endpoint or UI, so the traveler journey verifies the visible “report tracking unavailable” state instead of submitting a report.

## Local HTTPS with Docker Compose

Generate a self-signed certificate for `localhost` once:

```bash
./frontend/scripts/generate-dev-cert.sh
```

Then start the production-style Compose stack from the repository root:

```bash
docker compose -f compose.prod.yaml up -d --build
```

Open `https://localhost:8443`. The browser will warn that the local certificate is self-signed. Set `FRONTEND_HTTPS_PORT` in `.env` to use a different host port. API requests are proxied by Nginx over the Compose network, so the browser uses the same HTTPS origin for the frontend and API.

## Additional Resources

For more information on using the Angular CLI, including detailed command references, visit the [Angular CLI Overview and Command Reference](https://angular.dev/tools/cli) page.
