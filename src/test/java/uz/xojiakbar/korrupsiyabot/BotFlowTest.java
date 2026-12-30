package uz.xojiakbar.korrupsiyabot;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import uz.xojiakbar.korrupsiyabot.persistence.BotStore;
import uz.xojiakbar.korrupsiyabot.service.BotHandler;
import uz.xojiakbar.korrupsiyabot.service.OwnerBootstrap;
import uz.xojiakbar.korrupsiyabot.telegram.TelegramUpdate;
import uz.xojiakbar.korrupsiyabot.telegram.TelegramUpdate.*;
import java.util.List;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:flow;DB_CLOSE_DELAY=-1", "bot.polling-enabled=false", "bot.token=", "bot.owner-id=101", "bot.require-contact=true"})
class BotFlowTest {
    @Autowired BotHandler handler;
    @Autowired BotStore store;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate transaction;
    @Autowired OwnerBootstrap bootstrap;
    long counter;

    @BeforeEach void reset() {
        for (String table : List.of("outbox", "processed_updates", "submissions", "bot_users", "bot_admins")) jdbc.update("DELETE FROM " + table);
        jdbc.update("DELETE FROM app_state WHERE state_key <> 'admin_lock'");
        transaction.executeWithoutResult(status -> store.initializeOwner(101));
        counter = 1000;
    }
    TelegramUpdate text(long userId, String text) {
        return new TelegramUpdate(++counter, new Message(counter, new User(userId, false, "person" + userId, "Person"),
                new Chat(userId, "private"), text, null, null, null, null));
    }
    void send(long userId, String value) { handler.handle(text(userId, value)); }
    void add(long userId) { send(userId, "/start"); send(101, "/addadmin " + userId); }
    // Simulate successful delivery without erasing the notification/authorization history.
    void clearOutbox() { jdbc.update("UPDATE outbox SET status='SENT' WHERE status='PENDING'"); }
    List<String> replies(long chatId) { return jdbc.queryForList("SELECT body FROM outbox WHERE chat_id=? AND status='PENDING'", String.class, chatId); }
    long submissionId() { return jdbc.queryForObject("SELECT MAX(id) FROM submissions", Long.class); }

