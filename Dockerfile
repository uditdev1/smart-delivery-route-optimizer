# Stage 1: build the jar with Maven (tests run here too)
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
COPY data ./data
RUN mvn -q package

# Stage 2: small runtime image, no build tools inside
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/smart-delivery.jar app.jar
COPY --from=build /app/data ./data
# Configuration comes from environment variables, not from the code
ENV PORT=8080 \
    DATA_DIR=/app/data
EXPOSE 8080
# Run as a normal user, not root
RUN useradd -r appuser
USER appuser
ENTRYPOINT ["java", "-jar", "app.jar"]
