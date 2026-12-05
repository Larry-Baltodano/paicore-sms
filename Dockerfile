# --------- Build stage --------
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /workspace

# Cache dependecies layer
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

# Build the application
COPY src ./src
RUN mvn -B -q clean package -DskipTests

# --------- Runtime stage --------
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app

# Non-root user
RUN apk add --no-cache wget && \
    addgroup -S app && adduser -S app -G app

# Copy the fat jar
COPY --from=build /workspace/target/paicore-sms-0.0.1-SNAPSHOT.jar /app/paicore-sms.jar
RUN chown -R app:app /app

USER app

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=3s --start-period=40s --retries=5 \
    CMD wget -qO- http://localhost:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "/app/paicore-sms.jar"]