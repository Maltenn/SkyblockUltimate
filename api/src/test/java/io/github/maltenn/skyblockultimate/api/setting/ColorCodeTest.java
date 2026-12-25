package io.github.maltenn.skyblockultimate.api.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class ColorCodeTest {
    @Test
    void codesWithAndWithoutOpacity() {
        assertEquals(OptionalInt.of(0xFFFF5555), ColorCode.parse("FFFF5555"));
        assertEquals(OptionalInt.of(0xFF123ABC), ColorCode.parse(" #123abc "));
        assertEquals(OptionalInt.of(0x00123456), ColorCode.parse("00123456"));
        assertEquals(OptionalInt.of(0x50123456), ColorCode.parse("123456", 0x50));
        assertEquals(OptionalInt.of(0x80123456), ColorCode.parse("#80123456", 0x50));
    }

    @Test
    void names() {
        for (String red : List.of("red", "Red", " RED ")) {
            assertEquals(OptionalInt.of(0xFFFF5555), ColorCode.parse(red));
        }
        for (String blue : List.of("light blue", "Light Blue", "lightblue", "light_blue")) {
            assertEquals(OptionalInt.of(0xFF7DCFFF), ColorCode.parse(blue));
        }
        assertEquals(ColorCode.parse("gray"), ColorCode.parse("grey"));
        assertEquals(OptionalInt.of(0x60FF5555), ColorCode.parse("red", 0x60));
        ColorCode.offered().forEach(c -> assertEquals(Optional.of(c.name()),
                ColorCode.nameOf(ColorCode.parse(c.name()).orElseThrow())));
        assertEquals(Optional.empty(), ColorCode.nameOf(0xFF123456));
    }

    @Test
    void whatIsNoColor() {
        for (String text : List.of("", " ", "#", "FF555", "FF55555", "FF5555555", "GG5555", "+F5555", "-1234567", "#red", "reddish")) {
            assertTrue(ColorCode.parse(text).isEmpty(), text);
        }
    }

    @Test
    void aSettingKeepsItsDefaultForWhatIsNoColor() {
        Setting<String> mark = Setting.color("a.b.color", "80112233");
        assertEquals(0x80112233, ColorCode.of("oops", mark));
        assertEquals(0x80112233, ColorCode.of("", mark));
        assertEquals(0xFF445566, ColorCode.of("445566", mark));
        assertEquals(0x50445566, ColorCode.of("445566", mark, 0x50));
        assertEquals(Setting.Kind.COLOR, mark.kind());
        assertEquals(String.class, mark.valueType());
        assertThrows(IllegalArgumentException.class, () -> Setting.color("a.b.color", "oops"));
        assertEquals("", Setting.color("a.b.color", "").defaultValue());
    }

    @Test
    void aPickedColorIsAsSeeThroughAsTheDefault() {
        assertEquals("80FF5555", ColorCode.code(0xFF5555, "80112233"));
        assertEquals("FFFF5555", ColorCode.code(0xFFFF5555, "#FF112233"));
        assertEquals("FF5555", ColorCode.code(0xFF5555, "112233"));
        assertEquals("FF5555", ColorCode.code(0xFF5555, ""));
    }

    @Test
    void needsStayWithTheSetting() {
        Setting<Boolean> sound = Setting.toggle("a.b.sound", false);
        Setting<String> style = Setting.choice("a.b.style", "off", "off", "bar", "text");
        Setting<Long> volume = Setting.wholeNumber("a.b.volume", 50, 0, 100).onlyIf(sound).onlyIfNot(style, "off").more();
        assertEquals(List.of(new Setting.Need(sound.id(), List.of()), new Setting.Need(style.id(), List.of("bar", "text"))),
                volume.needs());
        assertEquals(Setting.Place.MORE, volume.place());
        assertEquals(50L, volume.defaultValue());
        assertTrue(sound.needs().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> volume.onlyIf(style, "bars"));
        assertThrows(IllegalArgumentException.class, () -> volume.onlyIfNot(style, "none"));
        assertFalse(volume.onlyIf("a.b.later").needs().isEmpty());
    }
}
