package uz.xojiakbar.korrupsiyabot.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.xojiakbar.korrupsiyabot.config.BotProperties;
import uz.xojiakbar.korrupsiyabot.domain.FormParser;
import uz.xojiakbar.korrupsiyabot.persistence.BotStore;
import uz.xojiakbar.korrupsiyabot.persistence.BotStore.Submission;
import uz.xojiakbar.korrupsiyabot.telegram.TelegramUpdate;
import uz.xojiakbar.korrupsiyabot.telegram.TelegramUpdate.Message;

@Service
public class BotHandler {
    private final BotStore store;
    private final FormParser parser;
    private final BotProperties properties;
    public BotHandler(BotStore store, FormParser parser, BotProperties properties) {
        this.store = store; this.parser = parser; this.properties = properties;
    }

    @Transactional
    public String handle(TelegramUpdate update) {
        // Serialize permission changes and message processing; commit the update and outbox together.
        store.lockAdmins();
        if (store.processed(update.updateId())) return null;
        if (update.callback() != null) {
            String result = accept(update.callback());
            store.complete(update.updateId());
            return result;
        }
        Message message = update.message();
        if (message != null && message.from() != null && message.chat() != null
                && !message.from().bot() && "private".equals(message.chat().type())
                && message.chat().id() == message.from().id()) {
            store.remember(message.from());
            process(update.updateId(), message);
        }
        store.complete(update.updateId());
        return null;
    }

    private String accept(TelegramUpdate.Callback callback) {
        var sender = callback.from();
        var chat = callback.message() == null ? null : callback.message().chat();
        if (sender == null || sender.bot() || chat == null || !"private".equals(chat.type())
                || chat.id() != sender.id() || !store.isAdmin(sender.id())) {
            return "Bu amal uchun huquqingiz yo'q.";
        }
        String data = callback.data();
        Long id = data != null && data.startsWith("accept:") ? number(data.substring(7)) : null;
        if (id == null) return "Murojaat topilmadi.";
        var submission = store.submission(id);
        if (submission.isEmpty()) return "Murojaat topilmadi.";
        if (!store.accept(id, sender.id())) return "Bu murojaat avval qabul qilingan.";
        store.enqueue("accepted:" + id, submission.get().userId(), "✅ Arizangiz qabul qilindi! Murojaat #" + id, false);
        return "Murojaat #" + id + " qabul qilindi.";
    }

    private void process(long updateId, Message message) {
        long sender = message.from().id();
        String text = message.content() == null ? "" : message.content().strip();
        if (text.startsWith("/")) {
            command(updateId, sender, text);
            return;
        }
        if (store.isAdmin(sender) && !store.isOwner(sender)) {
            reply(updateId, sender, adminHelp(false));
            return;
        }
        if (!store.ownerInitialized()) {
            reply(updateId, sender, "Bot hali sozlanmoqda. Birozdan so'ng qayta urinib ko'ring. ID uchun: /myid");
            return;
        }
        if (text.isBlank() && message.media() != null) {
            var previous = store.attachmentTarget(sender, message.mediaGroupId());
            if (previous.isPresent()) {
                sendMedia(updateId, previous.get(), message);
                reply(updateId, sender, "Foto/video murojaat #" + previous.get().id() + " ga biriktirildi.");
            } else reply(updateId, sender, "Foto/video izohiga murojaatingizni yozing yoki avval murojaat matnini yuboring.\n\n" + template());
            return;
        }
        try {
            var form = parser.parse(text);
            Submission submission = store.save(updateId, message.from(), form, message.mediaGroupId());
            for (var admin : store.admins()) {
                store.enqueueReview("submission:" + submission.id() + ":" + admin.id(), admin.id(), details(submission), submission.id());
            }
            if (message.media() != null) sendMedia(updateId, submission, message);
            reply(updateId, sender, "📨 Murojaatingiz #" + submission.id() + " tekshiruvga yuborildi.");
        } catch (IllegalArgumentException error) {
            reply(updateId, sender, "⚠️ " + error.getMessage() + "\n\n" + template());
        }
    }

