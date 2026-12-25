package io.github.maltenn.skyblockultimate.core.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.WithoutMouse;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.Modifiers;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.ColorField;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Settings that need another one, and color settings, on the settings screen. */
class SettingNeedsTest {
    private static final Setting<Boolean> ALERT = Setting.toggle("a.one.alert", true);
    private static final Setting<Boolean> SOUND = Setting.toggle("a.one.sound", false).onlyIf(ALERT);
    private static final Setting<Long> VOLUME = Setting.wholeNumber("a.one.volume", 50, 0, 100).onlyIf(SOUND);
    private static final Setting<String> STYLE = Setting.choice("a.one.style", "off", "off", "bar", "text");
    private static final Setting<Long> WIDTH = Setting.wholeNumber("a.one.width", 5, 0, 9).onlyIf(STYLE, "bar");
    private static final Setting<Long> SIZE = Setting.wholeNumber("a.one.size", 5, 0, 9).onlyIfNot(STYLE, "off");
    private static final Setting<String> COLOR = Setting.color("a.three.color", "80112233");
    private static final Setting<Long> FAR = Setting.wholeNumber("a.two.far", 5, 0, 9).onlyIf(ALERT);

    private SettingsStore store;
    private SettingsCatalog catalog;
    private final AnimationClock clock = new AnimationClock();

    private static FeatureDescriptor feature(String id, Setting<?>... settings) {
        return new FeatureDescriptor(Id.of(id), Scope.always(), RulesRating.SAFE, true, () -> ctx -> { },
                () -> List.of(settings));
    }

    private static SettingsCatalog catalog(FeatureDescriptor... features) {
        return new SettingsCatalog(List.of(new ModuleDescriptor(Id.of("a"), Set.of(), List.of(features))),
                (key, fallback) -> key.equals("setting.a.one.sound") ? "Play a sound" : fallback);
    }

