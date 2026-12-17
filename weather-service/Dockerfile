# Stage 1 - Build the Spring Boot application
FROM eclipse-temurin:21-jdk AS build

WORKDIR /app

# Copy Maven configuration
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

RUN chmod +x mvnw

# Download dependencies for build caching
RUN ./mvnw dependency:go-offline -B

# Copy application source code
COPY src/ src/

# Compile and package application
RUN ./mvnw clean package -DskipTests -B


# Stage 2 - Create lightweight runtime container
FROM eclipse-temurin:21-jre

WORKDIR /app

# Copy packaged application from build stage
COPY --from=build /app/target/*.jar app.jar

# Run application as a non-root user
USER 10001

# Expose Weather Service port
EXPOSE 8081

# Start Spring Boot application
ENTRYPOINT ["java", "-jar", "app.jar"]