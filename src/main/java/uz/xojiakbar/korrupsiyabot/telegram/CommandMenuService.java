package uz.xojiakbar.korrupsiyabot.telegram;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import uz.xojiakbar.korrupsiyabot.config.BotProperties;
import uz.xojiakbar.korrupsiyabot.persistence.BotStore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class CommandMenuService {
    private static final Logger log = LoggerFactory.getLogger(CommandMenuService.class);
    private static final String VERSION = "v3:";
    private final BotStore store;
    private final TelegramClient client;
    private final BotProperties properties;
    private boolean defaultConfigured;

    public CommandMenuService(BotStore store, TelegramClient client, BotProperties properties) {
        this.store = store; this.client = client; this.properties = properties;
    }
    @Scheduled(fixedDelay = 5000, initialDelay = 3000)
    public void scheduledSync() {
        if (!properties.pollingEnabled()) return;
        try { reconcile(); }
        catch (TelegramApiException failure) { log.warn("Buyruqlar menyusi yangilanmadi; qayta uriniladi. Kod: {}", failure.code()); }
    }
    public void reconcile() {
        if (!defaultConfigured) {
            client.setCommands(null, commandsFor("USER"));
            defaultConfigured = true;
        }
        Map<Long, String> desired = new HashMap<>();
        for (var admin : store.admins()) desired.put(admin.id(), admin.owner() ? "OWNER" : "ADMIN");
        Map<Long, String> applied = store.commandMenuRoles();
        // Remove stale per-chat menus even after a process restart or ownership transfer.
        for (long previous : applied.keySet()) {
            if (!desired.containsKey(previous)) {
                client.deleteChatCommands(previous);
                store.clearCommandMenu(previous);
            }
        }
        for (var entry : desired.entrySet()) {
            if (!(VERSION + entry.getValue()).equals(applied.get(entry.getKey()))) {
                client.setCommands(entry.getKey(), commandsFor(entry.getValue()));
                store.recordCommandMenu(entry.getKey(), VERSION + entry.getValue());
            }
        }
    }
    public static List<Map<String, String>> commandsFor(String role) {
        if ("ADMIN".equals(role)) return List.of(command("start", "Arizalarni qabul qilish haqida"));
        List<Map<String, String>> commands = new ArrayList<>(List.of(
                command("start", "Murojaat yuborish shabloni"), command("myid", "Telegram ID raqamingiz"), command("help", "Yordam")));
        if ("OWNER".equals(role)) {
            commands.addAll(List.of(command("admin", "Murojaatlar paneli"), command("requests", "Oxirgi murojaatlar"),
                    command("view", "Murojaatni raqami bilan korish")));
            commands.addAll(List.of(command("admins", "Adminlar royxati"),
                    command("addadmin", "Yangi admin qoshish"), command("removeadmin", "Adminlikni olib tashlash"),
                    command("transferowner", "Asosiy adminlikni topshirish")));
        }
        return List.copyOf(commands);
    }
    private static Map<String, String> command(String name, String description) {
        return Map.of("command", name, "description", description);
    }
}
