package io.github.maltenn.skyblockultimate.core.alert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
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
        alerts.urgent("b", 60);
        advance(599);
        assertEquals(1L, values.get(AlertCenter.COUNT).orElseThrow());
        advance(1);
        // The line that was cut off is too old to come back.
        assertEquals(0, scheduler.pending());
    }

    private String shown() {
        return values.get(AlertCenter.LINE).orElse("");
    }

    private List<String> listen() {
        List<String> said = new ArrayList<>();
        alerts.setOutput(new ClientOutput() {
            @Override public void chat(String text) {}
            @Override public void sound(Alerts.Sound sound) { said.add("sound " + sound); }
            @Override public void say(String text) { said.add(text); }
        });
        return said;
    }

    @Test
    void linesOfOneSecondAreAllReadable() {
        var said = listen();
        alerts.line("Fight 0:42", 3);
        alerts.line("Drop 1M", 3);
        alerts.line("Meter 90%", 3);
        assertEquals("Fight 0:42", shown());
        advance(25);
        assertEquals("Fight 0:42", shown());
        assertEquals(List.of("Fight 0:42"), said);
        advance(5);
        assertEquals("Drop 1M", shown());
        advance(30);
        assertEquals("Meter 90%", shown());
        assertEquals(List.of("Fight 0:42", "Drop 1M", "Meter 90%"), said);
        advance(60);
        assertEquals("", shown());
        assertEquals(0, scheduler.pending());
    }

    @Test
    void newsBehindALongUrgentLineStillComes() {
        alerts.line("Cut off", 3);
        alerts.urgent("Give the manager your ticket", 8);
        alerts.line("Sold Book", 3);
        advance(155);
        assertEquals("Give the manager your ticket", shown());
        advance(5);
        assertEquals("Cut off", shown());
        advance(30);
        assertEquals("Sold Book", shown());
        advance(60);
        assertEquals("", shown());
    }

    @Test
    void aLineThatWasReadMakesRoomAtOnce() {
        alerts.line("first", 5);
        advance(30);
        alerts.line("second", 3);
        assertEquals("second", shown());
    }

    @Test
    void urgentNeverWaitsAndTheLineItCutComesBack() {
        var said = listen();
        alerts.line("Drop 1M", 3);
        alerts.line("Meter 90%", 3);
        alerts.urgent("Laser soon", 2);
        assertEquals("Laser soon", shown());
        advance(35);
        assertEquals("Laser soon", shown(), "it keeps its two seconds");
        advance(5);
        assertEquals("Drop 1M", shown());
        advance(30);
        assertEquals("Meter 90%", shown());
        assertEquals(List.of("Drop 1M", "Laser soon", "Meter 90%"), said, "each is read once");
        alerts.urgent("Back off", 2);
        alerts.urgent("Shield", 2);
        assertEquals("Shield", shown());
    }

    @Test
    void aCountdownReplacesItselfAndIsNotCutByNews() {
        var clock = alerts.forFeature(Id.of("fishing.golden_fish"));
        clock.urgent("Leaves in 5s", 3);
        alerts.line("Sold", 3);
        for (int left = 4; left > 0; left--) {
            advance(20);
            clock.urgent("Leaves in " + left + "s", 3);
            assertEquals("Leaves in " + left + "s", shown());
        }
        var progress = alerts.forFeature(Id.of("mining.goal"));
        advance(200);
        progress.line("Goal 1/3", 3);
        progress.line("Goal 2/3", 3);
        assertEquals("Goal 2/3", shown(), "a newer number needs no wait");
        alerts.line("Goal 7/9", 3);
        assertEquals("Goal 2/3", shown(), "another feature's news is other news");
    }

    @Test
    void waitingNewsIsReplacedDroppedWhenStaleAndKeptInTheLog() {
        alerts.urgent("Phase 1", 1.5);
        alerts.line("a", 3);
        alerts.line("b 1", 3);
        alerts.line("b 2", 3);
        alerts.line("c", 3);
        alerts.line("d", 3);
        advance(30);
        assertEquals("b 2", shown(), "three wait: the oldest is gone, and b only once");
        advance(30);
        assertEquals("c", shown());
        for (int i = 0; i < 6; i++) {
            alerts.urgent("Phase " + (char) ('A' + i), 4);
            advance(20);
        }
        assertEquals("Phase F", shown());
        advance(200);
        assertEquals("", shown());
        assertEquals(0, scheduler.pending());
        assertEquals(12, alerts.log().since(0).size(), "also what was never shown");
    }

    @Test
    void newsOfAFightComesOnceAfterIt() {
        var what = values.publish(InFight.WHAT);
        var island = values.publish(SkyblockValues.ISLAND);
        var profile = values.publish(SkyblockValues.PROFILE_ID);
        profile.set("one");
        island.set("dungeon");
        var shop = alerts.forFeature(Id.of("everyday.auctions"));
        var prices = alerts.forFeature(Id.of("items.price_alerts"));
        assertFalse(shop.hold("sold/Book", "Sold Book", true), "no fight: the feature speaks itself");
        what.set(InFight.DUNGEON);
        var said = listen();
        assertTrue(shop.hold("outbid/Hyperion", "Outbid on Hyperion", true));
        assertTrue(shop.hold("sold/Book", "Sold Book for 1M", true));
        assertTrue(shop.hold("sold/Book", "Sold Book for 2M", true));
        assertTrue(shop.hold("sold/Bow", "Sold Bow", false));
        assertTrue(prices.hold("sold/Bow", "Cookie is 8.9M", false));
        shop.settled("sold/Bow");
        shop.settled("outbid");
        advance(400);
        assertEquals(List.of(), said);
        assertEquals(List.of(), alerts.log().since(0));
        // The warp out: nothing is known for a moment.
        what.clear();
        island.clear();
        advance(100);
        assertEquals(List.of(), said);
        island.set("hub");
        advance(60);
        assertEquals(List.of("While you fought: Sold Book for 2M · Cookie is 8.9M", "sound BELL"), said);
        assertEquals(List.of("items.price_alerts", "everyday.auctions"), alerts.log().since(0).stream()
                .filter(e -> e.kind().equals("notice")).map(AlertLog.Entry::feature).toList());
        advance(400);
        assertEquals(2, said.size());
        assertEquals(0, scheduler.pending());
    }

    @Test
    void newsWaitsWhileTheConnectionIsGoneAndALobbyMayTellIt() {
        var what = values.publish(InFight.WHAT);
        var island = values.publish(SkyblockValues.ISLAND);
        var lobby = values.publish(SkyblockValues.LOBBY);
        var said = listen();
        for (boolean back : new boolean[] {true, false}) {
            island.set("dungeon");
            what.set(InFight.DUNGEON);
            String news = back ? "Sold Book" : "Kat is done";
            alerts.hold("news", news, false);
            what.clear();
            island.clear();
            advance(6000);
            assertEquals(List.of(), said, "five minutes on the title screen");
            if (back) island.set("hub");
            else lobby.set("mainlobby");
            advance(220);
            assertEquals(List.of("While you fought: " + news), said);
            said.clear();
            lobby.clear();
            said.clear();
        }
    }

    @Test
    void aBlinkOfTheSidebarTellsNothingAndAnotherProfileDropsIt() {
        var what = values.publish(InFight.WHAT);
        var profile = values.publish(SkyblockValues.PROFILE_ID);
        values.publish(SkyblockValues.ISLAND).set("hub");
        profile.set("one");
        what.set(InFight.SLAYER);
        var said = listen();
        for (int i = 1; i <= 5; i++) alerts.hold("n/" + i, "News " + i, false);
        advance(20);
        what.clear();
        advance(40);
        what.set(InFight.SLAYER);
        advance(200);
        assertEquals(List.of(), said);
        what.clear();
        advance(80);
        assertEquals(List.of("While you fought: News 1 · News 2 · News 3 · +2 more"), said);
        said.clear();
        what.set(InFight.SLAYER);
        alerts.hold("a", "A", false);
        profile.set("two");
        what.clear();
        advance(300);
        assertEquals(List.of(), said);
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

    private List<String> quiet() {
        List<String> news = new ArrayList<>();
        alerts.setNotices(() -> false, () -> false);
        alerts.setOutput(new ClientOutput() {
            @Override public void chat(String text) {}
            @Override public void sound(Alerts.Sound sound) {}
            @Override public void news(ChatLine line) { news.add(line.feature() + ": " + line.text()); }
        });
        return news;
    }

    @Test
    void newsGoesToChatWhileSmallNoticesAreOff() {
        List<String> news = quiet();
        alerts.forFeature(Id.of("mining.forge")).notice("minecraft:furnace", "Forge ready · Titanium Plate", 5);
        assertEquals(Optional.empty(), values.get(AlertCenter.SLOTS.getFirst()));
        advance(1);
        assertEquals(List.of("mining.forge: Forge ready · Titanium Plate"), news);
        assertEquals(Optional.empty(), values.get(AlertCenter.SLOTS.getFirst()));
        assertEquals(0, scheduler.pending());
    }

    @Test
    void chatSaysItOnce() {
        List<String> news = quiet();
        var forge = alerts.forFeature(Id.of("mining.forge"));
        forge.notice("minecraft:furnace", "Forge ready · Titanium Plate", 5);
        forge.chat("The Forge is done with your Titanium Plate");
        advance(1);
        assertEquals(List.of(), news, "the feature wrote it itself");
        alerts.heard("[Auction] Someone bought Hyperion for 912,000,000 coins CLICK");
        alerts.forFeature(Id.of("everyday.auctions")).notice("HYPERION", "Hyperion bought · 912M", 5);
        advance(1);
        assertEquals(List.of(), news, "the server said it");
        alerts.forFeature(Id.of("everyday.auctions")).notice("minecraft:clock", "Dark Auction · in 2 minutes", 5);
        advance(1);
        assertEquals(1, news.size(), "that is other news");
    }

    @Test
    void linesOfNewsGoToChatWhileSmallNoticesAreOff() {
        List<String> news = quiet();
        var eggs = alerts.forFeature(Id.of("world.hoppity_eggs"));
        eggs.line("Supper egg respawns in 3m", 4);
        advance(1);
        assertEquals(Optional.empty(), values.get(AlertCenter.LINE));
        assertEquals(List.of("world.hoppity_eggs: Supper egg respawns in 3m"), news);
        eggs.asked("Tea timer done", 1);
        assertEquals(Optional.of("Tea timer done"), values.get(AlertCenter.LINE));
        eggs.urgent("Boss in ~5s", 1);
        assertEquals(Optional.of("Boss in ~5s"), values.get(AlertCenter.LINE));
        advance(1);
        assertEquals(1, news.size());
    }

    @Test
    void whatThePlayerAskedACardForStillShows() {
        List<String> news = quiet();
        alerts.toast("Guild", "+70 Event EXP", 2);
        alerts.asked("minecraft:chest", "My rule · Inventory full", 2);
        advance(1);
        assertEquals("My rule", values.get(AlertCenter.SLOTS.getFirst()).orElseThrow().title());
        assertEquals("Guild", values.get(AlertCenter.SLOTS.get(1)).orElseThrow().title());
        assertEquals(List.of(), news);
        assertEquals(false, AlertCenter.CARDS.defaultValue());
    }
}
