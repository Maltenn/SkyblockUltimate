package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.HoppityEggPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The egg book of one module and the Hitman of another: six eggs, each replaced 40 minutes after it came. */
class HitmanWatchTest {
    private static final Instant HUNT = SkyblockEvent.HOPPITYS_HUNT.current(Instant.parse("2026-12-14T12:00:00Z")).start();
    private static final String FULL = "Hitman is full · eggs from now on are lost · /cf";
    private static final String SHOULD = "Hitman should be full · eggs from now on are lost · /cf";
    private static final String FOUND_LUNCH = HoppityEggPatterns.FOUND.examples().getFirst();
    /** When the sixth egg of a Hunt is replaced, in seconds: Supper comes at 2,250. */
    private static final int SIXTH = 4_650;

    private final List<String> lines = new ArrayList<>();
    private final List<Object> sure = new ArrayList<>();
    private Instant now = HUNT.plusSeconds(10);
    private ReplayHarness game;
    private int server;

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = Stream.of(new io.github.maltenn.skyblockultimate.features.items.GeneratedModule().modules(),
                new io.github.maltenn.skyblockultimate.features.world.GeneratedModule().modules())
                .flatMap(List::stream).toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> now, modules);
        game.services().alerts().log().listen(entry -> lines.add(entry.text()));
        game.services().triggers().listen(Id.of("items.hitman_full"), fields -> sure.add(fields.get("sure")));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        warp("hub", 1);
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String mode, int profile) {
        game.warp("mini" + ++server + "A", mode, profile == 1 ? "Apple" : "Banana",
                "00000000-0000-0000-0000-00000000000" + profile);
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    /** Plays on until this second of the Hunt. */
    private void until(int second) {
        Instant end = HUNT.plusSeconds(second);
        while (now.isBefore(end)) {
            now = now.plusSeconds(10);
            game.ticks(20);
        }
    }

    private void look(int eggs) {
        game.accept(new Facts.MenuOpened(server, GameText.of("Chocolate Factory"), 54));
        game.accept(new Facts.MenuContents(server, List.of(new SlotItem(51, "minecraft:bow", null, 1,
                GameText.of("Rabbit Hitman"), Stream.of("Available eggs: " + eggs, "Purchased slots: 6/28")
                        .map(GameText::of).toList()))));
        game.accept(new Facts.MenuClosed(server));
        game.ticks(20);
    }

    private long said(String text) { return lines.stream().filter(line -> line.contains(text)).count(); }

    private Optional<Object> value(String id) { return game.session().values().get(Id.of(id)); }

    @Test
    void theLastSlotIsToldOnceAcrossWarps() {
        until(60);
        look(0);
        until(3_000);
        assertEquals(Optional.of(5L), value("items.hitman_open_slots"));
        warp("combat_3", 1);
        until(4_000);
        assertEquals(Optional.of(2L), value("items.hitman_open_slots"));
        until(SIXTH - 10);
        assertEquals(0, said("Hitman"), lines::toString);
        until(SIXTH + 10);
        assertEquals(1, said(FULL), lines::toString);
        assertEquals(Optional.of(0L), value("items.hitman_open_slots"));
        assertEquals(Optional.of(HUNT.getEpochSecond() + SIXTH), value("items.hitman_full_since"));
        warp("hub", 1);
        until(9_000);
        assertEquals(1, said("Hitman"), lines::toString);
        assertEquals(0, said("respawns in"), "no call for every egg that is lost now");
        assertEquals(List.of(true), sure);
        look(6);
        until(12_000);
        assertEquals(Optional.empty(), value("items.hitman_full_since"), "read, and nobody knows since when");
        look(0);
        assertEquals(Optional.of(6L), value("items.hitman_open_slots"));
        until(14_600);
        assertEquals(2, said(FULL), "emptied and full again: " + lines);
    }

    @Test
    void anEggThePlayerFoundIsNotMissed() {
        until(60);
        look(0);
        until(1_000);
        chat(FOUND_LUNCH);
        until(5_140);
        assertEquals(0, said("Hitman"), lines::toString);
        until(5_160);
        assertEquals(1, said(FULL), "with the second Breakfast egg: " + lines);
    }

    @Test
    void inARunTheNewsWaits() {
        until(60);
        look(0);
        until(4_000);
        warp("dungeon", 1);
        until(SIXTH + 20);
        assertEquals(0, said("Hitman"), lines::toString);
        assertEquals(List.of(true), sure, "the player's own rules hear it at once");
        warp("hub", 1);
        until(SIXTH + 200);
        assertTrue(said("Hitman is full · /cf") > 0, lines::toString);
        assertEquals(0, said("eggs from now on"), lines::toString);
    }

    @Test
    void anotherProfileInBetweenLeavesItAtAbout() {
        until(60);
        look(0);
        until(4_000);
        warp("hub", 2);
        until(4_200);
        assertEquals(Optional.empty(), value("items.hitman_open_slots"));
        warp("hub", 1);
        until(SIXTH + 10);
        assertEquals(1, said(SHOULD), lines::toString);
        assertEquals(0, said(FULL), lines::toString);
        assertEquals(Optional.of(true), value("items.hitman_about"));
        assertEquals(List.of(false), sure);
    }

    @Test
    void awayForHoursIsNoNews() {
        until(60);
        look(0);
        now = HUNT.plusSeconds(20_000);
        warp("hub", 1);
        until(20_600);
        assertEquals(0, said("Hitman"), lines::toString);
        assertEquals(Optional.of(0L), value("items.hitman_open_slots"));
        assertEquals(Optional.of(true), value("items.hitman_about"));
    }

    /** Six eggs opened in his own menu, which shows no times: their slots rest 20 minutes each, one after the other. */
    @Test
    void theSlotsOfOpenedEggsRest() {
        until(60);
        look(6);
        for (int i = 0; i < 6; i++) chat("HOPPITY'S HUNT You found a Hitman Egg!");
        game.ticks(20);
        assertEquals(Optional.of(0L), value("items.hitman_eggs"));
        assertEquals(Optional.of(0L), value("items.hitman_open_slots"));
        until(1_300);
        assertEquals(Optional.of(1L), value("items.hitman_open_slots"), "the first is back");
        until(SIXTH + 10);
        assertEquals(0, said("Hitman is full"), "six more eggs were lost, but he does not hold six: " + lines);
    }

    /** Nobody follows the eggs then: slots that may be gone are not called free. */
    @Test
    void withTheEggTimersOffFreeSlotsAreNotPromised() {
        game.kernel().settings().set(Setting.toggle("world.hoppity_eggs.enabled", true), false);
        game.kernel().features().refresh();
        until(60);
        look(2);
        until(2_740);
        assertEquals(Optional.of(4L), value("items.hitman_open_slots"), "no egg was replaced yet");
        until(2_760);
        assertEquals(Optional.empty(), value("items.hitman_open_slots"));
        assertEquals(Optional.of(2L), value("items.hitman_eggs"), "at least");
        assertEquals(Optional.of(0L), value("items.hitman_taken_since"));
        look(3);
        assertEquals(Optional.of(3L), value("items.hitman_open_slots"), "read again");
        until(3_090);
        assertEquals(Optional.of(3L), value("items.hitman_open_slots"));
        until(3_110);
        assertEquals(Optional.empty(), value("items.hitman_open_slots"), "the next meal");
        look(6);
        until(6_000);
        assertEquals(Optional.of(0L), value("items.hitman_open_slots"), "a full Hitman takes no more");
        assertEquals(List.of(), lines);
    }

    @Test
    void theNextHuntStartsWithoutAnOldReading() {
        until(60);
        look(0);
        until(3_000);
        now = now.plusSeconds(3 * 86_400);
        warp("hub", 1);
        game.ticks(40);
        assertEquals(Optional.empty(), value("items.hitman_open_slots"), "31 hours of eggs nobody followed");
        assertEquals(Optional.empty(), value("items.hitman_eggs"), "nor that he holds none");
        now = HUNT.plusSeconds(SkyblockCalendar.YEAR_SECONDS + 100);
        warp("hub", 1);
        game.ticks(40);
        assertEquals(Optional.empty(), value("items.hitman_open_slots"));
        assertEquals(List.of(), lines);
        look(2);
        assertEquals(Optional.of(4L), value("items.hitman_open_slots"));
        assertFalse(value("items.hitman_taken_since").isPresent());
        assertTrue(value("world.hoppity_hunt_active").isPresent());
    }
}
