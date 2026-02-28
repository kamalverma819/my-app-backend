# Build stage with Java 17 and Maven
FROM maven:3.9.6-eclipse-temurin-17 AS build

WORKDIR /app
COPY . .
RUN mvn clean package -DskipTests

# Runtime stage with just Java
FROM eclipse-temurin:17-jdk
WORKDIR /app

# Update CA certificates so HTTPS calls (e.g. Resend API) pass PKIX validation
RUN apt-get update && apt-get install -y --no-install-recommends \
    ca-certificates ca-certificates-java \
    && update-ca-certificates -f \
    && rm -rf /var/lib/apt/lists/*

COPY --from=build /app/target/New-Lotus-0.0.1-SNAPSHOT.jar app.jar

# Secrets (RESEND_API_KEY, JWT_SECRET, SPRING_DATA_MONGODB_URI, etc.) are passed
# via environment when running the container (e.g. Render Dashboard → Environment).
# Do not add them here.

CMD ["java", "-jar", "app.jar"]
