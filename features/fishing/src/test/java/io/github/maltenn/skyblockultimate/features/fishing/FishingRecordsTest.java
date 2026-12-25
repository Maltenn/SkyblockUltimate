package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.fishing.FishingRecords.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FishingRecordsTest {
    private static final String NURSE = "A tiny fin emerges from the water, you've caught a Nurse Shark.";
    private static final String WHITE = "Hide no longer, a Great White Shark has tracked your scent to the shore.";
    private static final String SQUID = "A Squid appeared.";
    private static final String END = RecordPatterns.FESTIVAL_ENDED.examples().getFirst();
    private static final String FIRST = "Profile ID: 00000000-0000-0000-0000-000000000001";
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Values values;
    private Tracker tracker;
    private ValuePublisher<Long> hook, marker;
    private ValuePublisher<Boolean> bite;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        values = replay.kernel().services().get(Values.class);
        tracker = replay.services().trackers().tracker(TRACKER);
        hook = values.publish(SkyblockValues.BOBBER_TENTHS);
        marker = values.publish(SkyblockValues.BITE_COUNTDOWN_TENTHS);
        bite = values.publish(SkyblockValues.BITE);
        chat(FIRST);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private List<Map<String, Object>> listen(String kind) {
        var events = new ArrayList<Map<String, Object>>();
        replay.services().triggers().listen(Id.of("fishing." + kind), events::add);
        return events;
    }

    private void chat(String line) {
        replay.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        replay.ticks(10);
    }

    private void doubles(int count, String line) {
        for (int i = 0; i < count; i++) {
            chat("It's a Double Hook!");
            chat(line);
            advance(2);
        }
    }

    @Test
    void hooksAndEnd() {
        replay.kernel().settings().set(CHAT, true);
        var ends = listen("streak_ended");
        replay.kernel().settings().set(SeaCreatureSpecies.COUNT_DOUBLE, false);
        doubles(3, NURSE);
        assertEquals(3, values.get(DOUBLE_HOOK_STREAK).orElseThrow());
        assertEquals(6, values.get(FESTIVAL_SHARKS).orElseThrow());
        assertFalse(replay.alerts().stream().anyMatch(s -> s.startsWith("title New best")));
        chat(SQUID);
        assertEquals(0, values.get(DOUBLE_HOOK_STREAK).orElseThrow());
        assertEquals(3, values.get(DOUBLE_HOOK_BEST).orElseThrow());
        assertEquals(List.of(Map.of("record", "double_hook", "length", 3L, "best", 3L, "new_best", true)), ends);
        assertTrue(replay.alerts().contains("chat [SBU] Double Hook streak 3 · new best"));
        assertTrue(replay.hovers().contains("Previous best 0"));
    }

    @Test
    void oneLiveAlert() {
        replay.kernel().settings().set(ALERT, true);
        var records = listen("record");
        tracker.setLabel("best.double_hook", "3");
        doubles(3, SQUID);
        int before = replay.alerts().size();
        doubles(2, SQUID);
        assertEquals(List.of(Map.of("record", "double_hook", "value", 4L, "previous", 3L)), records);
        assertEquals(List.of("title New best · Double Hook 4", "sound LEVEL_UP"),
                replay.alerts().subList(before, replay.alerts().size()));
        assertEquals(5, values.get(DOUBLE_HOOK_BEST).orElseThrow());
    }

    @Test
    void mutedRecordStillFires() {
        var records = listen("record");
        tracker.setLabel("best.double_hook", "3");
        replay.kernel().settings().set(ALERT, false);
        doubles(3, SQUID);
        int before = replay.alerts().size();
        doubles(1, SQUID);
        assertEquals(1, records.size());
        assertEquals(before, replay.alerts().size());
    }

    @Test
    void summaryOnce() {
        var ends = listen("festival_ended");
        doubles(1, NURSE);
        chat(WHITE);
        assertTrue(values.get(FESTIVAL_ACTIVE).orElseThrow());
        String detail = "Nurse 2 · Blue 0 · Tiger 0 · Great White 1";
        assertEquals(detail, values.get(FESTIVAL_SHARKS_DETAIL).orElseThrow());
        assertEquals(1, values.get(FESTIVAL_GREAT_WHITES).orElseThrow());
        chat(END);
        chat(END);
        assertEquals(List.of(Map.of("sharks", 3L, "nurse", 2L, "blue", 0L, "tiger", 0L, "great_white", 1L,
                "best", 3L, "great_white_best", 1L, "new_best", true, "great_white_new_best", true,
                "source", "chat")), ends);
        assertFalse(values.get(FESTIVAL_ACTIVE).orElseThrow());
        assertTrue(values.get(FESTIVAL_SHARKS_DETAIL).isEmpty());
        assertTrue(values.get(FESTIVAL_SHARKS).isEmpty());
        assertTrue(values.get(FESTIVAL_GREAT_WHITES).isEmpty());
        assertTrue(replay.alerts().stream().noneMatch(s -> s.startsWith("title Festival")), "chat says it");
        assertTrue(replay.alerts().contains("chat [SBU] Festival: 3 sharks (" + detail + ") · new best"));
        var zone = java.time.ZoneId.systemDefault();
        assertTrue(replay.hovers().contains("Sharks 3 · " + now.atZone(zone).toLocalDate()
                + "\nGreat White best 1 · " + now.atZone(zone).toLocalDate()));
    }

    @Test
    void timeoutInSession() {
        var ends = listen("festival_ended");
        chat(NURSE);
        advance(3960);
        assertEquals("timeout", ends.getFirst().get("source"));
        assertTrue(replay.alerts().stream().anyMatch(s -> s.startsWith("chat [SBU] Festival:")));
        assertFalse(replay.alerts().stream().anyMatch(s -> s.startsWith("title Festival ·")));
    }

    @Test
    void silentOnActivation() {
        var ends = listen("festival_ended");
        var enabled = Setting.toggle("fishing.records.enabled", true);
        chat(NURSE);
        replay.kernel().settings().set(enabled, false);
        replay.kernel().features().refresh();
        advance(3960);
        assertTrue(ends.isEmpty());
        int before = replay.alerts().size();
        replay.kernel().settings().set(enabled, true);
        replay.kernel().features().refresh();
        assertEquals("timeout", ends.getFirst().get("source"));
        assertEquals(before, replay.alerts().size());
        assertEquals(1, values.get(FESTIVAL_SHARKS_BEST).orElseThrow());
    }

    private void reel(boolean bit) {
        hook.set(8L);
        marker.set(2L);
        bite.set(bit);
        bite.clear();
        marker.clear();
        now = now.plusMillis(300);
        hook.clear();
        advance(2);
    }

    @Test
    void treasureAndPlainReels() {
        chat("GREAT CATCH! Deep Sea Orb!");
        reel(true);
        chat("OUTSTANDING JUNK CATCH! You caught a Rusty Coin!");
        reel(true);
        assertEquals(2, values.get(GREAT_STREAK).orElseThrow());
        assertEquals(1, values.get(OUTSTANDING_STREAK).orElseThrow());
        reel(false);
        assertEquals(2, values.get(TREASURE_CATCH_STREAK).orElseThrow());
        reel(true);
        assertEquals(0, values.get(TREASURE_CATCH_STREAK).orElseThrow());
        assertEquals(2, values.get(TREASURE_CATCH_BEST).orElseThrow());
        assertEquals(2, values.get(GREAT_STREAK).orElseThrow());
    }

    @Test
    void profileAndHud() {
        tracker.setLabel("best.great", "7");
        replay.kernel().settings().set(HUD, false);
        replay.kernel().settings().set(HUD, true);
        assertEquals(Element.EMPTY, content(values));
        hook.set(4L);
        doubles(1, NURSE);
        assertTrue(content(values).toString().contains("Double Hook"));
        assertTrue(content(values).toString().contains("Nurse 2"));
        assertNotEquals(Element.EMPTY, content(widget().previewReader()));
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        assertEquals(0, values.get(DOUBLE_HOOK_BEST).orElseThrow());
        assertEquals(Element.EMPTY, content(values));
        chat(FIRST);
        assertEquals(1, values.get(DOUBLE_HOOK_BEST).orElseThrow());
        assertEquals(7, values.get(GREAT_BEST).orElseThrow());
        assertEquals(2, values.get(FESTIVAL_SHARKS).orElseThrow());
    }

    @Test
    void oneSharkIsNotSharks() {
        chat(WHITE);
        chat(END);
        assertTrue(replay.alerts().stream().anyMatch(a -> a.contains("Festival: 1 shark (")), replay.alerts().toString());
    }
}
