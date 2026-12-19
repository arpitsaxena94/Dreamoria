# Dreamoria online deployment (Render + Neon PostgreSQL)

Dreamoria keeps MySQL as the local-development database and uses Neon PostgreSQL for the hosted service. The database is selected by the JDBC URL supplied to Render. The deployment does not modify the local MySQL database.

## 1. Create the Neon database

1. Sign in to Neon and create a project.
2. Choose a region close to your Render service.
3. Open the project's **Connect** dialog and select the PostgreSQL connection details.
4. Copy the host, database name, username and password. Keep them private.
5. Use the JDBC URL form below, replacing the placeholders with the exact values shown by Neon:

```
jdbc:postgresql://YOUR-NEON-HOST/YOUR_DATABASE?sslmode=require
```

Use the hostname and database name from Neon's connection details. Do not paste a PostgreSQL URI beginning with `postgresql://` into the JDBC URL field without converting it to the `jdbc:postgresql://` form.

## 2. Deploy on Render

1. Sign in to Render and choose **New → Blueprint**.
2. Connect GitHub repository `arpitsaxena94/Dreamoria`.
3. Render detects `render.yaml` and creates the Dreamoria Docker web service.
4. In the service's **Environment** settings, set:
   - `SPRING_DATASOURCE_URL` = Neon JDBC URL (`jdbc:postgresql://...`)
   - `SPRING_DATASOURCE_USERNAME` = Neon role/user
   - `SPRING_DATASOURCE_PASSWORD` = Neon password
5. Save and deploy. Never commit database credentials to GitHub.

The app listens on Render's injected `PORT`; health check is `/api/health`.

## 3. Existing local MySQL data

The Neon database is separate and initially will not contain your local characters/worlds. Before migration, make a full MySQL backup. Then migrate/import the schema and data into Neon using a PostgreSQL-compatible migration process (MySQL dump files are not directly interchangeable with PostgreSQL). Review auto-increment/identity columns, boolean and text types, indexes, and any MySQL-specific SQL before importing.

Keep the original local MySQL database unchanged. Do not use Hibernate `create` or `create-drop`; this app uses `update` to avoid intentionally dropping existing data. For production, take a Neon backup before schema changes.

## 4. Connect the Android app

After Render reports the service as Live, copy its public HTTPS URL (for example `https://your-service.onrender.com`). In Dreamoria APK choose **Online Server**, enter that URL, and connect.

Local Wi-Fi mode continues to use the PC server and local MySQL. Online mode uses Render and Neon PostgreSQL. They remain separate databases; no automatic synchronization is enabled.

## 5. Security

- Use Render Environment settings for secrets; never commit them.
- Use Neon's generated credentials and TLS connection string.
- Keep a verified backup of local MySQL before migration and test a restore.
