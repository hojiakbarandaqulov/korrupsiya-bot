FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

RUN groupadd --gid 10001 bot \
    && useradd --uid 10001 --gid 10001 --system --no-create-home --shell /usr/sbin/nologin bot \
    && mkdir -p /app/data \
    && chown 10001:10001 /app/data

COPY --chown=10001:10001 target/korrupsiya-bot-1.0.0.jar /app/korrupsiya-bot.jar

ENV BOT_POLLING_ENABLED=true \
    BOT_DB_URL="jdbc:h2:file:/app/data/korrupsiya;DB_CLOSE_ON_EXIT=FALSE"

USER 10001:10001
VOLUME ["/app/data"]

ENTRYPOINT ["java", "-Dfile.encoding=UTF-8", "-Xms32m", "-Xmx256m", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/korrupsiya-bot.jar"]
