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
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.Modifiers;
import io.github.maltenn.skyblockultimate.core.ui.widget.Choice;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class SettingsPageTest {
    private static final Setting<String> PRESET = Setting.choice("performance.preset", "off", "off", "light", "strong");

    @Test
    void togglesAFeatureAndCyclesAChoiceFromTheKeyboard() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        SettingsStore store = new SettingsStore(thread);
        FeatureDescriptor limits = new FeatureDescriptor(Id.of("performance.limits"), Scope.always(), RulesRating.SAFE,
                true, () -> ctx -> { }, () -> List.of(PRESET));
        SettingsCatalog catalog = new SettingsCatalog(
                List.of(new ModuleDescriptor(Id.of("performance"), Set.of(), List.of(limits))), (k, f) -> f);
        AtomicInteger refreshed = new AtomicInteger();
        SettingsPage page = new SettingsPage(catalog, store, refreshed::incrementAndGet, "");
        UiRoot root = new UiRoot(page.root(), new UiContext(new FixedWidthMeasurer(), Themes.MODERN,
                new AnimationClock(), new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 400, 240));
        root.render(new RecordingPainter());

        // Focus order: search field, the feature switch, the preset choice.
        List<?> order = root.focusOrder();
        assertEquals(3, order.size());
        assertTrue(order.get(1) instanceof Toggle);
        assertTrue(order.get(2) instanceof Choice);
        root.key(new KeyEvent(Key.TAB, Modifiers.NONE));
        root.key(new KeyEvent(Key.TAB, Modifiers.NONE));
        root.key(new KeyEvent(Key.SPACE, Modifiers.NONE));
        assertFalse(store.get(Setting.toggle("performance.limits.enabled", true)));
        assertEquals(1, refreshed.get());
        root.key(new KeyEvent(Key.TAB, Modifiers.NONE));
        root.key(new KeyEvent(Key.ENTER, Modifiers.NONE));
        assertEquals("light", store.get(PRESET));

        page.search("nothing like this");
        assertEquals(0, page.rows().size());
        page.search("preset");
        assertEquals(3, page.rows().size());
    }
}
