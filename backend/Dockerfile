FROM maven:3.10.2-eclipse-temurin-25-alpine AS build
WORKDIR /workspace

COPY backend/pom.xml backend/pom.xml
COPY backend/src backend/src
RUN mvn -B -ntp -f backend/pom.xml -DskipTests package

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
RUN addgroup -S bluemoon && adduser -S bluemoon -G bluemoon
COPY --from=build --chown=bluemoon:bluemoon /workspace/backend/target/bluemoon-0.0.1-SNAPSHOT.jar /app/bluemoon.jar
USER bluemoon
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/bluemoon.jar"]