    @BeforeEach
    void setUp() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        store = new SettingsStore(thread);
        catalog = catalog(feature("a.one", ALERT, SOUND, VOLUME, STYLE, WIDTH, SIZE), feature("a.two", FAR),
                feature("a.three", COLOR));
        clock.setReducedMotion(true);
    }

    private Optional<String> why(Setting<?> setting) {
        return new SettingNeeds(catalog).why(catalog.row(setting.id()).orElseThrow(), store);
    }

    @Test
    void saysWhatIsMissingFirst() {
        assertEquals(Optional.of("Needs Play a sound"), why(VOLUME));
        store.set(ALERT, false);
        assertEquals(Optional.of("Needs Alert"), why(VOLUME));
        store.set(ALERT, true);
        store.set(SOUND, true);
        assertEquals(Optional.empty(), why(VOLUME));
        assertEquals(Optional.empty(), why(STYLE));
    }

    @Test
    void saysWhichChoice() {
        assertEquals(Optional.of("Needs Style: Bar"), why(WIDTH));
        assertEquals(Optional.of("Needs Style other than Off"), why(SIZE));
        store.set(STYLE, "text");
        assertTrue(why(WIDTH).isPresent());
        assertEquals(Optional.empty(), why(SIZE));
    }

    @Test
    void anotherFeatureIsNamed() {
        assertEquals(Optional.empty(), why(FAR));
        store.set(ALERT, false);
        assertEquals(Optional.of("Needs One, Alert"), why(FAR));
        store.set(Setting.toggle("a.one.enabled", true), false);
        assertEquals(Optional.of("Needs One"), why(FAR));
    }

    @Test
    void findsUnknownSettingsImpossibleValuesAndCircles() {
        assertEquals(List.of(), new SettingNeeds(catalog).problems());
        var wrong = new SettingNeeds(catalog(feature("a.x", Setting.toggle("a.x.lost", true).onlyIf("a.x.nowhere"),
                Setting.toggle("a.x.first", true).onlyIf("a.x.second"), Setting.toggle("a.x.second", true).onlyIf("a.x.first"),
                Setting.toggle("a.x.self", true).onlyIf("a.x.self"), Setting.toggle("a.x.after", true).onlyIf("a.x.first"),
                Setting.choice("a.x.pick", "one", "one", "two"), Setting.toggle("a.x.no", true).onlyIf("a.x.pick", "three"),
                Setting.toggle("a.x.on", true).onlyIf("a.x.pick"))));
        assertEquals(List.of("a.x.lost needs a.x.nowhere, which is not on the settings screen",
                "a.x.first needs itself in the end", "a.x.second needs itself in the end", "a.x.self needs itself in the end",
                "a.x.no needs a.x.pick to be [three], which it never is", "a.x.on needs a.x.pick to be on, which it never is"),
                wrong.problems());
    }

    private UiRoot open(SettingsPage page) {
        UiRoot root = new UiRoot(page.root(), new UiContext(new FixedWidthMeasurer(5, 9), Themes.MODERN, clock,
                new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 640, 360));
        root.render(new RecordingPainter());
        return root;
    }

    private static Component control(UiRoot root, String label, Role role) {
        root.render(new RecordingPainter());
        return root.focusOrder().stream().filter(c -> c.label().equals(label) && c.role() == role).findFirst().orElseThrow();
    }

    private static void press(UiRoot root, Key key) {
        root.key(new KeyEvent(key, Modifiers.NONE));
        root.render(new RecordingPainter());
    }

    private static void type(UiRoot root, String text) {
        root.key(new KeyEvent(Key.A, Modifiers.CTRL));
        text.codePoints().forEach(root::typed);
        root.render(new RecordingPainter());
    }

    private static String drawn(UiRoot root) {
        RecordingPainter painter = new RecordingPainter();
        root.render(painter);
        return String.join("\n", painter.calls);
    }

    @Test
    void theRowSaysItGrowsAndStillWorks() {
        SettingsPage page = new SettingsPage(catalog, store, () -> { }, "a.one");
        UiRoot root = open(page);
        Component volume = control(root, "Volume", Role.SLIDER);
        assertTrue(drawn(root).contains("Needs Play a sound"));
        root.focus(volume);
        assertEquals("Needs Play a sound", page.focusedLine(), "the narrator says it too");
        float tall = volume.parent().bounds().height();
        press(root, Key.RIGHT);
        assertEquals(51L, store.get(VOLUME), "it can be set before the sound is on");

        root.focus(control(root, "Play a sound", Role.TOGGLE));
        press(root, Key.SPACE);
        assertTrue(store.get(SOUND));
        assertFalse(drawn(root).contains("Needs Play a sound"));
        assertTrue(control(root, "Volume", Role.SLIDER).parent().bounds().height() < tall);
        WithoutMouse.check(root);
    }

    @Test
    void theRowGrowsSmoothly() {
        clock.setReducedMotion(false);
        SettingsPage page = new SettingsPage(catalog, store, () -> { }, "a.one");
        UiRoot root = open(page);
        root.focus(control(root, "Alert", Role.TOGGLE));
        press(root, Key.SPACE);
        assertTrue(page.animating());
        for (int i = 1; i < 100; i++) {
            clock.advanceTo(i * 20_000_000L);
            root.render(new RecordingPainter());
        }
        assertFalse(page.animating());
        assertTrue(drawn(root).contains("Needs Alert"));
    }

    @Test
    void aColorIsPickedWithTheKeyboard() {
        SettingsPage page = new SettingsPage(catalog, store, () -> { }, "a.three");
        UiRoot root = open(page);
        Component swatch = control(root, "Color, pick", Role.BUTTON);
        root.focus(swatch);
        assertEquals("80112233", swatch.valueText());
        press(root, Key.ENTER);
        assertEquals("Red", root.focused().valueText());
        press(root, Key.DOWN);
        assertEquals("Yellow", root.focused().valueText());
        press(root, Key.RIGHT);
        press(root, Key.ENTER);
        assertEquals("8055FF55", store.get(COLOR), "as see-through as the usual color");
        assertEquals(swatch, root.focused());
        assertEquals("Green", swatch.valueText());
        assertEquals("8055FF55, Green", control(root, "Color", Role.TEXT_FIELD).valueText());
        page.undo();
        assertEquals("80112233", store.get(COLOR));
        press(root, Key.ENTER);
        press(root, Key.ESCAPE);
        assertEquals(null, root.popup());
        WithoutMouse.check(root);
    }

    @Test
    void aColorIsPickedWithTheMouse() {
        SettingsPage page = new SettingsPage(catalog, store, () -> { }, "a.three");
        UiRoot root = open(page);
        Rect at = control(root, "Color, pick", Role.BUTTON).bounds();
        root.pointerDown(new PointerEvent(at.centerX(), at.centerY(), PointerEvent.LEFT, 0));
        root.pointerUp(new PointerEvent(at.centerX(), at.centerY(), PointerEvent.LEFT, 0));
        assertTrue(drawn(root).contains("Dark green"), "names, not only colors");
        Rect menu = root.popup().bounds();
        root.pointerDown(new PointerEvent(menu.right() - 6, menu.bottom() - 6, PointerEvent.LEFT, 0));
        assertEquals("80AAAAAA", store.get(COLOR));
        assertEquals(null, root.popup());
    }

    @Test
    void aTypedNameIsStoredAsItsCode() {
        SettingsPage page = new SettingsPage(catalog, store, () -> { }, "a.three");
        UiRoot root = open(page);
        var field = control(root, "Color", Role.TEXT_FIELD);
        root.focus(field);
        type(root, "light blue");
        assertEquals("807DCFFF", store.get(COLOR));
        type(root, "#123456");
        assertEquals("123456", store.get(COLOR));

        type(root, "bluish");
        assertEquals("123456", store.get(COLOR), "the last color stays");
        assertTrue(drawn(root).contains("No such color. Try red or FF5555"));
        assertEquals("No such color. Try red or FF5555", page.focusedLine());
        assertFalse(((ColorField) field.parent()).fits());
        root.focus(null);
        assertEquals("123456", field.valueText());
        assertFalse(drawn(root).contains("No such color"));
    }

    @Test
    void aSolidColorShowsSixDigits() {
        List<String> changes = new ArrayList<>();
        ColorField color = new ColorField("Color", "FF123456", "FFFF5555", changes::add);
        assertEquals("123456", color.field().state().text());
        UiRoot root = new UiRoot(color, new UiContext(new FixedWidthMeasurer(5, 9), Themes.MODERN, clock,
                new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 640, 360));
        root.render(new RecordingPainter());
        root.focus(color.field());
        type(root, "abcdef");
        assertEquals("FFabcdef", changes.getLast(), "stored with its FF");
        type(root, "80abcdef");
        assertEquals("80abcdef", color.value());
        root.focus(null);
        assertEquals("80abcdef", color.field().state().text(), "a see-through one shows all of it");
    }

    @Test
    void aSavedColorStillLoads() {
        store.loadJson("{\"_version\":1,\"a.three.color\":\"FF0000FF\"}");
        assertEquals("FF0000FF", store.get(COLOR));
    }
}
