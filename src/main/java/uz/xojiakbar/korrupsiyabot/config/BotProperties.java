package uz.xojiakbar.korrupsiyabot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("bot")
public record BotProperties(String token, String username, long ownerId, boolean pollingEnabled,
                            String apiBaseUrl, int pollTimeoutSeconds, boolean requireContact) {
    public BotProperties {
        if (ownerId < 0) throw new IllegalArgumentException("BOT_OWNER_ID musbat Telegram ID bo'lishi kerak.");
        if (pollTimeoutSeconds < 1 || pollTimeoutSeconds > 50)
            throw new IllegalArgumentException("Polling timeout 1..50 sekund bo'lishi kerak.");
        if (pollingEnabled && (token == null || token.isBlank() || token.contains("PASTE_")))
            throw new IllegalArgumentException("Bot tokenini bot.local.properties yoki BOT_TOKEN orqali kiriting.");
    }
    @Override public String toString() {
        return "BotProperties[token=REDACTED, username=" + username + ", pollingEnabled=" + pollingEnabled + "]";
    }
}
