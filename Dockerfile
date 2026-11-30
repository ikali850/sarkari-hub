# Build:  docker build -t sarkarihub .      Run:  docker run -p 8080:8080 --env-file .env sarkarihub
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/sarkarihub-1.0.0.jar app.jar
ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
USER 1000
ENTRYPOINT ["java","-jar","app.jar"]
