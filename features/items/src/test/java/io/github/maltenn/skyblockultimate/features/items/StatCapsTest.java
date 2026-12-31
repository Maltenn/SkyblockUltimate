package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StatCapsTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private static final SkyblockItem ROD = rod("Fishing Speed: +80", "Sea Creature Chance: +15%");
    private static final List<String> SPEED_FIRST = List.of("5 Wet Books", "Piscary VII", "Angler VI");

    /** Noon, when no weather is due. */
    private Instant now = Instant.parse("2026-12-31T12:00:00Z");
    @TempDir Path folder;
    private Optional<Vec3> bobber = Optional.empty();

    private static SkyblockItem rod(String... lore) {
        String[] all = Arrays.copyOf(lore, lore.length + 1);
        all[lore.length] = "LEGENDARY FISHING ROD";
        return item("TEST_ROD", ",\"modifier\":\"pitchin\",\"rarity_upgrades\":1,\"enchantments\":{\"angler\":5,\"piscary\":6}", all);
    }

    private static SkyblockItem item(String id, String fields, String... lore) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"" + fields + "}"), id, List.of(lore), 1).orElseThrow();
    }

    private static FixedPrices prices(FixedPrices prices) {
        return prices.bazaar("WET_BOOK", 40_000, 30_000).bazaar("ENCHANTMENT_PISCARY_7", 90_000, 80_000)
                .bazaar("ENCHANTMENT_ANGLER_6", 650_000, 600_000);
    }

    /** The three steps this is about, in the order of the list. */
    private static List<String> order(Map<String, Double> have, double cap) {
        return steps(have == null ? StatCaps.NONE : StatCaps.of(have, cap)).stream().map(MissingUpgrades.Missing::label).toList();
    }

    private static List<MissingUpgrades.Missing> steps(StatCaps caps) {
        var prices = prices(new FixedPrices()).name("WET_BOOK", "Wet Book");
        var plan = GearUpgrades.plan(List.of(ROD), prices, null, true, OptionalLong.empty(), piece -> caps);
        return plan.rows().stream().map(GearUpgrades.Row::step)
                .filter(step -> step.label().matches("\\d Wet Books|Piscary VII|Angler VI")).toList();
    }

    @Test
    void theRankingBelowNearAndOverTheCap() {
        assertEquals(SPEED_FIRST, order(null, 0), "before: speed counts whatever the player has");
        assertEquals(SPEED_FIRST, order(Map.of("fishing_speed", 200.0, "sea_creature_chance", 40.0), 300), "far below");
        var near = StatCaps.of(Map.of("fishing_speed", 299.0, "sea_creature_chance", 40.0), 300);
        assertEquals(List.of("Piscary VII", "5 Wet Books", "Angler VI"), steps(near).stream()
                .map(MissingUpgrades.Missing::label).toList(), "one point left: five books bring no more than one level");
        assertEquals(.25, steps(near).get(1).gain().orElseThrow().percent(), 1e-9);
        assertEquals(List.of("Angler VI"), order(Map.of("fishing_speed", 310.0, "sea_creature_chance", 40.0), 300), "over it");
        assertEquals(SPEED_FIRST, order(Map.of("fishing_speed", 310.0, "sea_creature_chance", 40.0), 350), "but not in the Crimson Isle");
        assertEquals(List.of("5 Wet Books", "Piscary VII"),
                order(Map.of("fishing_speed", 200.0, "sea_creature_chance", 100.0), 300), "no chance above 100%");
    }

    @Test
    void aLossOnlyCountsBelowTheCap() {
        var room = new StatCaps.Room(100, -20);
        assertEquals(0, room.counts(5), 1e-9);
        assertEquals(0, room.counts(-15), 1e-9);
        assertEquals(-10, room.counts(-30), 1e-9);
        assertEquals(3, new StatCaps.Room(100, 3).counts(5), 1e-9);
        assertEquals(-5, new StatCaps.Room(100, 3).counts(-5), 1e-9);
    }

    @Test
    void severalOfTheSameStopAtTheCapTogether() {
        var worth = UpgradeWorth.of(ROD, "FISHING ROD", StatCaps.of(Map.of("fishing_speed", 296.0), 300));
        var one = worth.stat("fishing_speed", 2.5);
        assertEquals(.625, one.percent(), 1e-9);
        assertEquals(1, worth.times(one, 2).percent(), 1e-9);
        assertEquals(List.of("Fishing Speed counts to 300"), worth.capped());
    }

    @Test
    void statsForFightingStopToo() {
        var sword = item("TEST_SWORD", "", "Damage: +100", "Strength: +100", "LEGENDARY SWORD");
        var worth = UpgradeWorth.of(sword, "SWORD", StatCaps.of(Map.of("crit_chance", 100.0, "attack_speed", 98.0, "ferocity", 20.0), 300));
        assertFalse(worth.stat("crit_chance", 10).useful());
        assertEquals(2 * 100 / 180.0, worth.stat("attack_speed", 10).percent(), 1e-9);
        assertTrue(worth.book("vicious", 0, 5).orElseThrow().useful());
        assertEquals(UpgradeWorth.of(sword, "SWORD").stat("strength", 5), worth.stat("strength", 5).stats().isEmpty()
                ? worth.stat("strength", 5) : new UpgradeWorth.Gain(worth.stat("strength", 5).percent(), worth.stat("strength", 5).shown(), "damage"));
    }

    // ---- what the player has, from the stats menu ----

    private ReplayHarness game(String island) {
        var game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        prices(game.prices()).name("WET_BOOK", "Wet Book");
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
            @Override public Optional<Vec3> bobber() { return bobber; }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + PROFILE), false));
        game.kernel().services().get(Values.class).publish(SkyblockValues.HELD_ITEM).set(ROD);
        hold(game);
        return game;
    }

    private static void hold(ReplayHarness game) {
        game.kernel().events().post(new WornSnapshot(Map.of()));
        game.kernel().events().post(new InventorySnapshot(Map.of(0, ROD)));
    }

    /** "Stats & Equipment" as recorded on 2026-12-14, with other numbers. */
    private static void stats(ReplayHarness game, String speed, String chance) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Stats & Equipment"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(24, "minecraft:fishing_rod", null, 1, GameText.of("Fishing Stats"),
                List.of(GameText.of(" \uE00C Fishing Speed " + speed), GameText.of("Sea Creature Chance " + chance + "%"),
                        GameText.of("Double Hook Chance 2.7%"), GameText.of("Click for details!"))))));
        game.accept(new Facts.MenuClosed(1));
    }

    private static String tooltip(ReplayHarness game) {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 2; i++) {
            panels.refresh();
            panels.update(new MenuContents(Optional.empty(), List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
            var canvas = new TextCanvas(200, 250);
            panels.drawList().replay(canvas);
            if (canvas.toString().contains("Hide") || i == 1) return canvas.toString();
            for (float y = 0; y < 40; y += 2) for (float x = 0; x < 150; x += 4) {
                var part = panels.partAt(x, y).flatMap(found -> found.local());
                if (part.isEmpty()) continue;
                part.get().run();
                y = 40;
                break;
            }
        }
        return "";
    }

    @Test
    void anotherPetAfterAProfileSwitchChangesTheStatsToo() {
        var game = game("backwater_bayou");
        game.kernel().events().post(PetReading.identity("Squid", 100, false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        stats(game, "280", "40");
        String read = tooltip(game);
        assertTrue(read.contains("Wet Books") && !read.contains(UpgradeAudit.UNREAD), read);
        game.kernel().events().post(PetReading.identity("Flying Fish", 100, false));
        String other = tooltip(game);
        assertTrue(other.contains(UpgradeAudit.UNREAD), other);
    }

    @Test
    void theMenuSaysWhatIsLeft() {
        var game = game("backwater_bayou");
        String unread = tooltip(game);
        assertTrue(unread.contains("Wet Books") && unread.contains(UpgradeAudit.UNREAD), unread);
        stats(game, "280", "40");
        String anywhere = tooltip(game);
        assertTrue(anywhere.contains("Wet Books"), "350 is the highest cap: " + anywhere);
        assertFalse(anywhere.contains(UpgradeAudit.UNREAD), anywhere);
        bobber = Optional.of(new Vec3(3, 62, 0));
        game.ticks(120);
        String bayou = tooltip(game);
        assertFalse(bayou.contains("Wet Books"), "the Bayou stops at 200: " + bayou);
        assertTrue(bayou.contains("Fishing Speed counts to 200") && bayou.contains("Angler"), bayou);
        game.warp("mini2B", "hub", "Apple", PROFILE);
        hold(game);
        assertFalse(tooltip(game).contains("Wet Books"), "known after a warp, and the Hub is no place to fish yet");
        game.kernel().events().post(PetReading.identity("Squid", 100, false));
        game.kernel().events().post(PetReading.identity("Wolf", 100, false));
        String other = tooltip(game);
        assertTrue(other.contains("Wet Books") && other.contains(UpgradeAudit.UNREAD), "another pet, another number: " + other);
        assertEquals(List.of(), game.errors());
    }

    @Test
    void whatPassesIsNoReasonToLeaveSomethingOut() {
        var game = game("crimson_isle");
        stats(game, "360", "40");
        assertTrue(tooltip(game).contains("Wet Books"), "a hotspot may have given 15 of it");
        stats(game, "370", "40");
        assertFalse(tooltip(game).contains("Wet Books"));
        now = Instant.parse("2026-12-31T12:40:00Z");
        stats(game, "410", "40");
        assertTrue(tooltip(game).contains("Wet Books"), "the weather up to 50 more");
        stats(game, "420", "40");
        assertFalse(tooltip(game).contains("Wet Books"));
        now = now.plusMillis(StatReading.MAX_AGE + 1);
        String old = tooltip(game);
        assertTrue(old.contains("Wet Books") && old.contains(UpgradeAudit.UNREAD), old);
    }
}
