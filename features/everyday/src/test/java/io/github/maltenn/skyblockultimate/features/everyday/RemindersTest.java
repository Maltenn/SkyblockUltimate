package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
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

class RemindersTest {
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-24T12:00:00Z");
    private ReplayHarness game;
    private final List<Map<String, Object>> fired = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.Location("lobby1", null, null, null, null));
        game.services().triggers().listen(Id.of("reminders.due"), fired::add);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private String run(String input) {
        var reply = game.services().modCommands().run("remind " + input);
        assertTrue(reply.done(), reply.text());
        return reply.text();
    }

    private String refused(String input) {
        var reply = game.services().modCommands().run("remind " + input);
        assertFalse(reply.done(), reply.text());
        return reply.text();
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private List<String> told() {
        return told(game);
    }

    private static List<String> told(ReplayHarness game) {
        return game.services().alerts().log().since(0).stream().filter(e -> e.feature().equals("everyday.reminders"))
                .map(e -> e.kind() + " " + e.text()).toList();
    }

    private Element card() {
        return game.hud().widget(Id.of("everyday.reminders")).content().apply(game.session().values());
    }

    @Test
    void toldOnceThenWaitsOnTheCardUntilDone() {
        assertTrue(run("30m Check the Forge").startsWith("Check the Forge · in 30m · "));
        advance(1799);
        assertEquals(List.of(), told());
        assertEquals(Element.EMPTY, card());
        advance(1);
        assertEquals(List.of("sound bell", "notice Check the Forge"), told());
        assertEquals(Map.of("text", "Check the Forge", "late_seconds", 0L), fired.getFirst());
        assertTrue(card().toString().contains("Check the Forge · now"));
        game.warp("mini2", "combat_3", "Apple", "12345678-1234-1234-1234-123456789012");
        advance(300);
        assertEquals(1, fired.size());
        assertTrue(card().toString().contains("Check the Forge · 5m ago"));
        assertTrue(game.hud().click(Id.of("everyday.reminders")));
        assertEquals(Element.EMPTY, card());
        assertEquals("No reminder is due", refused("done"));
    }

    @Test
    void snoozeTellsItAgain() {
        run("5m Sell");
        advance(300);
        assertTrue(run("snooze").startsWith("Sell again in 10m"));
        assertEquals(Element.EMPTY, card());
        advance(599);
        assertEquals(1, fired.size());
        advance(1);
        assertEquals(2, fired.size());
        assertTrue(run("snooze 1 h").contains("in 1h"));
        refused("snooze");
    }

    @Test
    void aLengthLastsAsLongWhenThePcClockIsSetBack() {
        run("30m Forge");
        run("1m Told");
        advance(600);
        assertEquals(1, fired.size());
        advance(-3600);
        assertTrue(card().toString().contains("Told · 9m ago"), "still waiting: " + card());
        assertTrue(run("list").contains("Forge · in 20m"), run("list"));
        advance(1199);
        assertEquals(1, fired.size());
        advance(1);
        assertEquals(2, fired.size());
        assertEquals(0L, fired.getLast().get("late_seconds"));
    }

    @Test
    void aTimeOfDayFollowsThePcClockAndIsToldOnce() {
        String at = java.time.LocalTime.ofInstant(now.plusSeconds(1800), java.time.ZoneId.systemDefault()).toString();
        run(at + " Dark Auction");
        advance(1500);
        advance(-600);
        advance(899);
        assertEquals(0, fired.size());
        advance(1);
        assertEquals(1, fired.size());
        advance(-600);
        assertTrue(card().toString().contains("Dark Auction · now"));
        assertTrue(run("list").contains("Dark Auction · now"));
        advance(900);
        assertEquals(1, fired.size());
    }

    @Test
    void missedOnesComeTogetherOnTheNextVisit() {
        run("1h Forge");
        run("2h Minions");
        run("9h Later");
        String saved = game.kernel().settings().get(Reminders.LIST);
        now = now.plusSeconds(4 * 3600);
        var second = ReplayHarness.withServices(folder.resolve("again"), () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        second.kernel().settings().set(Reminders.LIST, saved);
        second.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        assertEquals(List.of("sound bell", "notice 2 reminders · Forge and more"), told(second));
        assertEquals(List.of(), second.errors());
    }

    @Test
    void listRemoveAndLimits() {
        assertTrue(run("").startsWith("No reminders."));
        run("2h Second");
        run("1h First");
        String list = run("list");
        assertTrue(list.indexOf("1. First") > 0 && list.indexOf("2. Second") > 0, list);
        assertEquals("Removed First", run("remove 1"));
        refused("remove 9");
        assertEquals("What should I remind you of?", refused("5m"));
        assertEquals("Start with 30m, 1h30m, 20:00 or tomorrow 8am", refused("check it"));
        for (int i = 0; i < 29; i++) run("5m x" + i);
        refused("5m one too many");
    }

    @Test
    void damagedSavesKeepTheGoodLines() {
        var book = new ReminderBook("x 1 0 a\n1 9999999999999999999 0 b\n2 5 0 good one\n2 6 0 twice\n3 5 0\n4 99999999999999999 0 far");
        assertEquals("2 5 0 good one", book.save());
        assertEquals("1 5 3 told length", new ReminderBook("1 5 3 told length").save());
    }

    @Test
    void theEditorChangesTextAndTime() {
        var list = new ReminderList(game.kernel().settings(), () -> now);
        String id = list.add(Map.of("text", "Forge", "when", "30m"));
        list.set(id, "text", "Forge is ready");
        list.set(id, "when", "2h");
        list.set(id, "when", "");
        assertThrows(IllegalArgumentException.class, () -> list.set(id, "when", "2h and more"));
        var entry = list.entries().getFirst();
        assertEquals("Forge is ready", entry.name());
        assertTrue(entry.detail().startsWith("in 2h · "));
        list.remove(id);
        assertEquals(List.of(), list.entries());
    }
}
