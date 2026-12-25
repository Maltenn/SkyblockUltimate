package io.github.maltenn.skyblockultimate.api.setting;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SettingTest {
    @Test void valuesOutsideTheLimitsAreRefused() {
        var whole = Setting.wholeNumber("test.whole", 5, 1, 10);
        assertTrue(whole.validate(1L).isPresent() && whole.validate(10L).isPresent());
        assertTrue(whole.validate(0L).isEmpty() && whole.validate(11L).isEmpty());
        var number = Setting.number("test.number", 0.5, 0, 1);
        assertTrue(number.validate(1.0).isPresent());
        for (double bad : new double[]{Double.NaN, Double.POSITIVE_INFINITY, -0.1, 1.1}) assertTrue(number.validate(bad).isEmpty(), "" + bad);
        var choice = Setting.choice("test.choice", "a", "a", "b");
        assertTrue(choice.validate("b").isPresent());
        assertTrue(choice.validate("B").isEmpty(), "a choice of an older version");
    }

    @Test void aDefaultThatIsNotAllowedStopsTheBuildNotThePlayer() {
        assertThrows(IllegalArgumentException.class, () -> Setting.wholeNumber("test.a", 0, 1, 10));
        assertThrows(IllegalArgumentException.class, () -> Setting.number("test.a", Double.NaN, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> Setting.choice("test.a", "c", "a", "b"));
    }

    @Test void anotherPlaceChangesNothingElse() {
        var setting = Setting.wholeNumber("test.a", 5, 1, 10);
        assertEquals(Setting.Place.AUTO, setting.place());
        for (var moved : new Setting<?>[]{setting.main(), setting.more()}) {
            assertEquals(setting.id(), moved.id());
            assertEquals(setting.defaultValue(), moved.defaultValue());
            assertEquals(setting.min(), moved.min());
            assertEquals(setting.max(), moved.max());
        }
        assertEquals(Setting.Place.MAIN, setting.main().place());
        assertEquals(Setting.Place.MORE, setting.main().more().place());
    }
}
