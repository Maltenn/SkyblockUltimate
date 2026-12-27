package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaGear.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DianaGearTest {
    private ReplayHarness game;
    private Instant now = Instant.ofEpochMilli(1750000000000L);
    private Values values;
    private final List<Map<String, Object>> upgrades = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.diana_gear"))).toList());
        game = ReplayHarness.withServices(folder, () -> now, only);
        game.services().triggers().listen(UPGRADED, upgrades::add);
        warp("hub", 1);
        values = game.session().values();
        DianaHunter.remember(values);
        values.publish(DianaRates.FIND).set(300d);
        values.publish(DianaRates.TOTAL).set(30d);
        values.publish(DianaRates.TIER).set("mythic");
    }

    private void warp(String mode, int id) {
        game.warp("mini" + id + mode, mode, id == 1 ? "Apple" : "Banana",
                "00000000-0000-0000-0000-00000000000" + id);
    }

    private String draw(String cloak) {
        return draw(new Menu("equipment_and_stats", "Stats & Equipment", Optional.empty(), 54, List.of()),
                DianaGearReadTest.item(cloak, "CLOAK"));
    }

    private String draw(Menu menu, SkyblockItem... items) {
        var panels = game.services().menuPanels();
        panels.update(new MenuContents(Optional.of(menu), List.of(items)),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(180, 80);
        panels.drawList().replay(canvas);
        game.ticks(2);
        return canvas.toString();
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    @Test void baselineAndProfile() {
        draw("MYTHOS_CLOAK");
        long count = values.get(UNKNOWN).orElseThrow();
        warp("garden", 1);
        draw("GOLDEN_FLEECE");
        assertTrue(upgrades.isEmpty());
        draw("MYTHOS_CLOAK");
        draw("GOLDEN_FLEECE");
        assertEquals(1, upgrades.size());
        warp("hub", 2);
        assertTrue(values.get(UNKNOWN).orElseThrow() > count);
        draw("GOLDEN_FLEECE");
        assertEquals(1, upgrades.size());
    }

    /** Diana odds is another feature: the advice still ranks by the player's own stats. */
    @Test void ranksWithTheOddsOff(@TempDir Path other) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(other, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(Id.of("world.diana_gear"))
                        || f.id().equals(Id.of("world.diana_rates"))).toList()));
        game.kernel().settings().set(Setting.toggle("world.diana_rates.enabled", true), false);
        game.kernel().settings().set(HUD, true);
        values = game.session().values();
        warp("hub", 1);
        DianaHunter.remember(values);
        values.publish(ACTIVE).set(true);
        values.publish(DianaCreatures.GRIFFIN).set("mythic");
        values.publish(ATTR).set(new AttributeLevels(
                Map.of("SHARD_SPHINX", new AttributeLevels.Level("Tracking", 8, 1, 4, true)), true, 12));
        game.accept(new Facts.MenuOpened(1, GameText.of("Stats & Equipment"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(25, "minecraft:paper", null, 1,
                GameText.of("Miscellaneous Stats"), List.of(GameText.of(" \uE01A Magic Find 300"),
                GameText.of(" \uE077 Tracking 30"))))));
        game.accept(new Facts.MenuClosed(1));
        warp("hub", 1);
        double gain = values.get(GAIN).orElseThrow();
        assertTrue(gain > 0 && gain < 100, "worked out from 300 and 30: " + gain);
        assertTrue(values.get(CARD).isEmpty(), "no spade in hand");
        values.publish(SkyblockValues.HELD_ITEM).set(DianaGearReadTest.item("ANCESTRAL_SPADE", "SPADE"));
        assertTrue(values.get(CARD).isPresent(), "nor does it wait for Griffin check");
        assertTrue(values.get(DianaRates.TIER).isEmpty());
        assertTrue(values.get(DianaRates.CARD).isEmpty());

        game.kernel().settings().set(Setting.toggle("world.diana_rates.enabled", true), true);
        game.kernel().features().refresh();
        assertEquals(gain, values.get(GAIN).orElseThrow());
        assertEquals(300d, values.get(DianaRates.FIND).orElseThrow(), "kept for the odds");
    }

    @Test void activationAndPartialLevels() {
        var active = values.publish(ACTIVE);
        active.set(true);
        values.publish(DianaCreatures.SPADE).set(true);
        assertTrue(draw("MYTHOS_CLOAK").contains("Diana gear"));
        long missing = values.get(UNKNOWN).orElseThrow();
        var levels = values.publish(ATTR);
        var map = Map.of("SHARD_SPHINX", new AttributeLevels.Level("Tracking", 8, 1, 4, true));
        levels.set(new AttributeLevels(map, false, 12));
        assertEquals(missing, values.get(UNKNOWN).orElseThrow());
        assertTrue(values.get(NEXT).isPresent());
        assertTrue(values.get(CARD).isEmpty());
        game.kernel().settings().set(HUD, true);
        assertTrue(values.get(CARD).isPresent());
        levels.set(new AttributeLevels(map, true, 14));
        assertEquals(missing - 1, values.get(UNKNOWN).orElseThrow());
        active.set(false);
        assertTrue(values.get(CARD).isEmpty());
        assertFalse(draw("GOLDEN_FLEECE").contains("Diana gear"));
        levels.clear();
        assertTrue(values.get(NEXT).isEmpty());
    }

    private final Map<String, ValuePublisher<String>> worn = new HashMap<>();

    private void wear(String slot, String name) {
        worn.computeIfAbsent(slot, s -> values.publish(ValueKey.of("items.equipment_" + s, String.class))).set(name);
    }

    private static SkyblockItem griffin(Rarity tier) {
        return new SkyblockItem("PET", Optional.empty(), "Griffin", List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.of(new PetInfo("GRIFFIN",
                tier, OptionalInt.of(100), 0, Optional.empty(), Optional.empty())), Map.of());
    }

    @Test void equipmentKnownBeforeTheProfileCounts() {
        for (String slot : List.of("necklace", "cloak", "belt", "gloves")) wear(slot, "Empty");
        long unknown = values.get(UNKNOWN).orElseThrow();
        warp("hub", 2);
        assertEquals(unknown, values.get(UNKNOWN).orElseThrow());
    }

    @Test void gearInTheRiftReplacesNothing() {
        draw("MYTHOS_CLOAK");
        long unknown = values.get(UNKNOWN).orElseThrow();
        warp("rift", 1);
        wear("cloak", "Rift Cloak");
        draw("RIFT_CLOAK");
        wear("cloak", "MYTHOS_CLOAK");
        warp("hub", 1);
        assertEquals(unknown, values.get(UNKNOWN).orElseThrow());
        draw("GOLDEN_FLEECE");
        draw("MYTHOS_CLOAK");
        assertEquals(unknown, values.get(UNKNOWN).orElseThrow());
    }

    @Test void noHelmetIsReadFromTheMenu() {
        long unknown = values.get(UNKNOWN).orElseThrow();
        var close = new MenuItem(49, "minecraft:barrier", Optional.empty(), 1, "Close", List.of());
        draw(new Menu("equipment_and_stats", "Stats & Equipment", Optional.empty(), 54, List.of(close)));
        assertEquals(unknown - 4, values.get(UNKNOWN).orElseThrow());
        assertEquals("Crown of Greed", values.get(NEXT).orElseThrow());
    }

    @Test void nameBeforeTheItemStillCountsAsAnUpgrade() {
        draw("MYTHOS_CLOAK");
        wear("cloak", "GOLDEN_FLEECE");
        draw("GOLDEN_FLEECE");
        assertEquals(1, upgrades.size());
    }

    @Test void owningBothGriffinsIsNoUpgrade() {
        var pets = new Menu("pets", "Pets", Optional.empty(), 54, List.of());
        draw(pets, griffin(Rarity.LEGENDARY), griffin(Rarity.MYTHIC));
        assertTrue(upgrades.isEmpty());
        warp("garden", 1);
        assertTrue(upgrades.isEmpty());
    }

    @Test void anOldSightingInStorageDoesNotMakeThePanelStale() {
        values.publish(ACTIVE).set(true);
        draw(new Menu("storage", "Ender Chest (1/9)", Optional.empty(), 54, List.of()),
                DianaGearReadTest.item("GOLDEN_FLEECE", "CLOAK"));
        now = now.plusSeconds(80 * 3600);
        for (String slot : List.of("necklace", "cloak", "belt", "gloves")) wear(slot, "Empty");
        values.publish(SkyblockValues.HELD_ITEM).set(DianaGearReadTest.item("DAEDALUS_AXE", ""));
        values.publish(ATTR).set(new AttributeLevels(Map.of(), true, now.toEpochMilli()));
        draw(new Menu("pets", "Pets", Optional.empty(), 54, List.of()), griffin(Rarity.MYTHIC));
        var close = new MenuItem(49, "minecraft:barrier", Optional.empty(), 1, "Close", List.of());
        var menu = new Menu("equipment_and_stats", "Stats & Equipment", Optional.empty(), 54, List.of(close));
        draw(menu);
        assertEquals(0, values.get(UNKNOWN).orElseThrow());
        game.ticks(20); // open panels are built again once a second
        String panel = draw(menu);
        assertTrue(panel.contains("just now"), panel);
        now = now.plusSeconds(80 * 3600);
        game.kernel().settings().set(MAX, 1L); // any change that rebuilds the panel
        game.ticks(20);
        panel = draw(menu);
        assertTrue(panel.contains("80h ago · old"), panel);
    }

    private void carry(SkyblockItem item) {
        game.kernel().events().post(new InventorySnapshot(Map.of(3, item)));
    }

    private static Menu hovering(String name, String... lore) {
        return new Menu("storage", "Chest", Optional.empty(), 27,
                List.of(new MenuItem(0, "minecraft:stone", Optional.empty(), 1, name, List.of(lore))));
    }

    private String hoverCard(String name, String... lore) {
        var menu = hovering(name, lore);
        var panels = game.services().menuPanels();
        panels.refresh();
        panels.hover(menu, menu.items().getFirst(), false, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(180, 80);
        panels.hoverDrawList().replay(canvas);
        return canvas.toString();
    }

    @Test void aCarriedItemIsReadAgainWhenItChanges() {
        values.publish(ACTIVE).set(true);
        carry(DianaGearReadTest.item("MYTHOS_CLOAK", "CLOAK", "Magic Find: +2"));
        assertTrue(hoverCard("MYTHOS_CLOAK").contains("+2"));
        carry(DianaGearReadTest.item("MYTHOS_CLOAK", "CLOAK", "Magic Find: +2"));
        assertTrue(hoverCard("MYTHOS_CLOAK").contains("+2"));
        carry(DianaGearReadTest.item("MYTHOS_CLOAK", "CLOAK", "Magic Find: +7"));
        assertTrue(hoverCard("MYTHOS_CLOAK").contains("+7"));
        carry(DianaGearReadTest.item("DIRT", ""));
        assertFalse(hoverCard("MYTHOS_CLOAK").contains("+7"));
        // The item from before comes back to the same slot.
        carry(DianaGearReadTest.item("MYTHOS_CLOAK", "CLOAK", "Magic Find: +7"));
        assertTrue(hoverCard("MYTHOS_CLOAK").contains("+7"));
        warp("hub", 2);
        assertFalse(hoverCard("MYTHOS_CLOAK").contains("+7"));
    }

    @Test void cardsBuiltLateShowTheLatestValues() {
        values.publish(ACTIVE).set(true);
        carry(DianaGearReadTest.item("MYTHOS_CLOAK", "CLOAK", "Magic Find: +2"));
        var power = values.publish(ValueKey.of("accessory.magical_power", Long.class));
        power.set(900L);
        assertTrue(hoverCard("MYTHOS_CLOAK").contains("900"));
        power.set(950L);
        assertTrue(hoverCard("MYTHOS_CLOAK").contains("950"));
    }

    private static SkyblockItem blade(Map<String, Integer> enchantments) {
        return new SkyblockItem("DAEDALUS_AXE", Optional.empty(), "Daedalus Blade", List.of(), 1, Optional.empty(), "SWORD",
                false, Optional.empty(), 0, 0, false, enchantments, Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test void theBladeSaysWhichEnchantmentsAreLeft() {
        values.publish(ACTIVE).set(true);
        assertFalse(draw("MYTHOS_CLOAK").contains("Blade:"));
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(blade(Map.of("looting_new", 5, "sharpness", 6, "critical", 7, "giant_killer", 7, "first_strike", 5,
                "ultimate_chimera", 1, "luck", 6)));
        String card = hoverCard("Daedalus Blade");
        for (String line : List.of("Looting", "5 to 7", "Sharpness", "6 to 7", "Chimera", "1 to 5", "Execute or Prosecute", "missing"))
            assertTrue(card.contains(line), line + "\n" + card);
        for (String line : List.of("Critical", "Smite", "Titan", "Luck"))
            assertFalse(card.contains(line), line + "\n" + card);
        game.ticks(20);
        assertTrue(draw("MYTHOS_CLOAK").contains("Blade: 4 enchantments"));
        held.set(DianaGearReadTest.item("DIRT", ""));
        warp("garden", 1);
        assertTrue(hoverCard("Daedalus Blade").contains("5 to 7"), "kept across a warp");
        warp("hub", 2);
        assertFalse(hoverCard("Daedalus Blade").contains("5 to 7"), "another profile");
    }

    /** SBO AchievementManager.kt and Skyblocker ItemUtilsTest.java: the names an item really has. */
    @Test void theNamesOnTheItemAreNotTheOnesOnTheScreen() {
        values.publish(ACTIVE).set(true);
        var held = values.publish(SkyblockValues.HELD_ITEM);
        for (String looting : List.of("looting_new:7", "looting:5")) {
            held.set(blade(Map.of(looting.split(":")[0], Integer.parseInt(looting.split(":")[1]), "PROSECUTE", 6, "sharpness", 7)));
            String card = hoverCard("Daedalus Blade");
            assertTrue(card.contains("Critical"), card);
            assertTrue(card.contains("Looting 7") && !card.matches("(?s).*Looting\\W+missing.*"), looting + "\n" + card);
            assertFalse(card.contains("Prosecute"), looting + "\n" + card);
            assertNotEquals("Looting VII", values.get(NEXT).orElse(""), looting);
        }
        held.set(blade(Map.of("looting_new", 5, "PROSECUTE", 5, "critical", 7, "titan_killer", 7, "triple_strike", 5)));
        assertTrue(hoverCard("Daedalus Blade").contains("5 to 7"));
        warp("garden", 1);
        String card = hoverCard("Daedalus Blade");
        assertTrue(card.contains("5 to 7") && card.contains("5 to 6"), card);
    }

    @Test void aFavouriteGriffinIsARuleToo() {
        values.publish(ACTIVE).set(true);
        var lore = List.of("Autopet Rule #1", "", "When:", "You dig a Griffin Burrow.", "", "Equip: ⭐ [Lvl 100] Griffin",
                "Held Item: Four-Eyed Fish");
        String panel = rules(new MenuItem(1, "minecraft:paper", Optional.empty(), 1, "Rule", lore),
                rule(2, "You kill a \uE07E Mythological Mob.", "Griffin", "Four-Eyed Fish", true));
        assertTrue(panel.contains("Pet rules") && !panel.contains("Missing"), panel);
    }

    @Test void aFinishedBladeSaysNothing() {
        values.publish(ACTIVE).set(true);
        var all = new HashMap<String, Integer>();
        DianaBlade.ALL.forEach(e -> all.put(e.id(), e.top()));
        assertEquals(11, all.size());
        assertTrue(all.keySet().containsAll(Set.of("looting", "ultimate_chimera", "triple_strike", "prosecute")));
        values.publish(SkyblockValues.HELD_ITEM).set(blade(all));
        assertFalse(draw("MYTHOS_CLOAK").contains("Blade:"));
        assertFalse(hoverCard("Daedalus Blade").contains("Enchantments"));
    }

    private static MenuItem rule(int slot, String when, String pet, String held, boolean on) {
        var lore = new ArrayList<>(List.of("Autopet Rule #" + slot, "", "When:", when, "", "Equip: [Lvl 100] " + pet));
        if (!held.isEmpty()) lore.add("Held Item: " + held);
        if (!on) lore.add("RULE IS DISABLED");
        return new MenuItem(slot, "minecraft:paper", Optional.empty(), 1, "Rule", lore);
    }

    private String rules(MenuItem... rules) {
        var menu = new Menu("unknown", "Autopet Rules", Optional.empty(), 54, List.of(rules));
        draw(menu);
        game.ticks(20);
        return draw(menu);
    }

    @Test void petRulesAreComparedWithTheMenu() {
        String burrow = "You dig a Griffin Burrow.", kill = "You kill a \uE07E Mythological Mob.";
        assertFalse(rules(rule(1, burrow, "Griffin", "Four-Eyed Fish", true)).contains("Pet rules"), "outside the ritual");
        values.publish(ACTIVE).set(true);
        String panel = rules(rule(1, burrow, "Griffin", "Four-Eyed Fish", true));
        assertTrue(panel.contains("Digging a burrow") && panel.contains("Set"), panel);
        assertFalse(panel.contains("Missing"), "one rule can be the page that edits it\n" + panel);
        panel = rules(rule(1, burrow, "Griffin", "Four-Eyed Fish", false), rule(2, kill, "Griffin", "Minos Relic", true));
        assertTrue(panel.contains("Off") && panel.contains("Missing") && panel.contains("+5 Magic Find (~+1."), panel);
        warp("garden", 1);
        game.ticks(20);
        assertTrue(draw("MYTHOS_CLOAK").contains("Autopet: no Griffin rule for digging a burrow, mythological kill"));
        panel = rules(rule(1, burrow, "Griffin", "Four-Eyed Fish", true), rule(2, kill, "Griffin", "Four-Eyed Fish", true));
        assertFalse(panel.contains("Missing") || panel.contains("Off"), panel);
        game.ticks(20);
        assertFalse(draw("MYTHOS_CLOAK").contains("Autopet"));
    }

    @Test void damagedNotesAreReadAgain() {
        var tracker = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(Id.of("world.diana_gear"));
        tracker.setLabel("blade1", "looting:x,:,sharpness");
        tracker.setLabel("rules1", "BURROW:maybe,nothing");
        assertTrue(DianaPetRules.load(tracker).hint().isEmpty());
        assertEquals(7, DianaBlade.load(tracker).steps(true, id -> Optional.empty()).size());
    }

    @Test void wornArmorSaysWhatIsLeft() {
        assertEquals(8, DianaArmor.GOALS.size());
        values.publish(ACTIVE).set(true);
        values.publish(SkyblockValues.ARMOR_BOOTS).set(new SkyblockItem("MYTHOS_BOOTS", Optional.empty(), "Mythos Boots",
                List.of(), 1, Optional.empty(), "BOOTS", false, Optional.of("fierce"), 0, 0, false,
                Map.of("ultimate_wisdom", 5, "growth", 6, "protection", 7, "rejuvenate", 5, "strong_vitality", 10,
                        "depth_strider", 3, "feather_falling", 10), Map.of(), List.of(), Optional.empty(), Map.of()));
        String card = hoverCard("Mythos Boots");
        for (String line : List.of("Growth", "6 to 7", "Sugar Rush", "missing", "Reforge", "Ancient", "Not recombobulated"))
            assertTrue(card.contains(line), line + "\n" + card);
        assertFalse(card.contains("Protection"), card);
    }

    @Test void aSecondGriffinForCombat() {
        values.publish(ACTIVE).set(true);
        var burrow = rule(1, "You dig a Griffin Burrow.", "Griffin", "Four-Eyed Fish", true);
        var kill = rule(2, "You kill a Mythological Mob.", "Griffin", "Four-Eyed Fish", true);
        assertTrue(rules(burrow, kill).contains("Hephaestus Relic"));
        String panel = rules(burrow, kill, rule(3, "You enter combat.", "Griffin", "Hephaestus Relic", true));
        assertTrue(panel.contains("Entering combat"), panel);
        assertFalse(panel.contains("Hephaestus"), panel);
        assertFalse(draw("MYTHOS_CLOAK").contains("Autopet"));
    }

    private static MenuItem source(int slot, String name, String... lore) {
        return new MenuItem(slot, "minecraft:paper", Optional.empty(), 1, name, List.of(lore));
    }

    private static final MenuItem BACK = source(48, "Go Back", "To Stats");

    private String page(String title, MenuItem... items) {
        var menu = new Menu("unknown", title, Optional.empty(), 54, List.of(items));
        game.kernel().events().post(new MenuChanged(Optional.of(menu), Optional.empty()));
        game.ticks(20);
        return draw(menu);
    }

    private void close() {
        game.kernel().events().post(new MenuChanged(Optional.empty(), Optional.empty()));
    }

    private static final String FIND_PAGE = "Magic Find ➜ Flat Bonuses";

    @Test void thePageOfAStatSaysWhatIsStillMissing() {
        values.publish(ACTIVE).set(true);
        assertTrue(draw("MYTHOS_CLOAK").contains("Other sources: open Magic Find"));
        String panel = page(FIND_PAGE, source(10, "Combat Skill", "Skill", "Value: +19\uE01A"),
                source(11, "Magic Find", "Attribute", "Value: +5\uE01A"),
                source(12, "Magic Find", "Community Shop", "Value: +4\uE01A"),
                source(13, "Pulse Artifact", "Accessory Bag", "Value: +1\uE01A"),
                source(14, "Four-leaf Clover", "Accessory Bag", "Value: +4\uE01A"),
                source(15, "Divine Gift", "Consumable", "Value: +5\uE01A"), BACK);
        for (String line : List.of("Still missing", "Combat Skill", "+1 · Combat 60", "Pet Score", "+13", "Community Shop",
                "Pulse Ring", "+1 · upgrade it", "Anguish Artifact", "+1.5", "Diana's Favor? Open Tasks"))
            assertTrue(panel.contains(line), line + "\n" + panel);
        assertFalse(panel.contains("Clover") || panel.contains("Divine Gift"), panel);
        assertTrue(panel.indexOf("Pet Score") < panel.indexOf("Anguish"), panel);

        // The perk page answers the last question, and all of it is kept across a warp.
        page("Tasks ➜ Event", source(20, "Perk Shop", " ✔ Diana's Favor (1/3)", " ✖ Elusive Hunter (0/2)"), BACK);
        warp("garden", 1);
        var menu = new Menu("unknown", FIND_PAGE, Optional.empty(), 54, List.of(BACK));
        game.ticks(20);
        panel = draw(menu);
        assertTrue(panel.contains("Diana's Favor") && panel.contains("+2 · Carnival perk"), panel);
        page("Tracking ➜ Flat Bonuses", source(10, "Brain Food", "Consumable", "Value: +5\uE077"),
                source(11, "Voidgloom Seraph", "Slayer", "Value: +5\uE077"),
                source(12, "Beastslayer's Codex", "Accessory Bag", "Value: +2\uE077"), BACK);
        close();
        game.ticks(20);
        panel = draw("MYTHOS_CLOAK");
        assertTrue(panel.contains("Not from gear: +22.5 Magic Find, +6.5 Tracking left"), panel);

        game.kernel().settings().set(SOURCES, false);
        game.ticks(20);
        assertFalse(draw(menu).contains("Still missing"));
        game.kernel().settings().set(SOURCES, true);
        warp("hub", 2);
        game.ticks(20);
        assertFalse(draw(menu).contains("Still missing"), "another profile");
    }

    @Test void magicFindIsAnsweredOnAnyDay() {
        game.prices().lowestBin("FOUR_LEAF_CLOVER", 8e6).lowestBin("NECRONS_LADDER", 1e6);
        var skill = source(10, "Combat Skill", "Skill", "Value: +19\uE01A");
        String panel = page(FIND_PAGE, skill, BACK);
        assertTrue(panel.contains("Still missing") && panel.contains("Pet Score"), panel);
        assertTrue(panel.indexOf("Necron's Ladder") < panel.indexOf("Four-leaf Clover"), panel);
        assertTrue(panel.indexOf("Four-leaf Clover") < panel.indexOf("Pet Score"), panel);
        assertTrue(panel.contains("+5 · free · Elizabeth"), panel);
        assertTrue(panel.indexOf("Community Shop") < panel.indexOf("Necron's Ladder"), "what costs nothing comes first: " + panel);
        assertEquals(List.of("COMMUNITY_SHOP"), DianaSources.ALL.stream().filter(DianaSources.Source::free)
                .map(DianaSources.Source::id).toList());
        assertFalse(panel.contains("Diana's Favor"), "her perk only counts with her");
        assertFalse(page("Tracking ➜ Flat Bonuses", source(10, "Brain Food", "Consumable", "Value: +5\uE077"), BACK)
                .contains("Still missing"));
        assertFalse(draw("MYTHOS_CLOAK").contains("Diana"), "no gear advice without her");
        warp("garden", 1);
        assertTrue(page(FIND_PAGE, skill, BACK).contains("Still missing"));
        game.kernel().settings().set(SOURCES, false);
        assertFalse(page(FIND_PAGE, skill, BACK).contains("Still missing"));
        game.kernel().settings().set(SOURCES, true);
        warp("rift", 1);
        assertFalse(page(FIND_PAGE, skill, BACK).contains("Still missing"));
    }

    @Test void onlyACompletePageCallsAnythingMissing() {
        values.publish(ACTIVE).set(true);
        var skill = source(10, "Combat Skill", "Skill", "Value: +20\uE01A");
        assertFalse(page(FIND_PAGE, skill).contains("Still missing"), "the last row has not arrived");
        assertFalse(page(FIND_PAGE, source(10, "Skills", " +20\uE01A Combat Skill", "And 6 more..."), BACK)
                .contains("Still missing"), "a shortened list");
        assertFalse(page("(1/2) " + FIND_PAGE, skill, BACK).contains("Still missing"), "half of the pages");
        close();
        assertFalse(page("(2/2) " + FIND_PAGE, source(10, "Pet Score Bonus", "Innate", "Value: +13\uE01A"), BACK)
                .contains("Still missing"), "the first page is of an earlier visit");
        String panel = page("(1/2) " + FIND_PAGE, skill, BACK);
        assertTrue(panel.contains("Divine Gift") && !panel.contains("Combat") && !panel.contains("Pet Score"), panel);
        // Sorted by category: the same names, the other way round.
        close();
        panel = page(FIND_PAGE, source(10, "Community Shop", "Adds up to: +5\uE01A", " +5\uE01A Magic Find"),
                source(11, "Attribute", " +5\uE01A Magic Find"), BACK);
        assertTrue(panel.contains("Combat Skill") && !panel.contains("Community Shop") && !panel.contains("Attribute"), panel);
        // Level 2 of the attribute: the page names it and the shard, and the free upgrade says so.
        close();
        panel = page(FIND_PAGE, source(10, "Magic Find", "Attribute", "Value: +1\uE01A"), BACK);
        assertTrue(panel.contains("+4 · Cinderbat Shard"), panel);
        assertTrue(panel.contains("+5 · free · Elizabeth"), panel);
        game.kernel().settings().set(HIDE, "combat_skill");
        game.ticks(20);
        assertFalse(draw(new Menu("unknown", FIND_PAGE, Optional.empty(), 54, List.of(BACK))).contains("Combat Skill"));
    }

    @Test void theRiftHasItsOwnStats() {
        values.publish(ACTIVE).set(true);
        page(FIND_PAGE, source(10, "Combat Skill", "Skill", "Value: +20\uE01A"), BACK);
        close();
        warp("rift", 1);
        page(FIND_PAGE, source(10, "Rift Charm", "Accessory Bag", "Value: +1\uE01A"),
                source(11, "Combat Skill", "Skill", "Value: +2\uE01A"), BACK);
        page("Tasks ➜ Event", source(20, "Perk Shop", " ✔ Diana's Favor (1/3)"), BACK);
        close();
        var book = DianaGearBook.load(game.kernel().services()
                .get(io.github.maltenn.skyblockultimate.api.track.Trackers.class).tracker(Id.of("world.diana_gear")));
        assertEquals(20, book.source("Magic Find", "Combat Skill"));
        assertNull(book.source("Magic Find", "Rift Charm"));
        assertNotNull(book.get("flat/perk/Diana's Favor"), "perks are the same everywhere");
        warp("hub", 1);
        game.ticks(20);
        String panel = draw(new Menu("unknown", FIND_PAGE, Optional.empty(), 54, List.of(BACK)));
        assertTrue(panel.contains("Pet Score") && !panel.contains("Combat Skill"), panel);
    }

    @Test void damagedSourcesAreReadAgain() {
        var tracker = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(Id.of("world.diana_gear"));
        tracker.setLabel("sources1", "Magic Find/COMBAT_SKILL:x,:,nothing,Tracking/OLD:3,Magic Find/PET_SCORE:NaN");
        var sources = DianaSources.load(tracker);
        assertFalse(sources.known("Magic Find") || sources.known("Tracking"));
        assertEquals(18, DianaSources.ALL.size());
        assertTrue(DianaSources.ALL.stream().noneMatch(s -> s.how().contains("Bits")), "the Community Shop upgrade is free");
        for (String table : List.of("diana_gear", "diana_rates", "diana_sources"))
            assertNotNull(DianaSources.class.getResource("/data/world/" + table + ".LICENSE.txt"), table);
        for (var source : DianaSources.ALL) if (source.perk()) assertTrue(DianaGearTable.DATA.containsKey(source.id()));
    }

    @Test void armorIsReadAsItIsWornAndForgottenWhenTakenOff() {
        values.publish(ACTIVE).set(true);
        values.publish(DianaCreatures.SPADE).set(true);
        var helmet = values.publish(SkyblockValues.ARMOR_HELMET);
        long before = values.get(UNKNOWN).orElseThrow();
        helmet.set(DianaGearReadTest.item("MYTHOS_HELMET", "HELMET", "Magic Find: +4"));
        assertTrue(values.get(UNKNOWN).orElseThrow() < before);
        assertTrue(hoverCard("MYTHOS_HELMET").contains("+4"), hoverCard("MYTHOS_HELMET"));
        helmet.clear();
        assertEquals(before, values.get(UNKNOWN).orElseThrow());
        assertEquals("", hoverCard("MYTHOS_HELMET").strip());
    }

    @Test void theStatsMenuExplainsItsOwnLines() {
        values.publish(ACTIVE).set(true);
        values.publish(DianaCreatures.SPADE).set(true);
        var skills = new MenuItem(10, "minecraft:paper", Optional.empty(), 1, "Skills", List.of(" +19\uE01A Combat Skill"));
        var tasks = new MenuItem(11, "minecraft:paper", Optional.empty(), 1, "Tasks", List.of("✔ Diana's Favor (3/3)"));
        game.accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.MenuOpened(1,
                io.github.maltenn.skyblockultimate.domain.fact.GameText.of("Magic Find ➜ Flat Bonuses"), 54));
        game.accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.MenuContents(1,
                java.util.stream.Stream.of(skills, tasks).map(i -> new io.github.maltenn.skyblockultimate.domain.fact.SlotItem(
                        i.slot(), i.itemId(), null, 1, io.github.maltenn.skyblockultimate.domain.fact.GameText.of(i.name()),
                        i.lore().stream().map(io.github.maltenn.skyblockultimate.domain.fact.GameText::of).toList())).toList()));
        String favor = hoverCard("Tasks", "✔ Diana's Favor (3/3)");
        assertTrue(favor.contains("Diana's Favor 3") && favor.contains("Magic Find") && !favor.contains("SBO"), favor);
        assertEquals("", hoverCard("Tasks", "✖ Elusive Hunter (0/2)").strip());
        String skill = hoverCard("Magic Find/Combat Skill");
        assertTrue(skill.contains("Flat Bonuses") && skill.contains("+19"), skill);
    }
}