    @Test void startIncludesFullSingleMessageTemplate() {
        send(200, "/start");
        assertThat(replies(200)).singleElement().asString().contains("Assalomu alaykum, hurmatli fuqaro", "Hudud:", "Holat:", "Ism:", "Familiya:", "Yashash joyi:", "Telefon:");
    }
    @Test void ordinaryUserCannotAddAdminOrReadApplications() {
        send(200, "/addadmin 201"); send(200, "/requests"); send(200, "/view 1"); send(200, "/transferowner 201 TASDIQLAYMAN");
        assertThat(store.admins()).hasSize(1);
        assertThat(replies(200)).allMatch(body -> body.contains("huquqingiz yo'q"));
    }
    @Test void ownerCanAddExactlyTwoMoreAdmins() {
        add(102); add(103); add(104);
        assertThat(store.admins()).extracting(BotStore.Admin::id).containsExactly(101L, 102L, 103L);
        assertThat(replies(101).getLast()).contains("Jami 3 ta");
    }
    @Test void onlyOwnerCanSeeAdminListEvenIfOtherAdminsTypeTheCommandManually() {
        add(102); add(103); clearOutbox();
        send(101, "/admins");
        assertThat(replies(101)).singleElement().asString().contains("101", "102", "103", "asosiy admin");
        for (long user : new long[]{102, 103, 200}) {
            send(user, "/admins");
            assertThat(replies(user)).singleElement().asString().contains("huquqingiz yo'q").doesNotContain("101", "102", "103");
        }
    }
    @Test void secondaryAdminHelpDoesNotExposeAdminListOrManagementCommands() {
        add(102); clearOutbox();
        for (String command : List.of("/start", "/help")) send(102, command);
        assertThat(replies(102)).allSatisfy(body -> assertThat(body).contains("avtomatik", "Qabul qilish")
                .doesNotContain("/reply", "/requests", "/view", "/admin", "/addadmin", "/removeadmin", "/transferowner", "/leaveadmin", "103"));
        send(101, "/admin");
        assertThat(replies(101)).singleElement().asString().contains("/admins", "/addadmin", "/removeadmin", "/transferowner");
    }
    @Test void adminListOwnershipFollowsTransferAndRemovedAdminsCannotReadIt() {
        add(102); add(103);
        send(101, "/transferowner 102 TASDIQLAYMAN"); clearOutbox();
        send(102, "/admins"); send(101, "/admins"); send(103, "/admins");
        assertThat(replies(102)).singleElement().asString().contains("102", "103").doesNotContain("101");
        assertThat(replies(101)).singleElement().asString().contains("huquqingiz yo'q");
        assertThat(replies(103)).singleElement().asString().contains("huquqingiz yo'q");
    }
    @Test void adminMustStartBotAndCannotAppointOthers() {
        send(101, "/addadmin 102");
        assertThat(store.isAdmin(102)).isFalse();
        add(102);
        send(103, "/myid"); send(102, "/addadmin 103");
        assertThat(store.isAdmin(103)).isFalse();
    }
    @Test void formIsSavedAndNotifiedToAllThreeAdminsWithAcknowledgement() {
        add(102); add(103); clearOutbox();
        send(200, FormParserTest.VALID);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM submissions", Long.class)).isEqualTo(1);
        for (long admin : new long[]{101,102,103}) assertThat(replies(admin)).singleElement().asString().contains("Xojiakbar", "+998901234567", "Holat:");
        assertThat(replies(200)).singleElement().asString().contains("tekshiruvga yuborildi");
        for (long admin : new long[]{101,102,103}) assertThat(replies(admin)).singleElement().asString().doesNotContain("/reply");
    }
    @Test void onlyFirstAdminAcceptanceNotifiesApplicant() {
        add(102);
        clearOutbox();
        send(200, FormParserTest.VALID);
        long id = submissionId();
        assertThat(store.pending()).filteredOn(d -> d.adminOnly()).extracting(BotStore.Delivery::reviewId)
                .containsExactlyInAnyOrder(id, id);
        clearOutbox();
        for (long sender : new long[]{201, 102, 101}) {
            var message = text(sender, "").message();
            var callback = new Callback("click", message.from(), message, "accept:" + id);
            handler.handle(new TelegramUpdate(++counter, null, callback));
            if (sender == 201) assertThat(replies(200)).isEmpty();
        }
        assertThat(replies(200)).singleElement().asString().contains("Arizangiz qabul qilindi!");
        assertThat(store.submission(id).orElseThrow().accepted()).isTrue();
    }
    @Test void sameTelegramUpdateDoesNotDuplicateSubmissionOrNotifications() {
        var update = text(200, FormParserTest.VALID);
        handler.handle(update); handler.handle(update);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM submissions", Long.class)).isEqualTo(1);
        assertThat(replies(200)).hasSize(1);
        assertThat(store.nextOffset()).isEqualTo(update.updateId() + 1);
    }
    @Test void incompleteFormIsNotSaved() {
        send(200, "Hudud: Jizzax sanoat zonasi\nHolat: Noqonuniy to'lov talab qilindi.");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM submissions", Long.class)).isZero();
        assertThat(replies(101)).isEmpty();
        assertThat(replies(200)).singleElement().asString().contains("Ism, familiya");
    }
    @Test void ignoresGroupChatsSoPersonalDataNeverAppearsInGroups() {
        var update = new TelegramUpdate(++counter, new Message(1, new User(200, false, "user", "Name"),
                new Chat(-500, "group"), FormParserTest.VALID, null, null, null, null));
        handler.handle(update);
        assertThat(store.pending()).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM submissions", Long.class)).isZero();
    }
    @Test void photoCaptionAndAlbumAreDeliveredWithoutForwardingUserIdentity() {
        add(102); add(103); clearOutbox();
        handler.handle(new TelegramUpdate(++counter, new Message(1, new User(200, false, "citizen", "Name"),
                new Chat(200, "private"), null, FormParserTest.VALID, List.of(new Photo("SMALL"), new Photo("BIG")), null, "album1")));
        handler.handle(new TelegramUpdate(++counter, new Message(2, new User(200, false, "citizen", "Name"),
                new Chat(200, "private"), null, null, null, new Video("VIDEO"), "album1")));
        var media = store.pending().stream().filter(d -> d.mediaType() != null).toList();
        assertThat(media).hasSize(6);
        assertThat(media).extracting(BotStore.Delivery::fileId).containsOnly("BIG", "VIDEO");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM submissions", Long.class)).isEqualTo(1);
    }
    @Test void laterPhotoIsOnlyAttachedToItsOwnSendersSubmission() {
        send(200, FormParserTest.VALID); clearOutbox();
        handler.handle(new TelegramUpdate(++counter, new Message(1, new User(201, false, null, "Other"),
                new Chat(201, "private"), null, null, List.of(new Photo("OTHER")), null, null)));
        assertThat(store.pending()).noneMatch(d -> d.mediaType() != null);
    }
    @Test void transferRemovesPreviousOwnerAndDoesNotRegrantOnBootstrap() {
        add(102); add(103);
        send(200, FormParserTest.VALID);
        send(101, "/transferowner 102 TASDIQLAYMAN");
        assertThat(store.isOwner(102)).isTrue();
        assertThat(store.isAdmin(101)).isFalse();
        bootstrap.run(null);
        assertThat(store.isAdmin(101)).isFalse();
        clearOutbox();
        send(101, "/requests");
        assertThat(replies(101)).singleElement().asString().contains("huquqingiz yo'q");
        send(102, "/removeadmin 103");
        assertThat(store.isAdmin(103)).isFalse();
    }
    @Test void transferNeedsExplicitConfirmationAndExistingAdmin() {
        add(102);
        send(101, "/transferowner 102");
        assertThat(store.isOwner(101)).isTrue();
        send(101, "/transferowner 999 TASDIQLAYMAN");
        assertThat(store.isOwner(101)).isTrue();
    }
    @Test void revokeCancelsQueuedSensitiveMessagesAndOnlyOwnerManagesMembership() {
        add(102); send(200, FormParserTest.VALID); send(101, "/removeadmin 102");
        assertThat(store.pending()).noneMatch(d -> d.chatId() == 102 && d.adminOnly());
        add(103); send(103, "/leaveadmin");
        assertThat(store.isAdmin(103)).isTrue();
        send(101, "/removeadmin 103");
        assertThat(store.isAdmin(103)).isFalse();
        send(101, "/leaveadmin");
        assertThat(store.isOwner(101)).isTrue();
    }
    @Test void botReplyIsDisabledForOwnerAdminsAndUsers() {
        add(102); send(200, FormParserTest.VALID); long id = submissionId(); clearOutbox();
        for (long sender : new long[]{101, 102, 201}) {
            send(sender, "/reply " + id + " Bot orqali yuborilmasin");
            assertThat(replies(sender)).singleElement().asString().contains("funksiyasi mavjud emas");
        }
        assertThat(replies(200)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM outbox WHERE dedup_key LIKE 'answer:%'", Long.class)).isZero();
    }
    @Test void secondaryAdminsCannotAccessOwnerSectionsEvenByTypingCommands() {
        add(102); add(103); send(200, FormParserTest.VALID); clearOutbox();
        for (String command : List.of("/admin", "/admins", "/requests", "/view " + submissionId(),
                "/addadmin 200", "/removeadmin 103", "/transferowner 103 TASDIQLAYMAN", "/leaveadmin")) send(102, command);
        assertThat(replies(102)).hasSize(8).allSatisfy(body -> assertThat(body).contains("huquqingiz yo'q")
                .doesNotContain("Xojiakbar", "+998901234567"));
        assertThat(store.isOwner(101)).isTrue();
        assertThat(store.admins()).hasSize(3);
    }
    @Test void startupCancelsOldQueuedBotRepliesWithoutDiscardingApplications() {
        store.enqueue("answer:legacy", 200, "Eski versiyadagi javob", false);
        store.enqueue("submission:legacy", 101, "Saqlanadigan ariza", true);
        bootstrap.run(null);
        assertThat(store.pending()).extracting(BotStore.Delivery::body).containsExactly("Saqlanadigan ariza");
    }
    @Test void databaseTransactionRollsBackSubmissionWhenOutboxCannotBeWritten() {
        var update = text(200, FormParserTest.VALID);
        jdbc.execute("ALTER TABLE outbox ADD CONSTRAINT reject_admin_delivery CHECK(chat_id <> 101)");
        try {
            assertThatThrownBy(() -> handler.handle(update)).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM submissions", Long.class)).isZero();
            assertThat(store.processed(update.updateId())).isFalse();
            assertThat(store.nextOffset()).isZero();
        } finally {
            jdbc.execute("ALTER TABLE outbox DROP CONSTRAINT reject_admin_delivery");
        }
    }
    @Test void outboxIsImmediatelyAvailableAndHonorsRetryAfter() {
        send(200, FormParserTest.VALID);
        assertThat(store.pending()).hasSize(2);
        var failed = store.pending().getFirst();
        store.retry(failed, 120);
        assertThat(store.pending()).extracting(BotStore.Delivery::id).doesNotContain(failed.id());
        assertThat(jdbc.queryForObject("SELECT attempts FROM outbox WHERE id=?", Integer.class, failed.id())).isEqualTo(1);
    }
}
