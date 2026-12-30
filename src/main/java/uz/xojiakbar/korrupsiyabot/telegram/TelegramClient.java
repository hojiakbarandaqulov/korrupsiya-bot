package uz.xojiakbar.korrupsiyabot.telegram;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import uz.xojiakbar.korrupsiyabot.config.BotProperties;
import uz.xojiakbar.korrupsiyabot.persistence.BotStore.Delivery;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class TelegramClient {
    private final BotProperties properties;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final JsonMapper json = JsonMapper.builder().build();
    public TelegramClient(BotProperties properties) { this.properties = properties; }

    public String botUsername() { return call("getMe", Map.of()).path("username").asText(); }
    public boolean hasWebhook() { return !call("getWebhookInfo", Map.of()).path("url").asText("").isBlank(); }
    public void setCommands(Long chatId, List<Map<String, String>> commands) {
        Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("commands", commands);
        payload.put("scope", chatId == null ? Map.of("type", "default") : Map.of("type", "chat", "chat_id", chatId));
        call("setMyCommands", payload);
    }
    public void deleteChatCommands(long chatId) {
        call("deleteMyCommands", Map.of("scope", Map.of("type", "chat", "chat_id", chatId)));
    }
    public List<TelegramUpdate> updates(long offset) {
        JsonNode result = call("getUpdates", Map.of("offset", offset, "timeout", properties.pollTimeoutSeconds(),
                "allowed_updates", List.of("message", "callback_query"), "limit", 30));
        List<TelegramUpdate> updates = new ArrayList<>();
        for (JsonNode node : result) updates.add(json.treeToValue(node, TelegramUpdate.class));
        return updates;
    }
    public void send(Delivery delivery) {
        if (delivery.mediaType() != null) {
            boolean photo = "PHOTO".equals(delivery.mediaType());
            call(photo ? "sendPhoto" : "sendVideo", Map.of("chat_id", delivery.chatId(),
                    photo ? "photo" : "video", delivery.fileId(), "caption", delivery.body(), "protect_content", false));
        } else {
            Map<String, Object> payload = new java.util.HashMap<>();
            payload.put("chat_id", delivery.chatId());
            payload.put("text", delivery.body());
            payload.put("protect_content", false);
            payload.put("link_preview_options", Map.of("is_disabled", true));
            if (delivery.reviewId() != null) {
                var button = Map.of("text", "✅ Qabul qilish", "callback_data", "accept:" + delivery.reviewId());
                payload.put("reply_markup", Map.of("inline_keyboard", List.of(List.of(button))));
            }
            call("sendMessage", payload);
        }
    }
    public void answerCallback(String id, String text) {
        call("answerCallbackQuery", Map.of("callback_query_id", id, "text", text));
    }

    private JsonNode call(String method, Map<String, ?> payload) {
        try {
            URI uri = URI.create(properties.apiBaseUrl() + "/bot" + properties.token() + "/" + method);
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(properties.pollTimeoutSeconds() + 15L))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode body = json.readTree(response.body());
            if (!body.path("ok").asBoolean(false)) {
                throw new TelegramApiException(body.path("error_code").asInt(response.statusCode()),
                        body.path("parameters").path("retry_after").asInt(0));
            }
            return body.path("result");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new TelegramApiException(0, 5);
        } catch (IOException | IllegalArgumentException failure) {
            throw new TelegramApiException(0, 5);
        } catch (TelegramApiException expected) {
            throw expected;
        } catch (RuntimeException unexpected) {
            throw new TelegramApiException(0, 5);
        }
    }
}
