# syntax=docker/dockerfile:1
FROM eclipse-temurin:21-jdk AS builder
WORKDIR /app

COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .
RUN chmod +x mvnw && ./mvnw -q dependency:go-offline

COPY src src
RUN ./mvnw -q clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --create-home --shell /usr/sbin/nologin careerpilot \
    && mkdir -p /data/resumes \
    && chown -R careerpilot:careerpilot /data
COPY --from=builder /app/target/*.jar app.jar
USER careerpilot
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
