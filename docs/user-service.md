# User Service

The Users Spring Boot service owns authentication and user administration.

## Data

- PostgreSQL database: `users_db`
- PostgreSQL owner/user: `users_user`
- JPA uses `ddl-auto: update`
- Eureka application name: `users`
- Default development container port: `8081`

## Environment

| Variable | Purpose |
|---|---|
| `SPRING_DATASOURCE_URL` | PostgreSQL JDBC URL |
| `SPRING_DATASOURCE_USERNAME` | Database username |
| `SPRING_DATASOURCE_PASSWORD` | Database password |
| `EUREKA_SERVER_URL` | Eureka service URL |
| `JWT_SECRET` | JWT signing secret |
| `JWT_EXPIRATION_MINUTES` | Token lifetime in minutes |
| `ADMIN_EMAIL` | Initial administrator email |
| `ADMIN_PASSWORD` | Initial administrator password |

## Endpoints

| Method | Route | Intended access |
|---|---|---|
| POST | `/api/auth/login` | Public |
| GET | `/api/auth/me` | Authenticated |
| GET | `/api/users` | Admin |
| GET | `/api/users/{id}` | Admin |
| POST | `/api/users` | Admin |
| PUT | `/api/users/{id}` | Admin |
| DELETE | `/api/users/{id}` | Admin |

Public registration is present as commented code and is not enabled.

## Security

- Passwords are stored using BCrypt.
- JWTs are signed using `JWT_SECRET`.
- The API Gateway validates JWTs and removes caller-supplied identity headers.
- Admin-only operations require ADMIN authorization.
- Admin seeding should be reviewed on a clean database before use.

## Tests

Run the service suite:

```sh
cd backend/users
./mvnw --batch-mode --no-transfer-progress verify
```

Test categories include authentication, user CRUD, password handling,
JWT behavior, and authorization.Record
Created
Dec 24, 2026, 16:32
Travel manager
View manager page
Last updated
Dec 24, 2026, 16:33