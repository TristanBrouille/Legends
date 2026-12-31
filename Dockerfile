# 1. Le site Angular, compilé dans les ressources du serveur
FROM node:22-alpine AS site
WORKDIR /app/legends_frontend
ENV NG_CLI_ANALYTICS=false
COPY legends_frontend/package.json legends_frontend/package-lock.json ./
RUN npm ci --ignore-scripts
COPY legends_frontend/ ./
RUN npm run build

# 2. Le serveur Spring Boot, avec le site dedans
FROM maven:3.9-eclipse-temurin-21 AS serveur
WORKDIR /app/legends
COPY legends/pom.xml ./
RUN mvn -q dependency:go-offline
COPY legends/src ./src
COPY --from=site /app/legends/src/main/resources/static ./src/main/resources/static
RUN mvn -q package

# 3. L'image finale, réglée pour une petite machine (512 Mo)
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=serveur /app/legends/target/legends-*.jar app.jar
USER nobody
ENV PORT=8080
EXPOSE 8080
CMD ["java", "-XX:MaxRAMPercentage=60", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Xss512k", "-jar", "app.jar"]
