FROM maven:3-eclipse-temurin-21-alpine AS build

WORKDIR /build
# Copy only portable build inputs; .mvn contains a Windows-specific local repository path.
COPY pom.xml ./
COPY src/main/ ./src/main/
RUN --mount=type=cache,id=korrupsiya-maven,target=/root/.m2 \
    mvn -B -ntp -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

RUN groupadd --gid 10001 bot \
    && useradd --uid 10001 --gid 10001 --system --no-create-home --shell /usr/sbin/nologin bot \
    && mkdir -p /app/data \
    && chown 10001:10001 /app/data

COPY --from=build --chown=10001:10001 /build/target/korrupsiya-bot-1.0.0.jar /app/korrupsiya-bot.jar

ENV BOT_POLLING_ENABLED=true \
    BOT_DB_URL="jdbc:h2:file:/app/data/korrupsiya;DB_CLOSE_ON_EXIT=FALSE"

USER 10001:10001
VOLUME ["/app/data"]

ENTRYPOINT ["java", "-Dfile.encoding=UTF-8", "-Xms32m", "-Xmx256m", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/korrupsiya-bot.jar"]
