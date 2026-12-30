package uz.xojiakbar.korrupsiyabot;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import uz.xojiakbar.korrupsiyabot.config.BotProperties;
import uz.xojiakbar.korrupsiyabot.persistence.BotStore.Delivery;
import uz.xojiakbar.korrupsiyabot.telegram.TelegramApiException;
import uz.xojiakbar.korrupsiyabot.telegram.TelegramClient;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import static org.assertj.core.api.Assertions.*;

class TelegramClientTest {
    HttpServer server;
    TelegramClient client;
    AtomicReference<String> response = new AtomicReference<>();
    AtomicReference<String> request = new AtomicReference<>();
    AtomicReference<String> path = new AtomicReference<>();
    JsonMapper json = JsonMapper.builder().build();
    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            path.set(exchange.getRequestURI().getPath());
            request.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = response.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes); exchange.close();
        });
        server.start();
        client = new TelegramClient(new BotProperties("NOT_A_REAL_TOKEN", "demo_bot", 101, false,
                "http://127.0.0.1:" + server.getAddress().getPort(), 1, true));
        response.set("{\"ok\":true,\"result\":true}");
    }
    @AfterEach void stop() { server.stop(0); }
    @Test void parsesPhotoUpdatesAndSendsOffsetWithLongPolling() {
        response.set("{\"ok\":true,\"result\":[{\"update_id\":10,\"unused\":true,\"message\":{\"message_id\":2,\"from\":{\"id\":200,\"is_bot\":false,\"first_name\":\"Name\"},\"chat\":{\"id\":200,\"type\":\"private\"},\"caption\":\"Hudud: Jizzax\",\"photo\":[{\"file_id\":\"FILE\",\"width\":100}]}}]}");
        var updates = client.updates(10);
        assertThat(updates).hasSize(1);
        assertThat(updates.getFirst().message().media().fileId()).isEqualTo("FILE");
        assertThat(json.readTree(request.get()).path("offset").asLong()).isEqualTo(10);
    }
    @Test void textCanBeCopiedAndForwardedAndIsNotInterpretedAsHtml() {
        client.send(new Delivery(1, 200, "<script>plain text</script>", false, 0, null, null));
        JsonNode body = json.readTree(request.get());
        assertThat(path.get()).endsWith("/sendMessage");
        assertThat(body.path("protect_content").asBoolean()).isFalse();
        assertThat(body.has("parse_mode")).isFalse();
    }
    @Test void adminReviewIncludesInlineButton() {
        client.send(new Delivery(1, 101, "Murojaat #42", true, 0, null, null, 42L));
        var button = json.readTree(request.get()).path("reply_markup").path("inline_keyboard").get(0).get(0);
        assertThat(button.path("callback_data").asText()).isEqualTo("accept:42");
        assertThat(button.path("text").asText()).contains("Qabul qilish");
    }
    @Test void ownerCommandsAreScopedToOneChatAndCanBeRemoved() {
        client.setCommands(6804133156L, uz.xojiakbar.korrupsiyabot.telegram.CommandMenuService.commandsFor("OWNER"));
        JsonNode body = json.readTree(request.get());
        assertThat(path.get()).endsWith("/setMyCommands");
        assertThat(body.path("scope").path("type").asText()).isEqualTo("chat");
        assertThat(body.path("scope").path("chat_id").asLong()).isEqualTo(6804133156L);
        assertThat(body.path("commands").toString()).contains("admins", "addadmin");
        client.deleteChatCommands(6804133156L);
        assertThat(path.get()).endsWith("/deleteMyCommands");
        assertThat(json.readTree(request.get()).path("scope").path("chat_id").asLong()).isEqualTo(6804133156L);
    }
    @Test void reusesPhotoAndVideoFileIds() {
        client.send(new Delivery(1, 101, "Murojaat #1", true, 0, "PHOTO", "PHOTO_ID"));
        assertThat(path.get()).endsWith("/sendPhoto");
        assertThat(json.readTree(request.get()).path("photo").asText()).isEqualTo("PHOTO_ID");
        assertThat(json.readTree(request.get()).path("protect_content").asBoolean()).isFalse();
        client.send(new Delivery(2, 101, "Murojaat #1", true, 0, "VIDEO", "VIDEO_ID"));
        assertThat(path.get()).endsWith("/sendVideo");
        assertThat(json.readTree(request.get()).path("protect_content").asBoolean()).isFalse();
    }
    @Test void preservesRetryAfterWithoutLeakingTokenOrRemoteText() {
        response.set("{\"ok\":false,\"error_code\":429,\"description\":\"NOT_A_REAL_TOKEN and private data\",\"parameters\":{\"retry_after\":42}}");
        assertThatThrownBy(() -> client.botUsername()).isInstanceOfSatisfying(TelegramApiException.class, ex -> {
            assertThat(ex.retryAfter()).isEqualTo(42);
            assertThat(ex.getMessage()).doesNotContain("NOT_A_REAL_TOKEN", "private data");
        });
    }
}
