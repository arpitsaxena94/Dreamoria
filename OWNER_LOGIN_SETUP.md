# Dreamoria single-owner login

Dreamoria now uses a private, single-owner session login. Public account registration is intentionally disabled.

## Required environment variables

Set these on the machine/container running Spring Boot:

- `DREAMORIA_OWNER_USERNAME` — your chosen owner username.
- `DREAMORIA_OWNER_PASSWORD` — a strong private password (at least 16 characters recommended).

Do not commit real credentials to GitHub or put them in frontend files.

### Windows PowerShell (current terminal)

```powershell
$env:DREAMORIA_OWNER_USERNAME = "owner"
$env:DREAMORIA_OWNER_PASSWORD = "Choose-A-Long-Unique-Password"
mvn spring-boot:run
```

Replace the example password before running. These variables last only for the current PowerShell session.

### Render

Open the Dreamoria web service → Environment and add both variables. Use a unique strong password, then redeploy.

## Behaviour

- Unauthenticated page requests redirect to `/login.html`.
- Unauthenticated API requests return HTTP 401.
- Successful login creates a server-side session (12-hour inactivity timeout).
- Logout invalidates the session.
- There is no public registration endpoint.
- Local MySQL and cloud PostgreSQL configuration remain unchanged.

The login page and authentication endpoints are `/login.html`, `POST /api/auth/login`, `GET /api/auth/status`, and `POST /api/auth/logout`.
