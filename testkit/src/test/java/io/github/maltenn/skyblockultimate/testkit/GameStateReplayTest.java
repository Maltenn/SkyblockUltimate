package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.AreaChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Plays a whole session through the real wiring and checks the typed state and its events. */
class GameStateReplayTest {
    private static final Id TEST = Id.of("test");

    private final ReplayHarness harness = new ReplayHarness();
    private final Values values = harness.kernel().services().get(Values.class);
    private final SkyblockState state = harness.kernel().services().get(SkyblockState.class);
    private final List<String> events = new ArrayList<>();

    GameStateReplayTest() {
        var bus = harness.kernel().events();
        bus.subscribe(TEST, ProfileChanged.class, EventPriority.NORMAL, e -> events.add("profile " + e.current()));
        bus.subscribe(TEST, AreaChanged.class, EventPriority.NORMAL, e -> events.add("area " + e.current()));
        bus.subscribe(TEST, TabWidgetChanged.class, EventPriority.NORMAL,
                e -> events.add("widget " + e.name() + (e.widget().isPresent() ? "" : " gone")));
        bus.subscribe(TEST, MenuChanged.class, EventPriority.NORMAL,
                e -> events.add("menu " + e.menu().map(m -> m.type() + "/" + m.items().size()).orElse("closed")));
        bus.subscribe(TEST, SidebarChanged.class, EventPriority.NORMAL, e -> events.add("sidebar"));
    }

    @Test
    void limboIsPresentOnlyForThatLocation() {
        var limbo = new Facts.Location("LiMbO", null, null, null, null);
        harness.accept(new Facts.HypixelHello("PRODUCTION")).accept(limbo);
        assertEquals(Optional.of(true), values.get(SkyblockValues.LIMBO));
        harness.accept(new Facts.Location("lobby1", null, null, null, null));
        assertTrue(values.get(SkyblockValues.LIMBO).isEmpty());
        harness.accept(limbo).accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        assertTrue(values.get(SkyblockValues.LIMBO).isEmpty());
        harness.accept(limbo).accept(new Facts.Connection(false));
        assertTrue(values.get(SkyblockValues.LIMBO).isEmpty());
    }

    private void playUntil(Recording recording, long lastTick) {
        harness.play(new Recording(recording.facts().stream().filter(f -> f.tick() <= lastTick).toList()));
    }

    @Test
    void aWholeSessionBecomesTypedStateAndEvents() {
        Recording recording = Recording.resource("/recordings/skyblock-session.jsonl");

        playUntil(recording, 46);
        assertEquals(Optional.of("Banana"), values.get(SkyblockValues.PROFILE));
        assertEquals(Optional.of("691d6a3b-23ea-4541-80b5-771facc73b16"), values.get(SkyblockValues.PROFILE_ID));
        assertEquals(Optional.of(1000L), values.get(SkyblockValues.PURSE));
        assertEquals(Optional.of("Village"), values.get(SkyblockValues.AREA));
        assertEquals(Optional.of("m12A"), values.get(SkyblockValues.SERVER));
        assertEquals(Optional.of(new SkyblockDate(SkyblockDate.Season.LATE_WINTER, 14)), values.get(SkyblockValues.DATE));
        assertEquals(Optional.of("Hub"), values.get(SkyblockValues.TAB_AREA));
        assertEquals(Optional.of(302L), values.get(SkyblockValues.SKYBLOCK_LEVEL));
        assertEquals(Optional.of(11L), values.get(SkyblockValues.FAIRY_SOULS));
        assertEquals("55.3", state.tabList().widget("Skills").orElseThrow().headerValue());
        assertEquals(List.of("[302] PlayerOne", "[150] PlayerTwo"), state.tabList().players());

        playUntil(new Recording(recording.facts().stream().filter(f -> f.tick() > 46 && f.tick() <= 81).toList()), 81);
        Menu menu = state.menu().orElseThrow();
        assertEquals("bazaar_category", menu.type());
        assertEquals(Optional.of("Farming"), menu.titleDetail());
        assertEquals(Optional.of("5"), menu.item(11).orElseThrow().loreValue("Products"));
        assertEquals(Optional.of("bazaar_category"), values.get(SkyblockValues.MENU));

        harness.play(new Recording(recording.facts().stream().filter(f -> f.tick() > 81).toList()));
        assertTrue(state.menu().isEmpty());
        assertEquals(java.util.Set.of(SkyblockValues.ALPHA.id(), SkyblockValues.ENVIRONMENT.id(), SkyblockValues.LOBBY.id()), values.published(), "only the network values stay in the lobby");
        assertTrue(state.sidebar().lines().isEmpty());

        assertEquals(List.of(
                "profile Banana",
                "area Village", "sidebar",
                "widget Area", "widget Server", "widget Gems", "widget Fairy Souls", "widget Profile", "widget Skills",
                "area Bazaar Alley", "sidebar",
                "menu bazaar_category/0", "menu bazaar_category/1", "menu closed",
                "widget Skills",
                "area The Garden", "sidebar"), events);
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
        assertTrue(harness.session().unparsed().entries().isEmpty(), harness.session().unparsed().entries().toString());
    }

    @Test
    void aRemoteOverrideFixesAReaderWithoutARelease() {
        // Hypixel renamed the line: the fix ships with an example of the new wording.
        harness.session().setPatternOverrides(Map.of(Id.of("sidebar.purse"), new PatternOverride(
                "(?:Purse|Piggy|Wallet): (?<coins>[\\d,]+)(?:\\.\\d+)?(?: \\(\\+[\\d,.]+\\))?",
                List.of("Wallet: 1,000"))), key -> false);
        Recording recording = Recording.resource("/recordings/skyblock-session.jsonl");
        List<TimedFact> facts = new ArrayList<>(recording.facts().stream().filter(f -> f.tick() <= 46).toList());
        facts.add(io.github.maltenn.skyblockultimate.domain.fact.FactCodec.decode(
                "{\"tick\":50,\"type\":\"scoreboard\",\"fact\":{\"title\":{\"plain\":\"SKYBLOCK\",\"formatted\":\"\"},"
                        + "\"lines\":[{\"plain\":\"Wallet: 77\",\"formatted\":\"\"}]}}"));
        harness.play(new Recording(facts));
        assertEquals(Optional.of(77L), values.get(SkyblockValues.PURSE));
    }

    @Test
    void theRecordingCoversItsPatterns() {
        PatternCoverage coverage = PatternCoverage.of(harness.session().patterns(),
                List.of(Recording.resource("/recordings/skyblock-session.jsonl")));
        assertTrue(coverage.hits(Id.of("sidebar.purse")) > 0);
        assertTrue(coverage.hits(Id.of("tab.skyblock_level")) > 0);
        assertTrue(coverage.hits(Id.of("menu.bazaar_category")) > 0);
        assertTrue(coverage.hits(Id.of("chat.profile.joined")) > 0);
    }
}
