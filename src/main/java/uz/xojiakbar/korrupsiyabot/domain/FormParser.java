package uz.xojiakbar.korrupsiyabot.domain;

import org.springframework.stereotype.Component;
import uz.xojiakbar.korrupsiyabot.config.BotProperties;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@Component
public class FormParser {
    private final BotProperties properties;
    public FormParser(BotProperties properties) { this.properties = properties; }

    public SubmissionForm parse(String text) {
        if (text == null || text.length() > 3900) throw invalid();
        if (!properties.requireContact() && !text.isBlank()
                && !(text.matches("(?is).*\\b(hudud|hududi)\\s*:.*")
                && text.matches("(?is).*\\b(holat|voqea|murojaat)\\s*:.*"))) {
            if (text.length() > 2500) throw new IllegalArgumentException("Murojaat 2500 belgidan oshmasin.");
            return new SubmissionForm(null, null, null, null, "", text.strip());
        }
        Map<String, String> fields = new HashMap<>();
        String currentKey = null;
        for (String line : text.strip().split("\\R")) {
            if (line.isBlank()) continue;
            String[] pair = line.split(":", 2);
            String key = pair.length == 2 ? fieldKey(pair[0]) : null;
            if (key != null) {
                if (fields.putIfAbsent(key, pair[1].strip()) != null)
                    throw new IllegalArgumentException("Har bir maydonni faqat bir marta yozing.");
                currentKey = key;
            } else if ("incident".equals(currentKey)) {
                fields.put(currentKey, fields.get(currentKey) + "\n" + line.strip());
            } else throw invalid();
        }
        String region = fields.getOrDefault("region", "");
        String incident = fields.getOrDefault("incident", "");
        if (region.length() < 3 || region.length() > 250 || placeholder(region))
            throw new IllegalArgumentException("Hududga sanoat zonasi nomi yoki aniq manzilni yozing (3-250 belgi).");
        if (incident.length() < 10 || incident.length() > 2500 || placeholder(incident))
            throw new IllegalArgumentException("Holatga sodir bo'lgan voqeani yozing (10-2500 belgi).");
        String first = fields.get("first");
        String last = fields.get("last");
        String phone = fields.get("phone");
        if (properties.requireContact() && (first == null || last == null || phone == null || fields.get("address") == null))
            throw new IllegalArgumentException("Ism, familiya, yashash joyi va telefonni ham shu xabarga kiriting.");
        if ((first != null && !validName(first)) || (last != null && !validName(last)))
            throw new IllegalArgumentException("Ism va familiyani 2-80 ta harf bilan yozing.");
        if (phone != null) {
            phone = phone.replaceAll("[\\s()\\-]", "");
            if (phone.matches("\\d{9}")) phone = "+998" + phone;
            else if (phone.matches("998\\d{9}")) phone = "+" + phone;
            if (!phone.matches("\\+998\\d{9}") || phone.endsWith("000000000"))
                throw new IllegalArgumentException("Telefon raqamini +998901234567 ko'rinishida yozing.");
        }
        String address = fields.get("address");
        if (address != null && (address.length() < 3 || address.length() > 250 || placeholder(address)))
            throw new IllegalArgumentException("Yashash joyini to'liq yozing (3-250 belgi).");
        return new SubmissionForm(first, last, address, phone, region, incident);
    }

    private String fieldKey(String label) {
        String normalized = label.replaceAll("[^\\p{L}\\s]", "").strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "ism", "ismi", "ismim" -> "first";
            case "familiya", "familya", "familiyasi" -> "last";
            case "yashash joyi", "turgan joyi", "manzil" -> "address";
            case "telefon", "telefon raqami", "nomer" -> "phone";
            case "hudud", "hududi" -> "region";
            case "holat", "voqea", "murojaat" -> "incident";
            default -> null;
        };
    }
    private boolean validName(String name) {
        return name.length() >= 2 && name.length() <= 80 && !placeholder(name)
                && name.matches("[\\p{L}][\\p{L}\\p{M} '\u2018\u2019\u02bb\u02bc-]*");
    }
    private boolean placeholder(String value) {
        String normalized = value.toLowerCase(Locale.ROOT);
        return normalized.contains("[ism") || normalized.contains("[familiya") || normalized.contains("[hudud")
                || normalized.contains("[holat") || normalized.equals("(sanoat zonasi nomi yoki manzil)")
                || normalized.equals("(sodir bo'lgan voqeani qisqacha bayon eting)") || value.equals("...");
    }
    private IllegalArgumentException invalid() {
        return new IllegalArgumentException("Hudud va Holat maydonlarini bitta xabarda yuboring.");
    }
}
