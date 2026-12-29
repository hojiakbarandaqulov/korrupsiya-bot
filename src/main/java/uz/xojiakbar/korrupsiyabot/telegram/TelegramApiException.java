package uz.xojiakbar.korrupsiyabot.telegram;

public class TelegramApiException extends RuntimeException {
    private final int code;
    private final int retryAfter;
    public TelegramApiException(int code, int retryAfter) {
        // Deliberately omit URLs, request bodies, tokens and remote response text.
        super("Telegram API error (code=" + code + ")");
        this.code = code;
        this.retryAfter = Math.min(86400, Math.max(0, retryAfter));
    }
    public int code() { return code; }
    public int retryAfter() { return retryAfter; }
}