    private void command(long updateId, long sender, String text) {
        String[] parts = text.split("\\s+", 2);
        String[] addressed = parts[0].split("@", 2);
        if (addressed.length == 2 && !addressed[1].equalsIgnoreCase(properties.username())) return;
        String command = addressed[0].toLowerCase(java.util.Locale.ROOT);
        String arguments = parts.length == 2 ? parts[1].strip() : "";
        switch (command) {
            case "/start", "/help" -> {
                if (store.isAdmin(sender) && !store.isOwner(sender)) reply(updateId, sender, adminHelp(false));
                else reply(updateId, sender, greeting() + (store.isOwner(sender) ? "\n\n" + adminHelp(true) : ""));
            }
            case "/myid", "/id" -> reply(updateId, sender, "Sizning Telegram ID: " + sender);
            case "/admin" -> {
                if (authorize(updateId, sender, true)) reply(updateId, sender, adminHelp(true));
            }
            case "/admins" -> {
                if (authorize(updateId, sender, true)) {
                    StringBuilder list = new StringBuilder("Amaldagi adminlar (jami 3 tagacha):\n");
                    store.admins().forEach(a -> list.append(a.id()).append(a.owner() ? " — asosiy admin\n" : " — admin\n"));
                    reply(updateId, sender, list.toString(), true);
                }
            }
            case "/addadmin" -> addAdmin(updateId, sender, arguments);
            case "/removeadmin" -> removeAdmin(updateId, sender, arguments);
            case "/transferowner" -> transferOwner(updateId, sender, arguments);
            case "/leaveadmin" -> {
                if (authorize(updateId, sender, true)) reply(updateId, sender, "Avval asosiy adminlikni boshqa adminga topshiring:\n/transferowner ID TASDIQLAYMAN");
            }
            case "/requests" -> {
                if (!authorize(updateId, sender, true)) return;
                StringBuilder list = new StringBuilder("Oxirgi 10 murojaat:\n");
                store.recentSubmissions().forEach(s -> list.append("#").append(s.id()).append(" — ")
                        .append(s.accepted() ? "Qabul qilindi" : "Tekshiruvda").append("\n"));
                list.append("\nKo'rish: /view RAQAM");
                reply(updateId, sender, list.toString(), true);
            }
            case "/view" -> {
                if (!authorize(updateId, sender, true)) return;
                Long id = number(arguments);
                var submission = id == null ? java.util.Optional.<Submission>empty() : store.submission(id);
                if (submission.isEmpty()) {
                    reply(updateId, sender, "Murojaat topilmadi. Namuna: /view 1", true);
                } else if (submission.get().accepted()) {
                    reply(updateId, sender, details(submission.get()), true);
                } else {
                    store.enqueueReview("reply:" + updateId, sender, details(submission.get()), id);
                }
            }
            case "/reply" -> reply(updateId, sender, "Bot orqali javob yuborish funksiyasi mavjud emas. Mas'ullar murojaatda ko'rsatilgan telefon orqali aloqaga chiqadi.");
            default -> reply(updateId, sender, "Buyruq topilmadi. Yordam uchun /start, ID uchun /myid yuboring.");
        }
    }

    private void addAdmin(long updateId, long sender, String arguments) {
        if (!authorize(updateId, sender, true)) return;
        Long id = number(arguments);
        if (id == null) { reply(updateId, sender, "Namuna: /addadmin 123456789\nYangi admin avval botda /start bosishi kerak."); return; }
        if (store.isAdmin(id)) { reply(updateId, sender, "Bu foydalanuvchi allaqachon admin."); return; }
        if (store.admins().size() >= 3) { reply(updateId, sender, "Jami 3 ta admin bo'lishi mumkin: siz va yana 2 kishi. Avval /removeadmin ID orqali joy bo'shating."); return; }
        if (!store.knownUser(id)) { reply(updateId, sender, "Bu foydalanuvchi avval botda /start bosib, /myid orqali ID olishi kerak."); return; }
        store.addAdmin(id);
        reply(updateId, sender, "✅ Admin qo'shildi: " + id);
        store.enqueue("admin-added:" + updateId, id, "✅ Siz admin etib tayinlandingiz.\n" + adminHelp(false), true);
    }

    private void removeAdmin(long updateId, long sender, String arguments) {
        if (!authorize(updateId, sender, true)) return;
        Long id = number(arguments);
        if (id == null || !store.isAdmin(id)) { reply(updateId, sender, "Admin topilmadi. Namuna: /removeadmin 123456789"); return; }
        if (id == sender) { reply(updateId, sender, "Chiqish uchun avval asosiy adminlikni topshiring:\n/transferowner ID TASDIQLAYMAN"); return; }
        store.removeAdmin(id);
        reply(updateId, sender, "Adminlik olib tashlandi: " + id);
        store.enqueue("admin-removed:" + updateId, id, "Sizning adminlik huquqingiz olib tashlandi.", false);
    }

