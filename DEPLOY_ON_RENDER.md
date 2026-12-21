# Dreamoria — Render + Neon deployment

The repository is configured for a single Spring Boot web service on Render and a managed PostgreSQL database on Neon. The local default remains MySQL.

## 1. Create the cloud database

1. Create a PostgreSQL project in Neon.
2. In the Neon dashboard, open **Connect** and copy the connection details.
3. Keep the database name, role/user, password, and host private.

For Render, set the JDBC URL in this form:

```
jdbc:postgresql://YOUR-NEON-HOST/YOUR_DATABASE?sslmode=require
```

Use the exact hostname and database name from Neon. Do not include the username/password in this URL because they are configured separately below.

## 2. Deploy the GitHub repository to Render

1. Sign in to Render and choose **New → Blueprint**.
2. Connect the GitHub repository `arpitsaxena94/Dreamoria`, branch `main`.
3. Render reads the root `render.yaml`. Review the service and continue.
4. Enter the values requested for the variables marked `sync: false`.

Set these values:

| Variable | Value |
|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://YOUR-NEON-HOST/YOUR_DATABASE?sslmode=require` |
| `SPRING_DATASOURCE_USERNAME` | Neon role/user |
| `SPRING_DATASOURCE_PASSWORD` | Neon role password |
| `DREAMORIA_OWNER_USERNAME` | Your private login username |
| `DREAMORIA_OWNER_PASSWORD` | A unique, strong password; do not reuse a password from another service |

5. Deploy the Blueprint. Render builds the Docker image with Java 17 and Maven.
6. Wait for the deploy to become **Live**. The health check is `/api/health`.

The Blueprint uses Render's **Free** web-service plan to avoid starting a paid service without your approval. Free services can spin down after inactivity and the first request after that can take longer.

## 3. Verify production

Open the Render service URL:

- `/login.html` should show the owner login.
- `/api/health` should return `{"status":"UP"}`.
- After login, verify Home, World Manager, Characters, and Roleplay.

The application creates/updates its tables using Hibernate `ddl-auto=update`. Keep Neon backups enabled as appropriate before importing important production data.

## Notes

- No credentials or database secrets belong in GitHub.
- Do not use the local MySQL `root/root` credentials in production.
- Roleplay AI responses require the optional `DREAMORIA_AI_API_KEY` and related provider settings; the app can be deployed without them.
- This repository configuration does not itself create a Neon account/project or a Render service. Those account-side steps require signing in to the respective dashboards.
