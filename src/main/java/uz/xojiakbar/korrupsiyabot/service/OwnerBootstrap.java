package uz.xojiakbar.korrupsiyabot.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import uz.xojiakbar.korrupsiyabot.config.BotProperties;
import uz.xojiakbar.korrupsiyabot.persistence.BotStore;

@Component
public class OwnerBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(OwnerBootstrap.class);
    private final BotStore store;
    private final BotProperties properties;
    public OwnerBootstrap(BotStore store, BotProperties properties) { this.store = store; this.properties = properties; }
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        store.lockAdmins();
        store.cancelLegacyReplies();
        if (!store.ownerInitialized() && properties.ownerId() > 0) store.initializeOwner(properties.ownerId());
        if (!store.ownerInitialized()) log.info("Asosiy admin hali belgilanmagan. /myid orqali ID olib bot.owner-id ni sozlang.");
        if (!properties.pollingEnabled()) log.info("Telegram polling o'chirilgan. Ishga tushirish uchun Start-Bot.ps1 dan foydalaning.");
    }
}
