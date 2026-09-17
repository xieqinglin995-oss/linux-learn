FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /build
COPY backend/pom.xml ./pom.xml
COPY backend/src ./src
RUN --mount=type=cache,id=linux-learn-v1-maven,target=/root/.m2 mvn -B package

FROM docker:29-cli
RUN for attempt in 1 2 3; do apk add --no-cache openjdk17-jre && break; if [ "$attempt" = "3" ]; then exit 1; fi; done
WORKDIR /app
COPY --from=build /build/target/linux-learn-backend-0.1.0.jar /app/app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "/app/app.jar"]
