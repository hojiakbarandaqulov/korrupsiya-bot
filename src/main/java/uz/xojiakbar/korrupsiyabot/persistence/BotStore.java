package uz.xojiakbar.korrupsiyabot.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import uz.xojiakbar.korrupsiyabot.domain.SubmissionForm;
import uz.xojiakbar.korrupsiyabot.telegram.TelegramUpdate.User;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.LinkedHashMap;

@Repository
public class BotStore {
    private final JdbcTemplate jdbc;
    public BotStore(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void lockAdmins() {
        jdbc.queryForObject("SELECT state_value FROM app_state WHERE state_key='admin_lock' FOR UPDATE", String.class);
    }
    public boolean ownerInitialized() { return state("owner_initialized").isPresent(); }
    public void initializeOwner(long id) {
        jdbc.update("INSERT INTO bot_admins(telegram_id,owner_role) VALUES (?,TRUE)", id);
        setState("owner_initialized", "true");
    }
    public boolean isOwner(long id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM bot_admins WHERE telegram_id=? AND owner_role=TRUE", Long.class, id) > 0;
    }
    public boolean isAdmin(long id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM bot_admins WHERE telegram_id=?", Long.class, id) > 0;
    }
    public List<Admin> admins() {
        return jdbc.query("SELECT telegram_id,owner_role FROM bot_admins ORDER BY owner_role DESC,telegram_id",
                (rs, n) -> new Admin(rs.getLong(1), rs.getBoolean(2)));
    }
    public void addAdmin(long id) { jdbc.update("INSERT INTO bot_admins(telegram_id,owner_role) VALUES (?,FALSE)", id); }
    public void removeAdmin(long id) {
        jdbc.update("DELETE FROM bot_admins WHERE telegram_id=?", id);
        jdbc.update("UPDATE outbox SET status='CANCELLED' WHERE chat_id=? AND admin_only=TRUE AND status='PENDING'", id);
    }
    public void promoteOwner(long id) { jdbc.update("UPDATE bot_admins SET owner_role=TRUE WHERE telegram_id=?", id); }
    public void remember(User user) {
        jdbc.update("MERGE INTO bot_users(telegram_id,username,first_name,last_seen) KEY(telegram_id) VALUES (?,?,?,?)",
                user.id(), user.username(), user.firstName(), now());
    }
    public boolean knownUser(long id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM bot_users WHERE telegram_id=?", Long.class, id) > 0;
    }
    public boolean processed(long updateId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM processed_updates WHERE update_id=?", Long.class, updateId) > 0;
    }
    public void complete(long updateId) {
        jdbc.update("INSERT INTO processed_updates(update_id) VALUES (?)", updateId);
        setState("last_update_id", Long.toString(Math.max(updateId, nextOffset() - 1)));
    }
    public long nextOffset() { return state("last_update_id").map(Long::parseLong).map(id -> id + 1).orElse(0L); }
    private Optional<String> state(String key) {
        return jdbc.query("SELECT state_value FROM app_state WHERE state_key=?", (rs, n) -> rs.getString(1), key).stream().findFirst();
    }
    private void setState(String key, String value) {
        jdbc.update("MERGE INTO app_state(state_key,state_value) KEY(state_key) VALUES (?,?)", key, value);
    }
    public Map<Long, String> commandMenuRoles() {
        Map<Long, String> roles = new LinkedHashMap<>();
        jdbc.query("SELECT state_key,state_value FROM app_state WHERE state_key LIKE 'command_menu:%'",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> roles.put(Long.parseLong(rs.getString(1).substring(13)), rs.getString(2)));
        return roles;
    }
    public void recordCommandMenu(long id, String role) { setState("command_menu:" + id, role); }
    public void clearCommandMenu(long id) { jdbc.update("DELETE FROM app_state WHERE state_key=?", "command_menu:" + id); }
    public Submission save(long updateId, User user, SubmissionForm form, String mediaGroupId) {
        jdbc.update("INSERT INTO submissions(update_id,telegram_id,username,first_name,last_name,address,phone,region,incident,media_group_id,created_at) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                updateId, user.id(), user.username(), form.firstName(), form.lastName(), form.address(), form.phone(),
                form.region(), form.incident(), mediaGroupId, now());
        return jdbc.query("SELECT * FROM submissions WHERE update_id=?", (rs, n) -> mapSubmission(rs), updateId).getFirst();
    }
    public Optional<Submission> submission(long id) {
        return jdbc.query("SELECT * FROM submissions WHERE id=?", (rs, n) -> mapSubmission(rs), id).stream().findFirst();
    }
    public boolean accept(long id, long adminId) {
        return jdbc.update("UPDATE submissions SET accepted_by=?, accepted_at=? WHERE id=? AND accepted_at IS NULL",
                adminId, now(), id) == 1;
    }

    public void enqueueReview(String key, long chatId, String body, long submissionId) {
        jdbc.update("INSERT INTO outbox(dedup_key,chat_id,body,admin_only,next_attempt_at,review_id) VALUES (?,?,?,TRUE,?,?)",
                key, chatId, body, now(), submissionId);
    }

    public void cancelLegacyReplies() {
        jdbc.update("UPDATE outbox SET status='CANCELLED' WHERE status='PENDING' AND dedup_key LIKE 'answer:%'");
    }
    public List<Submission> recentSubmissions() {
        return jdbc.query("SELECT * FROM submissions ORDER BY id DESC LIMIT 10", (rs, n) -> mapSubmission(rs));
    }
    private Submission mapSubmission(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Submission(rs.getLong("id"), rs.getLong("telegram_id"), rs.getString("username"),
                new SubmissionForm(rs.getString("first_name"), rs.getString("last_name"), rs.getString("address"), rs.getString("phone"),
                        rs.getString("region"), rs.getString("incident")), rs.getTimestamp("accepted_at") != null);
    }
    public Optional<Submission> attachmentTarget(long userId, String mediaGroupId) {
        if (mediaGroupId != null) return jdbc.query("SELECT * FROM submissions WHERE telegram_id=? AND media_group_id=? ORDER BY id DESC LIMIT 1",
                (rs, n) -> mapSubmission(rs), userId, mediaGroupId).stream().findFirst();
        return jdbc.query("SELECT * FROM submissions WHERE telegram_id=? AND created_at>=? ORDER BY id DESC LIMIT 1",
                (rs, n) -> mapSubmission(rs), userId, now().minusMinutes(10)).stream().findFirst();
    }
    public void enqueue(String key, long chatId, String body, boolean adminOnly) {
        jdbc.update("INSERT INTO outbox(dedup_key,chat_id,body,admin_only,next_attempt_at) SELECT ?,?,?,?,? WHERE NOT EXISTS (SELECT 1 FROM outbox WHERE dedup_key=?)",
                key, chatId, body, adminOnly, now(), key);
    }
    public List<Delivery> pending() {
        return jdbc.query("SELECT * FROM outbox WHERE status='PENDING' AND next_attempt_at <= ? ORDER BY id LIMIT 20",
                (rs, n) -> new Delivery(rs.getLong("id"), rs.getLong("chat_id"), rs.getString("body"),
                        rs.getBoolean("admin_only"), rs.getInt("attempts"), rs.getString("media_type"), rs.getString("file_id"), rs.getObject("review_id", Long.class)), now());
    }
    public void enqueueMedia(String key, long chatId, String caption, String mediaType, String fileId) {
        jdbc.update("INSERT INTO outbox(dedup_key,chat_id,body,admin_only,media_type,file_id,next_attempt_at) SELECT ?,?,?,TRUE,?,?,? WHERE NOT EXISTS (SELECT 1 FROM outbox WHERE dedup_key=?)",
                key, chatId, caption, mediaType, fileId, now(), key);
    }
    public void delivered(long id) { jdbc.update("UPDATE outbox SET status='SENT' WHERE id=?", id); }
    public void cancelled(long id) { jdbc.update("UPDATE outbox SET status='CANCELLED' WHERE id=?", id); }
    public void retry(Delivery delivery, int retryAfterSeconds) {
        int delay = Math.max(retryAfterSeconds, (int) Math.min(3600, 5L << Math.min(delivery.attempts(), 9)));
        jdbc.update("UPDATE outbox SET attempts=attempts+1,next_attempt_at=? WHERE id=?", now().plusSeconds(delay), delivery.id());
    }
    // Match the database's TIMESTAMP(6) precision, avoiding rounding a new job into the future.
    private LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(java.time.temporal.ChronoUnit.MICROS); }
    public record Admin(long id, boolean owner) {}
    public record Submission(long id, long userId, String username, SubmissionForm form, boolean accepted) {}
    public record Delivery(long id, long chatId, String body, boolean adminOnly, int attempts, String mediaType, String fileId, Long reviewId) {
        public Delivery(long id, long chatId, String body, boolean adminOnly, int attempts, String mediaType, String fileId) {
            this(id, chatId, body, adminOnly, attempts, mediaType, fileId, null);
        }
    }
}
