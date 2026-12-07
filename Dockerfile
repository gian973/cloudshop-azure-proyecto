FROM node:22-alpine AS storefront
WORKDIR /frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
COPY --from=storefront /src/main/resources/static/shop ./src/main/resources/static/shop
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine
RUN apk upgrade --no-cache \
    && addgroup -S cloudshop && adduser -S -G cloudshop cloudshop
WORKDIR /app
COPY --from=build --chown=cloudshop:cloudshop /workspace/target/Ecommerce_Shop-0.0.1-SNAPSHOT.jar app.jar
USER cloudshop
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -q -O /dev/null http://127.0.0.1:8080/actuator/health/readiness || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
