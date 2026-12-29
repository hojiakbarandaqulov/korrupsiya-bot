package uz.xojiakbar.korrupsiyabot.telegram;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import uz.xojiakbar.korrupsiyabot.config.BotProperties;
import uz.xojiakbar.korrupsiyabot.persistence.BotStore;

@Component
public class OutboxDispatcher {
    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);
    private final TelegramClient client;
    private final BotStore store;
    private final BotProperties properties;
    public OutboxDispatcher(TelegramClient client, BotStore store, BotProperties properties) {
        this.client = client; this.store = store; this.properties = properties;
    }
    @Scheduled(fixedDelay = 1000, initialDelay = 2000)
    public void scheduledDispatch() { if (properties.pollingEnabled()) dispatch(); }
    public void dispatch() {
        for (var delivery : store.pending()) {
            if (Thread.currentThread().isInterrupted()) return;
            if (delivery.adminOnly() && !store.isAdmin(delivery.chatId())) { store.cancelled(delivery.id()); continue; }
            try {
                client.send(delivery);
                store.delivered(delivery.id());
                // Stay below Telegram's per-chat message rate for small media albums.
                Thread.sleep(1100);
            } catch (TelegramApiException failure) {
                store.retry(delivery, failure.retryAfter());
                log.warn("Xabar yetkazilmadi; bazada saqlandi, qayta uriniladi. Outbox ID: {}, kod: {}", delivery.id(), failure.code());
                if (failure.code() == 429) return;
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
