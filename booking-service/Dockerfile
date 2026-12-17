# Stage 1 - Build the Booking Service
FROM eclipse-temurin:21-jdk-noble AS build

WORKDIR /app

# Copy Maven wrapper and project configuration
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

# Enable Maven wrapper execution
RUN chmod +x mvnw

# Copy application source code
COPY src/main/ src/main/

# Package the application
# Automated tests run separately before image publication
RUN ./mvnw --batch-mode --no-transfer-progress \
    clean package -DskipTests

# Stage 2 - Production runtime
FROM eclipse-temurin:21-jre-noble

WORKDIR /app

# Create a dedicated non-root application user
RUN groupadd --system booking && \
    useradd --system --gid booking \
    --no-create-home booking

# Copy the packaged Spring Boot application
COPY --from=build /app/target/*.jar /app/booking-service.jar

# Run with restricted operating system privileges
USER booking

# Expose the Booking Service application port
EXPOSE 8082

# Start the Booking Service
ENTRYPOINT ["java", "-jar", "/app/booking-service.jar"]