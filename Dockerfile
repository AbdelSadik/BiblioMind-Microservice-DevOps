FROM eclipse-temurin:25-jre-alpine
ARG SERVICE
RUN apk upgrade --no-cache && adduser -D -u 10001 app
WORKDIR /app
COPY ${SERVICE}/target/*.jar app.jar
USER 10001
ENTRYPOINT ["java","-XX:MaxRAMPercentage=70","-jar","app.jar"]
