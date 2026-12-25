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
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** The Tour button on the Appearance area (the first-launch tour, issue #191). */
class SettingsPageTourTest {
    private static FeatureDescriptor feature(String id, Setting<?>... settings) {
        return new FeatureDescriptor(Id.of(id), Scope.always(), RulesRating.SAFE, true, () -> ctx -> { },
                () -> List.of(settings));
    }

    @Test
    void theBarOffersTheTourAndAClickOpensIt() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        SettingsStore store = new SettingsStore(thread);
        SettingsCatalog catalog = new SettingsCatalog(List.of(
                new ModuleDescriptor(Id.of("appearance"), Set.of(), List.of(feature("appearance.style",
                        Setting.choice("appearance.look", "overhaul", "overhaul", "lite", "classic")))),
                new ModuleDescriptor(Id.of("garden"), Set.of(), List.of(feature("garden.pests",
                        Setting.toggle("garden.pests.alert", true))))), (key, fallback) -> fallback);
        SettingsPage page = new SettingsPage(catalog, store, () -> { }, "");
        AtomicInteger opened = new AtomicInteger();
        UiRoot root = new UiRoot(page.root(), new UiContext(new FixedWidthMeasurer(5, 9), Themes.MODERN,
                new AnimationClock(), new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 640, 360));
        root.render(new RecordingPainter());
        assertFalse(page.root().children().contains(page.tourButton()), "no tour without an action");

        page.setTour(opened::incrementAndGet);
        page.selectArea("appearance");
        root.layout();
        root.render(new RecordingPainter());
        assertTrue(page.root().children().contains(page.tourButton()));
        Rect b = page.tourButton().bounds();
        assertTrue(b.width() > 0 && b.right() <= page.closeButton().bounds().x(), "left of the close button: " + b);
        float x = b.centerX();
        float y = b.centerY();
        root.pointerMove(new PointerEvent(x, y, -1, 0));
        root.pointerDown(new PointerEvent(x, y, PointerEvent.LEFT, 0));
        root.pointerUp(new PointerEvent(x, y, PointerEvent.LEFT, 0));
        assertEquals(1, opened.get());

        page.selectArea("garden");
        root.layout();
        assertTrue(page.root().children().contains(page.tourButton()), "the bar stays the same in every area");
        assertEquals(b, page.tourButton().bounds());

        root.resize(new Rect(0, 0, 250, 240));
        root.layout();
        assertFalse(page.root().children().contains(page.tourButton()), "a small window shows it with Appearance only");
        page.selectArea("appearance");
        root.layout();
        assertTrue(page.root().children().contains(page.tourButton()));
    }
}
