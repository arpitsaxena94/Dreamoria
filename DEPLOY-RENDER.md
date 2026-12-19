# Dreamoria online deployment (Render + MySQL)

This deploys the existing Spring Boot application as a Docker web service. The database is configured separately through environment variables. No local database is modified by deployment.

## 1. Prepare a cloud MySQL database

Create a MySQL 8 database with a provider that allows connections from Render. Keep its hostname, port, database name, username and password private.

Build the JDBC URL in this form (use the exact host, port and database name from your provider):

```
jdbc:mysql://DB_HOST:DB_PORT/DB_NAME?useSSL=true&allowPublicKeyRetrieval=true&serverTimezone=UTC
```

If your provider supplies a required CA certificate or a different TLS connection string, follow that provider's instructions instead.

## 2. Deploy the web service

1. Sign in to Render and choose **New → Blueprint**.
2. Connect the GitHub repository `arpitsaxena94/Dreamoria`.
3. Render should detect `render.yaml` and create the `dreamoria` Docker web service.
4. In the service's **Environment** settings, set:
   - `SPRING_DATASOURCE_URL` = the cloud JDBC URL
   - `SPRING_DATASOURCE_USERNAME` = cloud MySQL username
   - `SPRING_DATASOURCE_PASSWORD` = cloud MySQL password
5. Save changes and deploy. Do not commit database credentials to GitHub.

The application listens on Render's injected `PORT`. The configured health check is `/api/health`.

## 3. Copy existing local data (optional, recommended)

The cloud database starts separately and does not automatically contain local records. Before importing, create a backup of the local `dreamoria` database using MySQL Workbench or `mysqldump`. Import that backup into the cloud database using the provider's supported MySQL import method.

Do not run a destructive import over a cloud database that already contains data without first backing it up. Keep the original local database unchanged.

## 4. Connect the Android app

After Render reports the service as Live, copy its public HTTPS URL, for example `https://your-service.onrender.com`. In Dreamoria APK choose **Online Server**, enter that URL, and connect.

Local Wi-Fi mode continues to use the PC server and its local MySQL database. Online mode uses the cloud server and cloud MySQL database. The two databases are separate unless you implement a deliberate synchronization process.

## 5. Important security notes

- Never use the local root password for a public cloud database. Create a dedicated database user with access only to the Dreamoria database.
- Keep secrets in Render Environment settings, not in source files or Git commits.
- Confirm database backups and restore procedure with the database provider.
- The service's health check and first deploy must be tested after setting the database environment variables.