    private void transferOwner(long updateId, long sender, String arguments) {
        if (!authorize(updateId, sender, true)) return;
        String[] parts = arguments.split("\\s+");
        Long id = number(parts[0]);
        if (parts.length != 2 || !"TASDIQLAYMAN".equals(parts[1]) || id == null) {
            reply(updateId, sender, "Bu amal asosiy adminlikni tanlangan adminga topshiradi va sizni adminlikdan chiqaradi.\n"
                    + "Rozilik uchun: /transferowner ID TASDIQLAYMAN\nID avval /admins ro'yxatida bo'lishi kerak.");
            return;
        }
        if (id == sender || !store.isAdmin(id)) { reply(updateId, sender, "Boshqa amaldagi adminning ID sini kiriting. Ro'yxat: /admins"); return; }
        store.removeAdmin(sender);
        store.promoteOwner(id);
        reply(updateId, sender, "✅ Asosiy adminlik " + id + " ga topshirildi. Siz adminlikdan chiqdingiz.");
        store.enqueue("owner-transfer:" + updateId, id, "✅ Endi siz asosiy adminsiz.\n" + adminHelp(true), true);
    }

    private void sendMedia(long updateId, Submission submission, Message message) {
        var media = message.media();
        for (var admin : store.admins()) store.enqueueMedia("media:" + updateId + ":" + admin.id(), admin.id(),
                "📎 Murojaat #" + submission.id() + " uchun ilova", media.type(), media.fileId());
    }
    private boolean authorize(long updateId, long sender, boolean ownerOnly) {
        if (ownerOnly ? store.isOwner(sender) : store.isAdmin(sender)) return true;
        reply(updateId, sender, "⛔ Bu buyruq uchun huquqingiz yo'q.");
        return false;
    }
    private Long number(String value) {
        try { long id = Long.parseLong(value); return id > 0 ? id : null; }
        catch (NumberFormatException ignored) { return null; }
    }
    private void reply(long updateId, long chatId, String body) { reply(updateId, chatId, body, false); }
    private void reply(long updateId, long chatId, String body, boolean adminOnly) {
        store.enqueue("reply:" + updateId, chatId, body, adminOnly);
    }
    public String template() {
        if (!properties.requireContact()) return "Voqeani o'z so'zlaringiz bilan yozing. Imkon bo'lsa, joyini ham ko'rsating.";
        return "📍 Hudud: (sanoat zonasi nomi yoki manzil)\n"
                + "📝 Holat: (sodir bo'lgan voqeani qisqacha bayon eting)"
                + (properties.requireContact() ? "\nIsm:\nFamiliya:\nTelefon:\nYashash joyi:" : "");
    }
    public String greeting() {
        return "Assalomu alaykum, hurmatli fuqaro!\n"
                + "Agar faoliyatingiz davomida davlat organlari yoki boshqa tashkilotlar "
                + "vakillari tomonidan noqonuniy talablar, asossiz aralashuv, bosim "
                + "yoki korrupsiya holatlariga duch kelsangiz, bizga xabar bering.\n\n"
                + "Murojaatingizni bitta xabarda yuboring.\n" + template()
                + "\n📎 Foto yoki video: (mavjud bo'lsa, biriktiring)"
                + "\n🔒 Murojaatingiz maxfiyligi ta'minlanadi.";
    }
    private String adminHelp(boolean owner) {
        if (!owner) return "Arizalar sizga shu chatda avtomatik yuboriladi.\nTekshirgach, «Qabul qilish» tugmasini bosing.";
        return "Admin panel:\n/requests — oxirgi murojaatlar\n/view RAQAM — murojaatni ko'rish\n/myid — Telegram ID"
                + "\n/admins — adminlar ro'yxati\n/addadmin ID — admin qo'shish (yana 2 kishigacha)\n/removeadmin ID — adminni olib tashlash\n/transferowner ID TASDIQLAYMAN — asosiy adminlikni topshirish va chiqish";
    }
    private String details(Submission submission) {
        var form = submission.form();
        StringBuilder text = new StringBuilder("📨 Yangi murojaat #").append(submission.id())
                .append(submission.accepted() ? " — qabul qilindi" : " — tekshiruvda");
        if (!form.region().isBlank()) text.append("\n📍 Hudud: ").append(form.region());
        text.append("\n📝 Holat: ").append(form.incident());
        if (form.firstName() != null) text.append("\nIsm: ").append(form.firstName());
        if (form.lastName() != null) text.append("\nFamiliya: ").append(form.lastName());
        if (form.address() != null) text.append("\nYashash joyi: ").append(form.address());
        if (form.phone() != null) text.append("\nTelefon: ").append(form.phone());
        text.append("\n\nFoydalanuvchi ID: ").append(submission.userId());
        if (submission.username() != null) text.append("\nTelegram: @").append(submission.username());
        return text.toString();
    }
}
