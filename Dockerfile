# ── Stage 1: сборка ─────────────────────────────────────────────────
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /build

# Сначала копируем только файлы сборки — кэш Gradle
COPY gradlew .
COPY gradle/ gradle/
COPY build.gradle.kts .
COPY settings.gradle.kts .

RUN chmod +x ./gradlew && \
    ./gradlew dependencies --no-daemon

# Теперь исходники
COPY src/ src/
COPY modules/ modules/

RUN ./gradlew shadowJar --no-daemon --no-build-cache

# ── Stage 2: рантайм ────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Непривилегированный пользователь
RUN addgroup -S app && adduser -S app -G app

# Копируем только JAR, без исходников и Gradle
COPY --from=builder /build/build/libs/*-all.jar /app/app.jar

USER app

EXPOSE 8080

ENV JAVA_OPTS="-Xms256M -Xmx1G -XX:+UseG1GC -XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
    CMD wget -qO- http://localhost:8080/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]