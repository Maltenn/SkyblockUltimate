package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static io.github.maltenn.skyblockultimate.features.everyday.MagicalPower.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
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

class MagicalPowerTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private int window;
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> payloads = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("accessory.")) events.add(id.value());
            if (id.value().startsWith("accessory.")) payloads.add(fields);
        });
        profile("Apple", 1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private SlotItem button(int slot, String name, String... lines) {
        return new SlotItem(slot, "minecraft:diamond", null, 1, GameText.of(name),
                List.of(lines).stream().map(GameText::of).toList());
    }

    private void menu(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(++window, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(window, List.of(items)));
    }


    private void bag(String... lines) {
        menu("Your Bags", button(37, "Accessory Bag", lines));
    }

    private long fired(String key) {
        return events.stream().filter(("accessory." + key)::equals).count();
    }

    @Test
    void wordingAndMissingLines() {
        for (var pattern : MagicalPowerPatterns.ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        assertEquals(Element.EMPTY, content(values));
        bag(" Accessory Power: 1,263 ", "Selected Power: Bloody");
        assertEquals(1263L, values.get(MP).orElseThrow());
        assertEquals("Bloody", values.get(POWER).orElseThrow());
        assertEquals(7L, values.get(NEXT).orElseThrow());
        assertEquals(PowerMath.multiplier(1263), values.get(MULTIPLIER).orElseThrow());
        assertTrue(events.isEmpty());
        bag("Accessory Power: 419");
        bag("Click to open!");
        assertEquals(419L, values.get(MP).orElseThrow());
        bag("Requires 250 Redstone Collection!");
        assertEquals(0L, values.get(MP).orElseThrow());
        assertTrue(values.get(POWER).isEmpty());
    }

    @Test
    void maxwellByNameAndChat() {
        menu("(1/2) Accessory Bag Thaumaturgy",
                button(51, "Accessories Breakdown", "Total: 1,263 Accessory Power"),
                button(9, "Strange New Power", "Lore", "Power is selected!"),
                button(1, "Other", "Power is selected!", "More lore"),
                button(28, "Stats Tuning", "Your Tuning Points: 126", "", "Unassigned Points: 3!!"));
        assertEquals(1263L, values.get(MP).orElseThrow());
        assertEquals(126L, values.get(POINTS).orElseThrow());
        assertEquals("Strange New Power", values.get(POWER).orElseThrow());
        assertEquals(3L, values.get(UNASSIGNED).orElseThrow());
        assertEquals(Ui.card(Ui.header("Accessory Power", Ui.value("1,263")), List.of(
                Ui.row("Unassigned", "3 points", Tone.WARNING),
                Ui.row("Power", String.format(java.util.Locale.US, "Strange New Power · ×%.1f stats", PowerMath.multiplier(1263))),
                Ui.row("To next point", "7 AP"))), content(values));
        chat("You selected the Bloody power for your Accessory Bag!");
        assertEquals("Bloody", values.get(POWER).orElseThrow());
        chat("Your selected power was set to Another Name!");
        assertEquals("Another Name", values.get(POWER).orElseThrow());
        assertEquals(2, fired("power_changed"));
        assertEquals(Map.of("previous", "Bloody", "name", "Another Name"), payloads.getLast());
    }

    @Test
    void exactEstimatedAndAutoAssigned() {
        bag("Magical Power: 549");
        var strength = button(11, "❁ Strength", "Stat has: 34 points");
        var crit = button(2, "☠ Crit Damage", "Stat has: 20 points");
        menu("Stats Tuning", crit, strength, button(16, "Stats Tuning", "Unassigned Points: 0"));
        assertEquals("34 Strength, 20 Crit Damage", values.get(TUNING).orElseThrow());
        assertTrue(values.get(EXACT).orElseThrow());
        assertEquals(0L, values.get(UNASSIGNED).orElseThrow());
        bag("Accessory Power: 551");
        assertEquals(1L, values.get(UNASSIGNED).orElseThrow());
        assertEquals(false, values.get(EXACT).orElseThrow());
        assertEquals(1, fired("magical_power_changed"));
        assertTrue(payloads.contains(Map.of("previous", 549L, "current", 551L, "delta", 2L)));
        assertEquals(1, fired("tuning_point_gained"));
        assertTrue(payloads.contains(Map.of("points", 1L, "unassigned", 1L)));
        chat("Your Tuning Points were auto-assigned as convenience!");
        assertTrue(values.get(STALE).orElseThrow());
        assertTrue(values.get(UNASSIGNED).isEmpty());
        menu("Stats Tuning", strength, crit);
        assertEquals(false, values.get(STALE).orElseThrow());
        assertEquals(1L, values.get(UNASSIGNED).orElseThrow());
        assertEquals(1, fired("tuning_unassigned"));
        assertEquals(List.of("title 1 tuning point to spend · extra stats at Maxwell", "sound BELL"), game.alerts());
    }

    @Test
    void dungeonAndOldReadings() {
        bag("Magical Power: 0");
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "dungeon", null));
        bag("Magical Power: 900");
        assertEquals(0L, values.get(MP).orElseThrow());
        now = now.plusSeconds(8 * 86400);
        game.ticks(20);
        assertEquals(192.0, values.get(AGE).orElseThrow());
        assertEquals(Ui.card(Ui.header("Accessory Power", Ui.value("~0")), List.of(
                Ui.row("Power", "None · ×0.0 stats"), Ui.hint("Open Your Bags to refresh"))), content(values));
        game.kernel().settings().set(STALE_DAYS, 0L);
        assertEquals(Ui.card(Ui.header("Accessory Power", Ui.value("0")), List.of(
                Ui.row("Power", "None · ×0.0 stats"), Ui.row("To next point", "10 AP"))), content(values));
    }

    @Test
    void restartAndDelayedIdentity() {
        bag("Magical Power: 100", "Selected Power: Bloody");
        menu("Stats Tuning", button(11, "Strength", "Stat has: 1 point"));
        profile("Banana", 2);
        assertTrue(values.get(MP).isEmpty());
        assertTrue(values.get(TUNING).isEmpty());
        profile("Apple", 1);
        assertEquals(1, fired("tuning_unassigned"));
        chat("You are playing on profile: Banana");
        bag("Accessory Power: 42");
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        game.services().flush();
        healthy();
        start();
        assertEquals(100L, values.get(MP).orElseThrow());
        assertEquals("Bloody", values.get(POWER).orElseThrow());
        assertEquals("1 Strength", values.get(TUNING).orElseThrow());
        assertEquals(9L, values.get(UNASSIGNED).orElseThrow());
        bag("Magical Power: 110");
        assertEquals(0, fired("magical_power_changed"));
        profile("Banana", 2);
        assertEquals(42L, values.get(MP).orElseThrow());
        assertEquals(0, fired("magical_power_changed"));
    }

    @Test
    void damagedSplitCannotProduceAnEstimate() {
        bag("Magical Power: 100");
        var tracker = game.services().trackers().tracker(
                io.github.maltenn.skyblockultimate.api.Id.of("everyday.magical_power"));
        tracker.setLabel("tuning", "strength=1,crit_damage=broken");
        profile("Banana", 2);
        profile("Apple", 1);
        assertTrue(values.get(TUNING).isEmpty());
        assertTrue(values.get(UNASSIGNED).isEmpty());
        assertTrue(values.get(EXACT).isEmpty());
    }

    @Test
    void mutedWarningKeepsTriggerAndCompactSplit() {
        game.kernel().settings().set(UNASSIGNED_ALERT, false);
        bag("Magical Power: 630", "Selected Power: Bloody");
        menu("Stats Tuning", button(1, "Crit Chance", "Stat has: 7 points"),
                button(2, "Strength", "Stat has: 34 points"), button(3, "Health", "Stat has: 1 point"),
                button(4, "Crit Damage", "Stat has: 20 points"), button(5, "Stats Tuning", "Unassigned Points: 1!"));
        assertEquals(1, fired("tuning_unassigned"));
        assertTrue(game.alerts().isEmpty());
        assertEquals(Ui.card(Ui.header("Accessory Power", Ui.value("630")), List.of(
                Ui.row("Unassigned", "1 point", Tone.WARNING),
                Ui.row("Power", String.format(java.util.Locale.US, "Bloody · ×%.1f stats", PowerMath.multiplier(630))),
                Ui.row("Tuning", "34 Str · 20 CD · 7 CC"), Ui.row("To next point", "10 AP"))), content(values));
    }

    private List<String> tooltip(String id, String lore, int upgrades) {
        var item = ItemReader.read(Map.of("id", id, "rarity_upgrades", upgrades), "Example", List.of(lore), 1)
                .orElseThrow();
        return game.services().tooltips().lines(item).stream().map(line -> line.text()).toList();
    }

    @Test
    void accessoriesOnly() {
        assertEquals(List.of("+16 Accessory Power · +6 if recombobulated"), tooltip("A", "LEGENDARY ACCESSORY", 0));
        assertEquals(List.of("+22 Accessory Power"), tooltip("A", "MYTHIC ACCESSORY", 1));
        assertEquals(List.of("+32 Accessory Power · +12 if recombobulated"), tooltip("HEGEMONY_ARTIFACT", "LEGENDARY ACCESSORY", 0));
        assertEquals(List.of("+8 Accessory Power · +4 if recombobulated"), tooltip("RIFT_PRISM", "RARE ACCESSORY", 0));
        assertTrue(tooltip("A", "SPECIAL ACCESSORY", 0).isEmpty(), "Special gives none since 0.27.3");
        assertEquals(List.of("+8 Accessory Power · +4 if recombobulated"), tooltip("HAT", "RARE HATCESSORY", 0));
        assertTrue(tooltip("B", "LEGENDARY SWORD", 0).isEmpty());
        game.kernel().settings().set(TOOLTIP, false);
        assertTrue(tooltip("A", "LEGENDARY ACCESSORY", 0).isEmpty());
    }

    @Test
    void contactsCountForThePhoneCase() {
        assertEquals(List.of("+8 Accessory Power · +4 if recombobulated · open your Abiphone to add contacts"),
                tooltip("ABICASE", "RARE ACCESSORY", 0));
        menu("Abiphone XIV Enormous Purple", button(51, "Contacts Directory", "Your contacts: 53/60"));
        assertEquals(List.of("+34 Accessory Power · +4 if recombobulated"), tooltip("ABICASE", "RARE ACCESSORY", 0));
        assertEquals(List.of("+8 Accessory Power · +4 if recombobulated"), tooltip("HAT", "RARE HATCESSORY", 0));
        warp();
        assertEquals(List.of("+34 Accessory Power · +4 if recombobulated"), tooltip("ABICASE_BLUE", "RARE ACCESSORY", 0));
    }

    /** Hypixel opens a new connection on every island change. */
    private void warp() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "mining_3", null));
        profile("Apple", 1);
    }


    @Test
    void warpDoesNotRepeatUnassignedPoints() {
        menu("(1/2) Accessory Bag Thaumaturgy",
                button(28, "Stats Tuning", "Your Tuning Points: 126", "", "Unassigned Points: 3!!"));
        assertEquals(1, fired("tuning_unassigned"));
        warp();
        assertEquals(3L, values.get(UNASSIGNED).orElseThrow());
        assertEquals(1, fired("tuning_unassigned"));
    }

    @Test
    void numbersInTheBag() {
        var item = ItemReader.read(Map.of("id", "HEGEMONY_ARTIFACT"), "Example", List.of("LEGENDARY ACCESSORY"), 1).orElseThrow();
        game.accept(new Facts.MenuOpened(9, io.github.maltenn.skyblockultimate.domain.fact.GameText.of("Accessory Bag (1/2)"), 54));
        game.accept(new Facts.MenuContents(9, List.of()));
        var menu = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState.class).menu();
        var slots = game.services().slotOverlays();
        assertTrue(slots.decoration(item, menu).flatMap(d -> d.corner()).isEmpty(), "off until asked for");
        game.kernel().settings().set(SLOTS, true);
        assertEquals("32", slots.decoration(item, menu).orElseThrow().corner().orElseThrow());
        var special = ItemReader.read(Map.of("id", "A"), "Example", List.of("SPECIAL ACCESSORY"), 1).orElseThrow();
        assertTrue(slots.decoration(special, menu).flatMap(d -> d.corner()).isEmpty(), "Special gives none");
        assertTrue(slots.decoration(item, java.util.Optional.empty()).flatMap(d -> d.corner()).isEmpty());
    }

    /** The bag is read, then the new accessory is bought on another island. */
    @Test
    void aChangeAcrossAWarpIsStillAChange() {
        bag("Magical Power: 549");
        warp();
        bag("Magical Power: 552");
        assertEquals(1, fired("magical_power_changed"));
        assertEquals(1, fired("tuning_point_gained"));
        profile("Banana", 2);
        bag("Magical Power: 100");
        assertEquals(1, fired("magical_power_changed"));
    }

    @Test
    void reopenedLoadoutsReplacesTheCurrentStone() {
        menu("(1/3) Loadouts", button(27, "Power Stone", "Current: Hurtful"));
        assertEquals("Hurtful", values.get(POWER).orElseThrow());
        game.accept(new Facts.MenuClosed(window));
        game.accept(new Facts.MenuOpened(++window, GameText.of("(1/3) Loadouts"), 54));
        chat("You equipped Loadout 2!");
        game.accept(new Facts.MenuContents(window, List.of(button(14, "Loadout 1", "Power Stone: Hurtful"),
                button(27, "Power Stone", "Current: Strong"))));
        assertEquals("Strong", values.get(POWER).orElseThrow());
    }

    /** Lines from the live recording of 2026-12-14, "(1/3) Loadouts". */
    @Test
    void aLoadoutBringsItsOwnPower() {
        bag("Accessory Power: 1,290", "Selected Power: Itchy");
        menu("Stats Tuning", button(11, "Strength", "Stat has: 34 points"));
        menu("(1/3) Loadouts", button(10, "Loadout 1", "Power Stone: Silky"),
                button(27, "Power Stone", "Choose your selected Power Stone.", "", "Current: Hurtful"),
                button(36, "Stats Tuning", "Your Tuning Points: 167"));
        assertEquals("Hurtful", values.get(POWER).orElseThrow());
        assertEquals(1290L, values.get(MP).orElseThrow());
        assertEquals(129L, values.get(POINTS).orElseThrow());
        assertTrue(values.get(STALE).orElseThrow(), "another loadout may be tuned differently");
        assertEquals(1, fired("power_changed"));
        profile("Banana", 2);
        assertTrue(values.get(POWER).isEmpty());
        profile("Apple", 1);
        assertEquals("Hurtful", values.get(POWER).orElseThrow());
    }

    /** Power Stones and the profile compare with the player's own power. */
    @Test
    void othersStillKnowThePowerWithoutTheCard() {
        game.kernel().settings().set(Setting.toggle("everyday.magical_power.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        menu("(1/2) Accessory Bag Thaumaturgy",
                button(51, "Accessories Breakdown", "Total: 1,263 Accessory Power"),
                button(9, "Strange New Power", "Lore", "Power is selected!"),
                button(28, "Stats Tuning", "Your Tuning Points: 126", "", "Unassigned Points: 3!!"));
        assertEquals(1263L, values.get(MP).orElseThrow());
        assertEquals("Strange New Power", values.get(POWER).orElseThrow());
        assertEquals(126L, values.get(POINTS).orElseThrow());
        game.ticks(20);
        assertEquals(List.of(), game.alerts());
        assertEquals(List.of(), game.said());
    }
}
