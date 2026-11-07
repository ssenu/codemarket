FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null
COPY src src
RUN ./gradlew --no-daemon bootJar -x test

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 codemarket && mkdir -p /data/storage && chown -R codemarket /data
COPY --from=build /workspace/build/libs/*.jar app.jar
USER codemarket
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
