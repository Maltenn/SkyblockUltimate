package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.DropOdds;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The RNG meter as the menus of patch 0.28 show it, and the reminder for a meter without a drop. */
class SlayerRngTest {
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String STORED = "   RNG Meter - 2,633,288 Stored XP";
    private static final String NOTHING = "Zombie RNG meter · no drop chosen, see Maddox";
    private static final String EMPTY = "You don't have an RNG drop selected!";
    private static final String[] INTRO = {"Your RNG Meter fills with Zombie", "Slayer XP every time you defeat",
            "a Revenant Horror.", ""};

    private Instant now = Instant.parse("2026-12-23T12:00:00Z");
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private List<String> lines;
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        lines = Lines.of(game);
        game.services().triggers().listen(Id.of("slayer.rng.empty"), events::add);
        warp("mini1A");
        quest("Revenant Horror IV");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void warp(String server) {
        game.warp(server, "hub", "Apple", PROFILE);
    }

    private void quest(String boss) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Stream.of("12/23/26 m1A", "Slayer Quest", boss,
                "(0/2,400) Combat XP").map(GameText::of).toList()));
    }

    private void boss() {
        now = now.plusSeconds(60);
        game.accept(new Facts.Chat(GameText.of(STORED), false));
    }

    private static SlotItem item(int slot, String id, String name, String... lore) {
        return new SlotItem(slot, "minecraft:stone", id, 1, GameText.of(name), Stream.of(lore).map(GameText::of).toList());
    }

    private static SlotItem button(String boss, String... rest) {
        return item(35, null, boss + " RNG Meter", Stream.concat(Stream.of(INTRO), Stream.of(rest)).toArray(String[]::new));
    }

    private void menu(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
        game.accept(new Facts.MenuClosed(1));
    }

    private static final String[] MATCHA = {"Selected Drop", "Matcha Dye", "", "Progress: 10.5%",
            "                          2,631,638/25M", "", "Click to view!"};

    private Optional<String> matcha() {
        return DropOdds.meter(values, "Revenant Horror IV", "DYE_MATCHA", "Matcha Dye");
    }

    @Test
    void confirmedMeterFollowsTheProfileAndStopsWithTheReader() {
        menu("Slayer", button("Revenant Horror", MATCHA));
        assertEquals(Optional.of("RNG meter 10%"), matcha());
        boss();
        assertEquals(Optional.of("RNG meter 10%, full in about 13,556 bosses like your last"), matcha());
        var beforeWarp = matcha();
        warp("mini2B");
        assertEquals(beforeWarp, matcha());
        game.warp("mini3C", "hub", "Banana", "11111111-1111-1111-1111-111111111111");
        assertTrue(matcha().isEmpty());
        menu("Slayer", button("Revenant Horror", MATCHA));
        assertTrue(matcha().isPresent());
        var enabled = Setting.toggle("combat.slayer.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertTrue(matcha().isEmpty());
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(matcha().isEmpty(), "the saved reading could be stale");
    }

    @Test
    void readsTheSelectedDropOfTheLiveMeterMenu() {
        menu("Revenant Horror RNG Meter", button("Revenant Horror", MATCHA),
                item(20, "FOUL_FLESH", "Foul Flesh", "Slayer XP: 2,631,638/5,000", "", "Click to select!"),
                item(21, "DYE_MATCHA", "Matcha Dye", "Progress: 10.5%", "                          2,631,638/25M", "", "SELECTED"));
        assertEquals(Optional.of("Matcha Dye"), values.get(SlayerRng.DROP));
        assertEquals(Optional.of("2,631,638/25,000,000 XP"), values.get(SlayerRng.XP));
        boss();
        assertEquals(Optional.of("2,633,288/25,000,000 XP"), values.get(SlayerRng.XP));
        assertEquals(List.of(), lines);
    }

    @Test
    void theButtonIsEnoughAndLeavesOtherMetersInTheBackground() {
        menu("Slayer", button("Revenant Horror", MATCHA), button("Sven Packmaster", "Selected Drop", "Overflux Capacitor", "",
                "Progress: 50%", "   333,350/666.7k"));
        assertEquals(Optional.of("Matcha Dye"), values.get(SlayerRng.DROP));
        quest("Sven Packmaster IV");
        assertEquals(Optional.of("Overflux Capacitor"), values.get(SlayerRng.DROP));
        assertEquals(Optional.of("333,350/666,700 XP"), values.get(SlayerRng.XP));
    }

    @Test
    void saysOnceADayThatNothingIsSelected() {
        boss();
        assertEquals(List.of(), lines);
        menu("Slayer", button("Revenant Horror", EMPTY));
        assertEquals(List.of(), lines);
        boss();
        boss();
        assertEquals(List.of(NOTHING), lines);
        assertEquals(List.of(Map.of("type", "zombie")), events);
        assertEquals(List.of(), game.alerts());
        warp("mini2B");
        quest("Revenant Horror IV");
        boss();
        assertEquals(1, lines.size());
        now = now.plus(Duration.ofHours(24));
        boss();
        assertEquals(2, lines.size());
        quest("Sven Packmaster IV");
        boss();
        assertEquals(2, lines.size());
    }

    @Test
    void rememberedAcrossAWarpAndEndedByASelection() {
        menu("Revenant Horror RNG Meter", item(4, null, "Info", "You don't have an RNG drop selected!"));
        warp("mini2B");
        quest("Revenant Horror IV");
        boss();
        assertEquals(List.of(NOTHING), lines);
        menu("Revenant Horror", button("Revenant Horror", MATCHA));
        now = now.plus(Duration.ofHours(30));
        boss();
        assertEquals(1, lines.size());
        menu("Revenant Horror", button("Revenant Horror", "Selected Drop", "None"));
        assertTrue(values.get(SlayerRng.DROP).isEmpty());
        boss();
        assertEquals(2, lines.size());
        settings.set(SlayerTracker.RNG_EMPTY, false);
        now = now.plus(Duration.ofHours(30));
        boss();
        assertEquals(2, lines.size());
    }

    @Test
    void anUnknownButtonProvesNothing() {
        menu("Revenant Horror", item(34, null, "Revenant Horror RNG Meter", "Loading..."));
        menu("Revenant Horror", button("Revenant Horror", "Selected Drop"));
        menu("Slayer", item(35, null, "Catacombs RNG Meter", INTRO));
        // The whole explanation without a "Selected Drop" part: likely empty, but no words say so.
        menu("Slayer", button("Revenant Horror", "Click to view!"));
        // The meter's page while its drops are not there yet, or without the meter itself.
        menu("Revenant Horror RNG Meter", button("Revenant Horror"));
        menu("Revenant Horror RNG Meter", FOUL_FLESH);
        boss();
        assertEquals(List.of(), lines);
    }

    private static final SlotItem FOUL_FLESH = item(11, "FOUL_FLESH", "Foul Flesh", "Tier II amount: 1", "",
            "Slayer XP: 2,631,638/5,000", "", "Click to select!");

    @Test
    void aMeterPageWithDropsAndNoneSelectedIsEmpty() {
        // A search that leaves the selected drop out proves nothing.
        menu("Revenant Horror RNG Meter", button("Revenant Horror", MATCHA), FOUL_FLESH);
        assertEquals(Optional.of("Matcha Dye"), values.get(SlayerRng.DROP));
        boss();
        assertEquals(List.of(), lines);
        menu("Revenant Horror RNG Meter", button("Revenant Horror"), FOUL_FLESH);
        assertTrue(values.get(SlayerRng.DROP).isEmpty());
        boss();
        assertEquals(List.of(NOTHING), lines);
    }

    @Test
    void aDropPickedAfterTheMenuWasReadEndsTheReminder() {
        menu("Slayer", button("Revenant Horror", EMPTY));
        game.accept(new Facts.Chat(GameText.of("Me: You set your Revenant Horror RNG Meter to drop Matcha Dye!"), false));
        game.accept(new Facts.Chat(GameText.of("You set your Sven Packmaster RNG Meter to drop Celeste Dye!"), false));
        boss();
        assertEquals(List.of(NOTHING), lines);
        now = now.plus(Duration.ofHours(30));
        game.accept(new Facts.Chat(GameText.of("You set your Revenant Horror RNG Meter to drop Matcha Dye!"), false));
        boss();
        warp("mini2B");
        quest("Revenant Horror IV");
        boss();
        assertEquals(1, lines.size());
    }

    @Test
    void provenEmptyBeforeTheProfileIsKnownReplacesTheSavedDrop() {
        menu("Slayer", button("Revenant Horror", MATCHA));
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "hub", null));
        quest("Revenant Horror IV");
        menu("Slayer", button("Revenant Horror", EMPTY));
        boss();
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + PROFILE), false));
        assertTrue(values.get(SlayerRng.DROP).isEmpty());
        boss();
        assertEquals(List.of(NOTHING), lines);
    }

    @Test
    void hidesTheChatLineOnlyWhileTheCardShowsTheMeter() {
        var filter = game.services().chatFilter();
        menu("Slayer", button("Revenant Horror", MATCHA));
        assertTrue(filter.decide(STORED).keeps());
        settings.set(SlayerTracker.RNG_HIDE_CHAT, true);
        assertTrue(filter.decide(STORED).hide());
        assertTrue(filter.decide("Me: " + STORED).keeps());
        menu("Slayer", button("Revenant Horror", EMPTY));
        assertTrue(filter.decide(STORED).keeps());
        quest("Sven Packmaster IV");
        assertTrue(filter.decide(STORED).keeps());
    }
}
