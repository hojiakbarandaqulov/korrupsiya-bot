package uz.xojiakbar.korrupsiyabot.telegram;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TelegramUpdate(@JsonProperty("update_id") long updateId, Message message,
                             @JsonProperty("callback_query") Callback callback) {
    public TelegramUpdate(long updateId, Message message) { this(updateId, message, null); }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Callback(String id, User from, Message message, String data) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Message(@JsonProperty("message_id") long messageId, User from, Chat chat, String text,
                          String caption, List<Photo> photo, Video video,
                          @JsonProperty("media_group_id") String mediaGroupId) {
        public String content() { return text != null ? text : caption; }
        public Media media() {
            if (photo != null && !photo.isEmpty()) return new Media("PHOTO", photo.getLast().fileId());
            if (video != null) return new Media("VIDEO", video.fileId());
            return null;
        }
    }
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Photo(@JsonProperty("file_id") String fileId) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Video(@JsonProperty("file_id") String fileId) {}
    public record Media(String type, String fileId) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record User(long id, @JsonProperty("is_bot") boolean bot, String username,
                       @JsonProperty("first_name") String firstName) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Chat(long id, String type) {}
}
