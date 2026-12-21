DREAMORIA FULLSTACK - CLEAN ECLIPSE / MAVEN PROJECT

Requirements:
- JDK 17 (not only a JRE)
- Maven 3.8+
- MySQL 8

Database:
CREATE DATABASE IF NOT EXISTS dreamoria CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

Local development MySQL credentials are configured as root / root in:
src/main/resources/application.properties

Eclipse import:
1. File > Import > Maven > Existing Maven Projects.
2. Select the extracted DREAMORIA_FULLSTACK folder (the folder containing pom.xml).
3. Finish.
4. Right-click project > Maven > Update Project (check Force Update).
5. Project > Clean.

IMPORTANT: Package root is src/main/java. Java packages start at com.dreamoria,
NOT src.main.java.com.dreamoria.

Run from PowerShell in the folder containing pom.xml:
  mvn clean spring-boot:run

Open:
  http://localhost:8080/
  http://localhost:8080/admin.html
  http://localhost:8080/api/health

Do not use root/root for a public or production database.
