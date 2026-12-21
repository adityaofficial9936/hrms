FROM node:22.16.0-alpine AS ui
WORKDIR /app/web
COPY web/package*.json ./
RUN npm ci
COPY web/ ./
RUN npm run lint && npm test && npm run build

FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY pom.xml mvnw ./
COPY .mvn .mvn
COPY src src
COPY --from=ui /app/src/main/resources/static src/main/resources/static
RUN ./mvnw -B package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/peoplecore-1.0.0.jar app.jar
USER 10001
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]
