FROM --platform=linux/amd64 node:20-alpine AS ui
WORKDIR /ui
COPY ui/package.json ui/package-lock.json ./
RUN npm ci
COPY ui/ ./
RUN npm run build

FROM --platform=linux/amd64 gradle:8.7-jdk21 AS build
WORKDIR /workspace
COPY settings.gradle.kts build.gradle.kts ./
COPY src ./src
COPY --from=ui /ui/dist/ui/browser ./src/main/resources/static
RUN gradle bootJar --no-daemon -x test

FROM --platform=linux/amd64 eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN apk add --no-cache curl
COPY --from=build /workspace/build/libs/pt-front-test.jar /app/app.jar
ENV PORT=8081
ENV POLITECH_API_URL=http://host.docker.internal:8080
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
