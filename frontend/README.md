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
