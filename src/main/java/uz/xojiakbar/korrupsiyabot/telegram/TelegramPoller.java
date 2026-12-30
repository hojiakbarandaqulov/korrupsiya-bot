package uz.xojiakbar.korrupsiyabot.telegram;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import uz.xojiakbar.korrupsiyabot.config.BotProperties;
import uz.xojiakbar.korrupsiyabot.persistence.BotStore;
import uz.xojiakbar.korrupsiyabot.service.BotHandler;

@Component
@ConditionalOnProperty(name = "bot.polling-enabled", havingValue = "true")
public class TelegramPoller implements SmartLifecycle {
    private static final Logger log = LoggerFactory.getLogger(TelegramPoller.class);
    private final TelegramClient client;
    private final BotStore store;
    private final BotHandler handler;
    private final BotProperties properties;
    private volatile boolean running;
    private Thread worker;
    public TelegramPoller(TelegramClient client, BotStore store, BotHandler handler, BotProperties properties) {
        this.client = client; this.store = store; this.handler = handler; this.properties = properties;
    }
    @Override
    public void start() {
        String username = client.botUsername();
        if (!username.equalsIgnoreCase(properties.username()))
            throw new IllegalStateException("Token boshqa botga tegishli. BOT_USERNAME va tokenni tekshiring.");
        if (client.hasWebhook())
            throw new IllegalStateException("Botda webhook mavjud. Long pollingdan oldin webhookni egasi olib tashlashi kerak.");
        running = true;
        worker = Thread.ofPlatform().name("telegram-polling").start(this::poll);
        log.info("Telegram bot ishga tushdi: @{}", username);
    }
    private void poll() {
        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                for (var update : client.updates(store.nextOffset())) {
                    if (!running) break;
                    String result = handler.handle(update);
                    if (result != null) {
                        try {
                            client.answerCallback(update.callback().id(), result);
                        } catch (TelegramApiException failure) {
                            log.warn("Tugma javobi yetkazilmadi. Kod: {}", failure.code());
                        }
                    }
                }
            } catch (TelegramApiException failure) {
                if (!running) break;
                log.warn("Telegram bilan ulanish xatosi. Kod: {}", failure.code());
                if (failure.code() == 401 || failure.code() == 409) {
                    log.error("Token noto'g'ri yoki boshqa bot nusxasi ishlayapti. Polling to'xtatildi.");
                    running = false;
                    break;
                }
                pause(Math.max(5, failure.retryAfter()));
            } catch (RuntimeException failure) {
                log.error("Update qayta ishlanmadi; keyingi urinishda takrorlanadi. Xato turi: {}", failure.getClass().getSimpleName());
                pause(5);
            }
        }
    }
    private void pause(int seconds) {
        try { Thread.sleep(seconds * 1000L); }
        catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
    }
    @Override public boolean isRunning() { return running; }
    @Override public int getPhase() { return Integer.MAX_VALUE; }
    @Override public void stop() {
        running = false;
        if (worker != null) {
            worker.interrupt();
            try { worker.join(3000); }
            catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }
    }
}
