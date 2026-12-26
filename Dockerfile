# One image for hosting: Spring Boot serves both the API and the built React app.
FROM node:22-alpine AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY backend/pom.xml ./
RUN mvn -q -B dependency:go-offline
COPY backend/src ./src
COPY --from=web /web/dist ./src/main/resources/static
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/target/nl2sql-backend-1.0.0.jar app.jar
# Small free instances have 512 MB of memory.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:+UseSerialGC" \
    SERVER_ADDRESS=0.0.0.0 \
    SERVER_PORT=10000 \
    SERVER_FORWARD_HEADERS_STRATEGY=framework \
    CORS_ALLOWED_ORIGINS=https://sql-pilot-sage.vercel.app
USER 1000
EXPOSE 10000
CMD ["java", "-jar", "app.jar"]
