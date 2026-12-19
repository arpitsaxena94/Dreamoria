# Build the Spring Boot application with Java 17 and Maven
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -DskipTests package

# Run the packaged application
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /workspace/target/dreamoria-1.0.0.jar /app/dreamoria.jar
EXPOSE 8080
ENV JAVA_OPTS=""
CMD ["sh", "-c", "java $JAVA_OPTS -Dserver.port=${PORT:-8080} -jar /app/dreamoria.jar"]
