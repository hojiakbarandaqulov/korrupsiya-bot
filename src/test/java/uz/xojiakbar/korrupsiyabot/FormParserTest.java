package uz.xojiakbar.korrupsiyabot;

import org.junit.jupiter.api.Test;
import uz.xojiakbar.korrupsiyabot.config.BotProperties;
import uz.xojiakbar.korrupsiyabot.domain.FormParser;
import static org.assertj.core.api.Assertions.*;

class FormParserTest {
    static final String VALID = "📍 Hudud: Jizzax sanoat zonasi\n📝 Holat: Vakil mendan noqonuniy to'lov talab qildi.\n"
            + "Ism: Xojiakbar\nFamiliya: Andaqulov\nYashash joyi: Jizzax shahri, Zargarlik MFY\nTelefon: +998 (90) 123-45-67";
    private FormParser parser(boolean required) {
        return new FormParser(new BotProperties("", "sample_bot", 0, false, "https://api.telegram.org", 25, required));
    }
    @Test void acceptsEmojiLabelsAndNormalizesPhone() {
        var result = parser(true).parse(VALID);
        assertThat(result.firstName()).isEqualTo("Xojiakbar");
        assertThat(result.phone()).isEqualTo("+998901234567");
        assertThat(result.region()).isEqualTo("Jizzax sanoat zonasi");
    }
    @Test void acceptsRegionAndIncidentWithoutPersonalFieldsWhenContactIsOptional() {
        var result = parser(false).parse("📍 Hudud: Jizzax sanoat zonasi\n📝 Holat: Noqonuniy to'lov talab qilindi.");
        assertThat(result.region()).isEqualTo("Jizzax sanoat zonasi");
        assertThat(result.firstName()).isNull();
        assertThat(result.phone()).isNull();
    }
    @Test void acceptsUnlabelledMultilineReports() {
        String text = "тест\nтест\nтест";
        assertThat(parser(false).parse(text).incident()).isEqualTo(text);
    }
    @Test void allPersonalFieldsAreRequired() {
        for (String field : new String[]{"Ism: Xojiakbar\n", "Familiya: Andaqulov\n", "Yashash joyi: Jizzax shahri, Zargarlik MFY\n", "\nTelefon: +998 (90) 123-45-67"}) {
            assertThatThrownBy(() -> parser(true).parse(VALID.replace(field, ""))).isInstanceOf(IllegalArgumentException.class);
        }
    }
    @Test void supportsMultilineIncidentAndNineDigitPhone() {
        var result = parser(true).parse(VALID.replace("Vakil mendan", "Soat 10:30 edi.\nVakil mendan").replace("+998 (90) 123-45-67", "901234567"));
        assertThat(result.incident()).contains("10:30", "\nVakil");
        assertThat(result.phone()).isEqualTo("+998901234567");
    }
    @Test void rejectsDuplicateRequiredFields() {
        assertThatThrownBy(() -> parser(true).parse(VALID + "\nHudud: boshqa manzil")).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void rejectsUnfilledTemplateAndInvalidPhone() {
        assertThatThrownBy(() -> parser(true).parse(VALID.replace("Xojiakbar", "[ismingiz]"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> parser(true).parse(VALID.replace("+998 (90) 123-45-67", "123"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> parser(true).parse(VALID.replace("Jizzax sanoat zonasi", "(sanoat zonasi nomi yoki manzil)"))).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void rejectsTooLongIncident() {
        assertThatThrownBy(() -> parser(true).parse(VALID.replace("Vakil mendan noqonuniy to'lov talab qildi.", "x".repeat(2501))))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
