# ---------- 1. Build stage ----------
FROM gradle:8.6-jdk21 AS builder
WORKDIR /app

COPY build.gradle.kts settings.gradle.kts gradlew ./
COPY gradle gradle
RUN chmod +x gradlew
RUN ./gradlew dependencies --no-daemon

# jOOQ 결과물도 같이 복사
COPY src src
COPY build/generated-src build/generated-src

RUN ./gradlew bootJar --no-daemon


# ---------- 2. Runtime stage ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

ENV TZ=Asia/Seoul
COPY --from=builder /app/build/libs/*.jar app.jar
EXPOSE 8888
ENTRYPOINT ["java", "-jar", "app.jar"]