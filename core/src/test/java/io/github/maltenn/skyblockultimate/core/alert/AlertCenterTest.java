package io.github.maltenn.skyblockultimate.core.alert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.TickScheduler;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AlertCenterTest {
    private final ClientThread thread = new ClientThread();
    private final TickScheduler scheduler = new TickScheduler(thread, (owner, during, error) -> {
        throw new AssertionError(error);
    });
    private final ValueRegistry values = new ValueRegistry(thread);
    private final AlertCenter alerts;

    AlertCenterTest() {
        thread.bindToCurrentThread();
        alerts = new AlertCenter(thread, values, scheduler.scopedTo(Id.of("test")));
    }

    private void advance(int ticks) {
        for (int i = 0; i < ticks; i++) scheduler.tick();
    }

    @Test
    void lineRefreshesReplacesAndClamps() {
        alerts.line("a", 1);
        advance(15);
        alerts.line("a", 1);
        advance(5);
        assertEquals(2L, values.get(AlertCenter.COUNT).orElseThrow());
        advance(15);
        assertEquals(Optional.empty(), values.get(AlertCenter.LINE));
        alerts.line("b".repeat(130), -1);
        advance(9);
        assertEquals(Optional.of("b".repeat(120)), values.get(AlertCenter.LINE));
        advance(1);
        assertEquals(Optional.empty(), values.get(AlertCenter.COUNT));
        alerts.line("a", 2);
        alerts.line("b", 60);
        advance(599);
        assertEquals(1L, values.get(AlertCenter.COUNT).orElseThrow());
        advance(1);
        assertEquals(0, scheduler.pending());
    }

    @Test
    void whatShowsIsReadOutLoudOnce() {
        List<String> said = new ArrayList<>();
        alerts.setOutput(new ClientOutput() {
            @Override public void chat(String text) {}
            @Override public void sound(Alerts.Sound sound) {}
            @Override public void say(String text) { said.add(text); }
        });
        alerts.title("Boss in 3", 1);
        alerts.title("Boss in 2", 1);
        alerts.notice("minecraft:chest", "Inventory full", 3);
        alerts.line("Inventory full", 3);
        alerts.toast("Forge", "Drill done", 3);
        alerts.chat("the game reads chat itself");
        alerts.sound(Alerts.Sound.PING);
        assertEquals(List.of("Boss in 3", "Inventory full", "Forge: Drill done"), said);
    }

    @Test
    void theLogKnowsWhichFeatureSpoke() {
        var pests = alerts.forFeature(Id.of("garden.pests"));
        pests.title("Pest!", 2);
        pests.sound(Alerts.Sound.PING);
        alerts.chat("from the mod");
        var log = alerts.log().since(0);
        assertEquals(List.of("chat", "sound", "banner"), log.stream().map(AlertLog.Entry::kind).toList());
        assertEquals(List.of("", "garden.pests", "garden.pests"), log.stream().map(AlertLog.Entry::feature).toList());
        assertEquals("Pest!", log.getLast().text());
    }

    @Test
    void aFeaturesNoticeIsACardAndNotTheBanner() {
        alerts.forFeature(Id.of("everyday.full_inventory")).notice("minecraft:chest", "Inventory full", 3);
        assertEquals("Inventory full", values.get(AlertCenter.SLOTS.getFirst()).orElseThrow().title());
        assertEquals(Optional.empty(), values.get(AlertCenter.TITLE));
    }

    @Test
    void aFeaturesAlertsPassEveryKindOn() {
        Class<?> view = alerts.forFeature(Id.of("test")).getClass();
        for (var method : Alerts.class.getMethods()) {
            try {
                view.getDeclaredMethod(method.getName(), method.getParameterTypes());
            } catch (NoSuchMethodException e) {
                throw new AssertionError("a feature's alerts fall back to the default for " + method, e);
            }
        }
    }

    @Test
    void widgetsPreviewAndShareOneTimer() {
        List<HudWidget> widgets = new ArrayList<>();
        var handle = alerts.register(widget -> {
            widgets.add(widget);
            return () -> widgets.remove(widget);
        });
        assertEquals(3, widgets.size());
        for (var widget : widgets) {
            assertEquals(Element.EMPTY, widget.content().apply(values));
            assertNotEquals(Element.EMPTY, widget.content().apply(widget.previewReader()));
        }
        alerts.line("a", 1);
        alerts.toast("Rule", "first", 2);
        alerts.toast("Rule", "second", 1);
        assertEquals(1, scheduler.pending());
        assertEquals("second", values.get(AlertCenter.SLOTS.getFirst()).orElseThrow().text());
        advance(20);
        assertEquals("first", values.get(AlertCenter.SLOTS.getFirst()).orElseThrow().text());
        assertEquals(Optional.empty(), values.get(AlertCenter.SLOTS.get(1)));
        advance(20);
        assertEquals(Optional.empty(), values.get(AlertCenter.SLOTS.getFirst()));
        assertEquals(0, scheduler.pending());
        handle.close();
        assertEquals(List.of(), widgets);
    }

    @Test
    void aNoticeSplitsItsDetailAndStaysThreeSeconds() {
        alerts.notice("minecraft:gold_ingot", "Sold Hyperion · 912M", 1);
        var card = values.get(AlertCenter.SLOTS.getFirst()).orElseThrow();
        assertEquals("Sold Hyperion", card.title());
        assertEquals("912M", card.text());
        advance(55);
        assertNotEquals(Optional.empty(), values.get(AlertCenter.SLOTS.getFirst()));
        assertEquals(Optional.empty(), values.get(AlertCenter.TITLE));
        advance(10);
        assertEquals(Optional.empty(), values.get(AlertCenter.SLOTS.getFirst()));
    }

    @Test
    void newsWithoutAPictureOfItsOwnStillHasOne() {
        alerts.toast("Rule", "first", 2);
        assertEquals("minecraft:bell", values.get(AlertCenter.SLOTS.getFirst()).orElseThrow().item());
        alerts.forFeature(io.github.maltenn.skyblockultimate.api.Id.of("everyday.pet")).toast("Pet", "maxed", 2);
        assertEquals(io.github.maltenn.skyblockultimate.core.hud.CardIcons.of(
                io.github.maltenn.skyblockultimate.api.Id.of("everyday.pet")).item(),
                values.get(AlertCenter.SLOTS.getFirst()).orElseThrow().item());
    }

    @Test
    void chatFallbacks() {
        List<String> log = new ArrayList<>();
        Alerts bare = new Alerts() {
            public void title(String text, double seconds) {}
            public void chat(String text) { log.add(text); }
            public void sound(Sound sound) {}
        };
        bare.line("a", 1);
        bare.toast("", "b", 1);
        bare.toast("Rule", "c", 1);
        assertEquals(List.of("a", "b", "Rule: c"), log);
    }

    @Test
    void aNewBannerIsNotClearedByTheTimerOfTheOneBefore() {
        alerts.title("first", 1);
        advance(15);
        alerts.title("c".repeat(130), 2);
        advance(10);
        assertEquals(Optional.of("c".repeat(120)), values.get(AlertCenter.TITLE));
        advance(29);
        assertEquals(true, values.get(AlertCenter.TITLE).isPresent());
        advance(1);
        assertEquals(Optional.empty(), values.get(AlertCenter.TITLE));
        assertEquals(0, scheduler.pending());
    }
}
