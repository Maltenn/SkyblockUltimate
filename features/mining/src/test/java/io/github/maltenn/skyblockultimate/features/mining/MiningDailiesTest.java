package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.MiningDailies.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MiningDailiesTest {
    private static final String MINES = "mining_3";
    private static final String FIRST = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String SECOND = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17";
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private static final Instant MEETING = SkyblockCalendar.startOfDay(200 * 31 + 6);
    @TempDir Path folder;
    private Instant now = MEETING.minusSeconds(1200);
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, (InstantSource) () -> now,
                new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                        m.features().stream().filter(f -> f.id().value().equals("mining.dailies")).toList()))
                        .toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.kernel().settings().set(SOUND, true);
        assertEquals(0L, game.kernel().settings().get(CULT_REMIND_SECONDS), "off until the player asks");
        assertEquals(0L, game.kernel().settings().get(CULT_HUD_MINUTES));
        game.kernel().settings().set(CULT_REMIND_SECONDS, 60L);
        game.kernel().settings().set(CULT_HUD_MINUTES, 10L);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
    }

    @AfterEach
    void check() {
        assertEquals(List.of(), game.errors());
    }

    private void island(String island) {
        game.accept(new Facts.Location("mini12B", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void sidebar(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(lines).map(GameText::of).toList()));
    }

    private void open(double offset) {
        var seen = new Facts.Entities("Me", KingRotation.KING_X + offset, 196.5, 194.1, List.of());
        game.accept(seen);
        // Entity facts feed the mob reader. The platform supplies feet separately.
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(seen.x(), seen.y(), seen.z())); }
        });
        game.accept(new Facts.MenuOpened(1, GameText.of("Commissions"), 54));
    }

    private static SkyblockItem item(String id, int count) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), count, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private List<Map<String, Object>> listen(String event) {
        List<Map<String, Object>> seen = new ArrayList<>();
        game.services().triggers().listen(Id.of("mining." + event), seen::add);
        return seen;
    }

    private <T> T get(ValueKey<T> key) {
        return values.get(key).orElseThrow();
    }

    @Test
    void palaceVisitsAndReset() {
        var met = listen("king_met");
        island("hub");
        open(3);
        island(MINES);
        sidebar("⏣ Royal Mines");
        open(3);
        sidebar("⏣ Royal Palace");
        open(30);
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(item("ROYAL_PIGEON", 1));
        open(3);
        assertEquals(0L, get(KINGS_MET));
        held.clear();
        open(3);
        open(3);
        assertEquals(List.of(Map.of("king", get(KING_TODAY), "met", 1L)), met);
        assertTrue(get(KING_MET_TODAY));
        assertEquals(1L, get(KINGS_MET));
        assertTrue(MiningTest.plain(MiningHud.content(values)).contains("Next Emmor"));
        game.services().triggers().fire(Id.of("mining.kings_reset"), Map.of());
        assertEquals(0L, get(KINGS_MET));
        assertEquals(0L, get(KING_NEXT_MISSING_SECONDS));
    }

    @Test
    void talismanAndProfileIsolation() {
        var awards = listen("king_talisman");
        island(MINES);
        chat(FIRST);
        open(3);
        chat(SECOND);
        String award = "You have received a King Talisman!";
        chat("Party > [MVP+] Someone: " + award);
        assertEquals(0L, get(KINGS_MET));
        chat(award);
        assertEquals(7L, get(KINGS_MET));
        assertTrue(get(KING_TALISMAN));
        assertFalse(get(KING_SHOW));
        assertTrue(values.get(KING_NEXT_MISSING).isEmpty());
        assertEquals(1, awards.size());
        chat(FIRST);
        assertEquals(1L, get(KINGS_MET));
        assertFalse(get(KING_TALISMAN));
    }

    @Test
    void remindersAcrossDaysAndRestart() {
        // A new miner hears nothing about Kings. Meeting the first one starts the collection.
        now = MEETING.minusSeconds(2400);
        island(MINES);
        chat(FIRST);
        game.ticks(40);
        assertEquals(List.of(), game.alerts());
        assertFalse(get(KING_SHOW));
        open(3);
        now = MEETING.minusSeconds(1200);
        game.ticks(40);
        var days = listen("king_new_day");
        assertEquals(1, game.alerts().size());
        assertTrue(game.alerts().getFirst().contains("Today's King: Thormyr"));
        assertTrue(days.isEmpty());
        island("hub");
        island(MINES);
        game.ticks(40);
        assertEquals(1, game.alerts().size());
        open(3);
        now = MEETING;
        game.ticks(20);
        assertEquals(2, game.alerts().size());
        assertEquals(List.of(Map.of("king", "Emmor", "met", false)), days);
        game.services().flush();
        check();
        start();
        island(MINES);
        chat(FIRST);
        game.ticks(40);
        assertEquals(2L, get(KINGS_MET));
        assertTrue(game.alerts().isEmpty());
        game.kernel().settings().set(KING_REMIND, false);
        now = now.plusSeconds(1200);
        game.ticks(20);
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void meetingAndAttendance() {
        island(MINES);
        assertFalse(get(CULT_SHOW));
        values.publish(SkyblockValues.ARMOR_HELMET).set(item("FALLEN_STAR_HAT", 1));
        assertTrue(get(CULT_SHOW));
        var soon = listen("cult_soon");
        var started = listen("cult_started");
        var attended = listen("cult_attended");
        now = MEETING.minusSeconds(60);
        game.ticks(40);
        assertEquals("Star Cult meeting in 1m", get(LINE));
        assertEquals(List.of("sound PING"), game.alerts());
        assertEquals(List.of(Map.of("seconds", 60L)), soon);
        now = MEETING;
        game.ticks(40);
        assertEquals(1, started.size());
        assertTrue(get(CULT_ACTIVE));
        assertEquals(300L, get(CULT_SECONDS));
        assertTrue(values.get(CULT_MEETINGS).isEmpty());
        chat("[NPC] Dalir: You’ve now attended 8 meetings of the Cult of the Fallen Star! As a reward, here's some Starfall!");
        assertEquals(8L, get(CULT_MEETINGS));
        assertEquals(List.of(Map.of("count", 8L)), attended);
    }

    private String cultRow() {
        return MiningTest.plain(MiningHud.content(values)).lines().filter(line -> line.startsWith("Star Cult "))
                .findFirst().orElse("");
    }

    private void at(Instant time) {
        now = time;
        game.ticks(20);
    }

    @Test
    void thePanelCountsDownToTheCultAndThroughIt() {
        island(MINES);
        at(MEETING.minusSeconds(601));
        assertEquals("", cultRow());
        at(MEETING.minusSeconds(600));
        assertEquals("Star Cult in 10m", cultRow());
        at(MEETING.minusSeconds(1));
        assertEquals("Star Cult in 1s", cultRow());
        at(MEETING);
        assertEquals("Star Cult now · 5m left", cultRow());
        at(MEETING.plusSeconds(299));
        assertEquals("Star Cult now · 1s left", cultRow());
        at(MEETING.plusSeconds(300));
        assertEquals("", cultRow());
    }

    @Test
    void theCultRowStaysThroughAWarpAndOnlyInTheMines() {
        String id = FIRST.substring("Profile ID: ".length());
        now = MEETING.plusSeconds(60);
        game.warp("mini1A", MINES, "Apple", id);
        assertEquals("Star Cult now · 4m left", cultRow());
        game.warp("mini2B", MINES, "Apple", id);
        assertEquals("Star Cult now · 4m left", cultRow());
        game.warp("mini3C", "hub", "Apple", id);
        assertEquals("", cultRow());
        game.warp("mini4D", MINES, "Apple", id);
        game.kernel().settings().set(HUD, false);
        assertEquals("", cultRow());
    }

    @Test
    void zeroMinutesShowsOnlyTheMeetingItself() {
        island(MINES);
        game.kernel().settings().set(CULT_HUD_MINUTES, 0L);
        at(MEETING.minusSeconds(1));
        assertEquals("", cultRow());
        at(MEETING);
        assertEquals("Star Cult now · 5m left", cultRow());
    }

    @Test
    void withoutTheReminderOnlyTheOwnRulesHearOfAMeeting() {
        game.kernel().settings().reset(CULT_REMIND_SECONDS);
        island(MINES);
        var soon = listen("cult_soon");
        now = MEETING.minusSeconds(60);
        game.ticks(40);
        assertEquals(List.of(), game.alerts());
        assertTrue(values.get(LINE).isEmpty());
        assertEquals(List.of(Map.of("seconds", 60L)), soon);
    }

    @Test
    void optInElsewhere() {
        island("hub");
        now = MEETING.minusSeconds(60);
        game.ticks(40);
        assertTrue(game.alerts().isEmpty());
        game.kernel().settings().set(CULT_ANYWHERE, true);
        game.ticks(20);
        assertEquals(List.of("sound PING"), game.alerts());
        assertFalse(get(CULT_SHOW));
    }

    private String raffleRow() {
        return MiningTest.plain(MiningHud.content(values));
    }

    @Test
    void theRaffleCountsTicketsAndRemindsOnce() {
        island(MINES);
        var event = values.publish(MiningEvents.EVENT);
        var left = values.publish(MiningEvents.LEFT);
        var ending = listen("raffle_ending");
        event.set("Raffle");
        left.set(80L);
        assertTrue(values.get(RAFFLE_TICKETS).isEmpty());
        sidebar("Tickets: 0", "Pool: 38");
        assertTrue(raffleRow().contains("Raffle 0/10 tickets · 1m 20s left"), raffleRow());
        left.set(30L);
        game.ticks(20);
        assertTrue(game.alerts().isEmpty(), "who takes no part hears nothing");
        left.set(80L);
        sidebar("Tickets: 8 (17.4%)", "Pool: 46");
        game.ticks(20);
        assertEquals(8L, get(RAFFLE_TICKETS));
        assertTrue(game.alerts().isEmpty());
        left.set(29L);
        game.ticks(40);
        assertEquals(2, game.alerts().size(), "one notice and its sound");
        assertTrue(game.alerts().getFirst().contains("Raffle ends in 29s · 2 more tickets or no reward"));
        assertEquals(List.of(Map.of("seconds", 29L, "tickets", 8L)), ending);
        sidebar("Tickets: 12 (21%)", "Pool: 57");
        assertTrue(raffleRow().contains("Raffle 12 tickets · 29s left"), raffleRow());
        event.clear();
        assertTrue(values.get(RAFFLE_TICKETS).isEmpty());
        assertTrue(values.get(RAFFLE_SHOW).isEmpty());
        assertFalse(raffleRow().contains("Raffle"));
    }

    /** Mining events is another feature, not even here: the Raffle and Don Expresso know their event themselves. */
    @Test
    void theRaffleAndDonNeedNoMiningEvents() {
        island(MINES);
        var ending = listen("raffle_ending");
        chat("RAFFLE STARTED!");
        sidebar("Tickets: 8 (17.4%)", "Pool: 46");
        assertTrue(raffleRow().contains("Raffle 8/10 tickets"), raffleRow());
        now = now.plusSeconds(155);
        game.ticks(20);
        assertEquals(List.of(Map.of("seconds", 25L, "tickets", 8L)), ending);
        chat("RAFFLE ENDED!");
        assertTrue(values.get(RAFFLE_SHOW).isEmpty());

        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"), GameText.of("Event:"),
                GameText.of(" Mining Event: Mithril Gourmand"), GameText.of(" Ends in: 5m"))));
        sidebar("Remaining: 80 Tasty Mithril", "Your Tasty Mithril: 6 (+6)");
        assertEquals(80L, get(GOURMAND_LEFT));
        assertTrue(raffleRow().contains("needs 80 · you gave 6/10"), raffleRow());
        assertFalse(raffleRow().contains("Mithril Gourmand"), "the event's own row stays off");
        assertTrue(values.get(MiningEvents.EVENT).isEmpty());
        now = now.plusSeconds(400);
        game.ticks(20);
        assertTrue(values.get(GOURMAND_SHOW).isEmpty());
    }

    @Test
    void enoughTicketsOrTheSwitchKeepTheRaffleQuiet() {
        island(MINES);
        values.publish(MiningEvents.EVENT).set("Raffle");
        values.publish(MiningEvents.LEFT).set(20L);
        game.kernel().settings().set(RAFFLE, false);
        sidebar("Tickets: 9 (50%)");
        game.ticks(20);
        assertTrue(game.alerts().isEmpty());
        sidebar("Tickets: 10 (50%)");
        game.kernel().settings().set(RAFFLE, true);
        game.ticks(20);
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void whatIsCarriedBeforeTheProfileIdCounts() {
        island(MINES);
        values.publish(MiningEvents.EVENT).set("Mithril Gourmand");
        game.kernel().events().post(new InventorySnapshot(Map.of(0, item("MITHRIL_GOURMAND", 5))));
        chat(SECOND);
        var full = listen("don_full");
        chat("[NPC] Don Expresso: I DON'T FEEL SO GOOD...");
        assertEquals(List.of(Map.of("carried", 5L)), full);
    }

    @Test
    void gourmand() {
        island(MINES);
        var event = values.publish(MiningEvents.EVENT);
        event.set("Mithril Gourmand");
        sidebar("Give Tasty Mithril to Don!", "Remaining: 80 Tasty Mithril", "Your Tasty Mithril: 6 (+6)");
        assertEquals(80L, get(GOURMAND_LEFT));
        assertEquals(6L, get(GOURMAND_YOURS));
        assertTrue(MiningTest.plain(MiningHud.content(values)).contains("needs 80 · you gave 6/10"));
        sidebar("Remaining: FULL", "Your Tasty Mithril: 12");
        assertEquals(0L, get(GOURMAND_LEFT));
        var full = listen("don_full");
        String line = "[NPC] Don Expresso: I DON'T FEEL SO GOOD...";
        game.kernel().events().post(new InventorySnapshot(Map.of(0, item("MITHRIL_GOURMAND", 5),
                1, item("MITHRIL_GOURMAND", 7), 2, item("MITHRIL_ORE", 5))));
        assertEquals(12L, get(GOURMAND_CARRIED));
        chat(line);
        assertTrue(game.alerts().getFirst().contains("you carry 12 Tasty Mithril · /tptodonexpresso"));
        game.kernel().settings().set(DON, false);
        chat(line);
        game.kernel().settings().set(DON, true);
        game.kernel().events().post(new InventorySnapshot(Map.of()));
        chat(line);
        assertEquals(2, game.alerts().size());
        assertEquals(List.of(Map.of("carried", 12L), Map.of("carried", 12L), Map.of("carried", 0L)), full);
        event.clear();
        for (var key : List.of(GOURMAND_LEFT, GOURMAND_YOURS, GOURMAND_CARRIED, GOURMAND_SHOW)) {
            assertTrue(values.get(key).isEmpty());
        }
        game.kernel().settings().set(Setting.toggle("mining.dailies.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(KING_TODAY).isEmpty());
    }
}
