package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Glint;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Look;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.item.ItemLookRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CustomLookTest {
    private final UUID account = UUID.randomUUID();
    private ReplayHarness game;
    private ItemLookRegistry looks;
    private ValuePublisher<SkyblockItem> held;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        looks = game.services().itemLooks();
        install(looks, account);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        held = game.kernel().services().get(Values.class).publish(SkyblockValues.HELD_ITEM);
        hold("one");
    }

    private static void install(ItemLookRegistry registry, UUID id) {
        registry.install(id, "stick"::equals, prefix -> List.of("stick"));
    }

    private void hold(String key) {
        held.set(ItemReader.read(Map.of("id", "SWORD", "uuid", key), "Real", List.of(), 1).orElseThrow());
    }

    private String run(String input) {
        return game.services().modCommands().run("look " + input).text();
    }

    @Test void onlyTheHeldUuidAndRealFacts() {
        hold("");
        assertTrue(run("name Fake").contains("Hold a weapon"));
        assertTrue(looks.empty());
        hold("one");
        run("name Fake");
        run("model stick");
        hold("two");
        assertNull(looks.find("two"));
        run("undo");
        assertEquals("stick", looks.find("one").model());
        hold("one");
        var real = game.kernel().services().get(Values.class).get(SkyblockValues.HELD_ITEM).orElseThrow();
        assertEquals("Real", real.name());
        game.prices().lowestBin("SWORD", 5000000);
        assertEquals(5000000, game.prices().value(real).orElseThrow());
        game.kernel().settings().set(ItemProtection.DROP, true);
        assertTrue(game.services().itemGuard().check(real, Action.DROP).orElseThrow().contains("worth"));
    }

    @Test void colorsLimitsAndBadInput() {
        run("name Rare&b&lBlue&rBack");
        var spans = looks.find("one").name();
        assertEquals(-1, spans.getFirst().rgb());
        assertEquals(0x55ffff, spans.get(1).rgb());
        assertTrue(spans.get(1).bold());
        assertFalse(spans.getLast().bold());
        assertEquals(-1, spans.getLast().rgb());
        run("name &6" + "A".repeat(48));
        var saved = looks.saved();
        for (var bad : List.of("&Khidden", "\u00a7khidden", "&b", "A".repeat(49))) {
            run("name " + bad);
            assertEquals(saved, looks.saved());
        }
        assertTrue(run("model nonsense").contains("No model called \"nonsense\""));
        assertTrue(run("nonsense").contains("/sbu look name"));
        assertEquals(saved, looks.saved());
        assertEquals(List.of("look model stick"), game.services().modCommands().suggest("look model st"));
    }

    @Test void undoResetWarpAndOff() {
        run("glint on");
        run("glint off");
        assertEquals(Glint.OFF, looks.find("one").glint());
        run("undo");
        assertEquals(Glint.ON, looks.find("one").glint());
        run("glint normal");
        assertTrue(looks.empty());
        run("name Blade");
        run("reset");
        assertTrue(looks.empty());
        run("undo");
        assertTrue(run("list").contains("Blade"));
        try (var stream = game.kernel().services().get(Values.class)
                .publish(io.github.maltenn.skyblockultimate.api.text.DisplayMasks.STREAMER)) {
            stream.set(true);
            assertFalse(run("list").contains("Blade"));
        }
        run("glint off");
        game.warp("mini2B", "hub", "Apple", "apple");
        assertEquals("Blade", looks.find("one").name().getFirst().text());
        hold("one");
        run("undo");
        assertEquals(Glint.NORMAL, looks.find("one").glint());
        game.kernel().settings().set(Setting.toggle("items.custom_look.enabled", true), false);
        game.kernel().features().refresh();
        assertNull(looks.find("one"));
        assertFalse(looks.saved().isEmpty());
    }

    private void armor() {
        looks.installArmor(new ItemLooks.Armor() {
            @Override public boolean supports(String uuid, String slot, String kind) {
                return uuid.equals("one") ? kind.equals("head") : slot.equals("chestplate") && !kind.equals("head");
            }
            @Override public boolean trim(ItemLooks.Trim trim) {
                return trim.equals(new ItemLooks.Trim("gold", "spire"));
            }
            @Override public boolean head(String id) { return id.equals("MASK"); }
            @Override public List<String> choices(String field, String prefix) {
                return List.of(switch (field) {
                    case "head" -> "MASK";
                    case "material" -> "gold";
                    default -> "spire";
                });
            }
        });
    }

    @Test void clockAndReducedMotion() {
        var colors = List.of(0xff0000, 0x00ff00, 0x0000ff);
        var loop = new ItemLooks.Dye(colors, 3000, false);
        assertEquals(0x808000, loop.color(500, false));
        assertEquals(0x00ff00, loop.color(1000, false));
        assertEquals(0x800080, loop.color(2500, false));
        assertEquals(0xff0000, loop.color(3000, false));
        var bounce = new ItemLooks.Dye(colors, 4000, true);
        assertEquals(0x0000ff, bounce.color(2000, false));
        assertEquals(0x008080, bounce.color(6500, false));
        assertEquals(0x00ff00, bounce.color(7000, false));
        assertEquals(0xff0000, bounce.color(7000, true));
        assertEquals(0xff0000, bounce.color(8000, false));
    }

    @Test void wornAndHeldShareHistoryAndLeaveFactsAlone() {
        armor();
        var values = game.kernel().services().get(Values.class);
        var real = ItemReader.read(Map.of("id", "ARMOR", "uuid", "two", "color", "1:2:3"),
                "Real", List.of(), 1).orElseThrow();
        try (var chest = values.publish(SkyblockValues.ARMOR_CHESTPLATE)) {
            chest.set(real);
            assertFalse(looks.armorActive());
            run("chestplate dye #00ff00");
            assertTrue(looks.armorActive());
            assertEquals(0xff00, looks.find("two").dye().color(123, false));
            run("chestplate dye #000000 #ffffff 2.5 bounce");
            run("chestplate trim gold spire");
            run("chestplate name Coat");
            run("chestplate undo");
            assertTrue(run("chestplate list").contains("#FFFFFF 2.5 bounce / trim gold spire"));
            assertSame(real, values.get(SkyblockValues.ARMOR_CHESTPLATE).orElseThrow());
            assertNull(looks.find("one"));
            run("chestplate trim off");
            assertNull(looks.find("two").trim());
            run("chestplate dye off");
            assertFalse(looks.armorActive());
            assertTrue(looks.empty());
            run("chestplate undo");
            game.warp("mini2B", "hub", "Apple", "apple");
            assertEquals(0x808080, looks.find("two").dye().color(3125, false));
        }
        hold("one");
        run("head mask");
        run("glint on");
        assertTrue(run("list").contains("head MASK"));
        run("head off");
        assertEquals("", looks.find("one").head());
        run("undo");
        assertEquals("MASK", looks.find("one").head());
        run("reset");
        assertNull(looks.find("one"));
    }

    @Test void limitsRejectionsAndCompletion() {
        assertTrue(run("head MASK").contains("unavailable"));
        armor();
        assertTrue(run("boots list").contains("Put on the boots"));
        assertTrue(run("dye #000000").contains("leather"));
        assertTrue(run("trim gold spire").contains("trimmable"));
        assertTrue(run("head stick").contains("texture"));
        assertTrue(run("head a b").contains("item id"));
        try (var chest = game.kernel().services().get(Values.class).publish(SkyblockValues.ARMOR_CHESTPLATE)) {
            chest.set(ItemReader.read(Map.of("id", "ARMOR", "uuid", "two"), "Real", List.of(), 1).orElseThrow());
            assertTrue(run("chestplate head MASK").contains("helmet"));
            String six = "#000000 #111111 #222222 #333333 #444444 #555555";
            run("chestplate dye " + six + " 3600");
            assertFalse(looks.find("two").dye().bounce());
            run("chestplate dye #000000 #FFFFFF 0.1 loop");
            assertEquals(100, looks.find("two").dye().millis());
            var saved = looks.saved();
            for (String bad : List.of("trim", "trim gold", "trim gold unknown", "trim missing spire",
                    "dye", "dye #FFFF", "dye #GGGGGG", "dye #000000 1", "dye " + six,
                    "dye " + six + " #666666 3", "dye " + six + " NaN", "dye " + six + " 0.099",
                    "dye " + six + " 3601", "dye " + six + " 3 jump", "dye off 3")) {
                run("chestplate " + bad);
                assertEquals(saved, looks.saved(), bad);
            }
        }
        var commands = game.services().modCommands();
        for (String choice : List.of("helmet head MASK", "chestplate trim gold spire", "boots trim gold",
                "leggings dye off", "dye #000000 #FFFFFF 3 bounce")) {
            assertTrue(commands.suggest("look " + choice.substring(0, choice.length() - 1)).contains("look " + choice));
        }
    }

    @Test void migrateVersionOne(@TempDir Path dir) throws Exception {
        var registry = new ItemLookRegistry(dir, Runnable::run, ignored -> {});
        Files.writeString(dir.resolve(account + ".json"), """
                {"version":1,"looks":{"one":{"name":[],"glint":"ON","model":"stick"}}}
                """);
        install(registry, account);
        assertEquals(new Look(List.of(), Glint.ON, "stick"), registry.saved().get("one"));
        var updated = new Look(List.of(), Glint.ON, "stick", new ItemLooks.Dye(List.of(0, 255), 3000, true),
                new ItemLooks.Trim("gold", "spire"), "MASK");
        try (var handle = registry.show()) {
            handle.set(Map.of("one", updated));
            assertTrue(registry.armorActive());
        }
        assertFalse(registry.armorActive());
        install(registry, account);
        assertEquals(updated, registry.saved().get("one"));
        assertFalse(registry.armorActive());
        registry.show();
        assertTrue(registry.armorActive());
    }

    @Test void seenItemsSurviveEviction() {
        for (int i = 0; i < 200; i++) {
            hold("item" + i);
            run("glint on");
        }
        assertNotNull(looks.find("item0"));
        hold("new");
        run("glint off");
        assertEquals(200, looks.saved().size());
        assertNull(looks.find("item1"));
        assertNotNull(looks.find("item0"));
        run("undo");
        assertNotNull(looks.find("item1"));
    }

    @Test void restartAccountAndDamage(@TempDir Path dir) throws Exception {
        var registry = new ItemLookRegistry(dir, Runnable::run, ignored -> {});
        install(registry, account);
        var data = Map.of("one", new Look(CustomLook.parse("&bBlade"), Glint.ON, "stick"));
        registry.show().set(data);
        install(registry, UUID.randomUUID());
        assertTrue(registry.saved().isEmpty());
        install(registry, account);
        assertEquals(data, registry.saved());
        Files.writeString(dir.resolve(account + ".json"), "{broken");
        install(registry, account);
        assertTrue(registry.saved().isEmpty());
    }

    @Test void aDamagedFileFallsBackToThePreviousSave(@TempDir Path dir) throws Exception {
        var registry = new ItemLookRegistry(dir, Runnable::run, ignored -> {});
        install(registry, account);
        var first = Map.of("one", new Look(CustomLook.parse("Blade"), Glint.ON, ""));
        var file = dir.resolve(account + ".json");
        for (var bad : List.of("{broken", "", "{\"version\":1}",
                "{\"version\":1,\"looks\":{\"one\":{\"name\":[],\"glint\":\"NORMAL\",\"model\":\"\"}}}")) {
            registry.show().set(first);
            registry.show().set(Map.of("two", new Look(List.of(), Glint.OFF, "")));
            Files.writeString(file, bad);
            install(registry, account);
            assertEquals(first, registry.saved(), bad);
        }
    }

    @Test void aLookPushedOutOfAFullListComesBack() {
        run("glint off");
        for (int i = 1; i < ItemLooks.LIMIT; i++) {
            hold("k" + i);
            run("glint off");
        }
        hold("two");
        run("glint on");
        assertNull(looks.find("one"));
        hold("one");
        assertEquals("Undone", run("undo"), "the item that lost its look can take it back itself");
        assertEquals(Glint.OFF, looks.find("one").glint());
        assertNull(looks.find("k1"));
        run("glint on");
        hold("two");
        run("undo");
        assertNull(looks.find("two"));
        assertEquals(Glint.ON, looks.find("one").glint(), "a newer look is not overwritten");
    }

    @Test void severalStepsBack() {
        run("glint on");
        run("model stick");
        run("name Blade");
        run("name off");
        run("undo");
        assertEquals("Blade", looks.find("one").name().getFirst().text());
        run("undo");
        run("undo");
        assertEquals("", looks.find("one").model());
        assertEquals(Glint.ON, looks.find("one").glint());
        run("undo");
        assertNull(looks.find("one"));
        assertTrue(run("undo").contains("Nothing"));
    }

    @Test void theScreenDoesWhatTheCommandDoes() {
        armor();
        var opened = new java.util.ArrayList<ClientMenus.Model>();
        game.kernel().services().register(ClientMenus.class, (owner, model) -> {
            opened.add(model);
            return java.util.Optional.of(model::closed);
        });
        var values = game.kernel().services().get(Values.class);
        try (var chest = values.publish(SkyblockValues.ARMOR_CHESTPLATE)) {
            chest.set(ItemReader.read(Map.of("id", "COAT", "uuid", "two"), "Real coat", List.of(), 1).orElseThrow());
            assertEquals("", run(""));
            assertTrue(opened.isEmpty(), "after the chat box closed");
            game.ticks(3);
            var menu = opened.getFirst();
            assertTrue(menu.searchText().isPresent());
            menu.click(LookEditor.CELLS + 6, 0);
            menu.search(menu.searchText().orElseThrow() + "Blade");
            assertEquals("\u00a76Blade", at(menu, LookEditor.END - 5).name());
            menu.click(LookEditor.END - 5, 0);
            assertEquals(0xffaa00, looks.find("one").name().getFirst().rgb());
            assertEquals("\u00a76Blade", at(menu, LookEditor.PREVIEW).name());
            press(menu, "Glint");
            press(menu, "Always");
            assertEquals(Glint.ON, looks.find("one").glint());
            press(menu, "Model");
            menu.click(LookEditor.CELLS, 0);
            assertEquals("stick", looks.find("one").model());
            press(menu, "Original model");
            assertEquals("", looks.find("one").model());
            press(menu, "Dye");
            assertTrue(at(menu, LookEditor.TABS + 3).lore().getFirst().contains("Not for"), "a sword has no dye");

            press(menu, "Chestplate");
            press(menu, "Dye");
            press(menu, "Red");
            assertEquals(List.of(0xb02e26), looks.find("two").dye().colors());
            menu.click(slot(menu, "Blue"), 1);
            assertEquals(new ItemLooks.Dye(List.of(0xb02e26, 0x3c44aa), 3000, false), looks.find("two").dye());
            press(menu, "Faster");
            press(menu, "There and back");
            assertEquals(new ItemLooks.Dye(List.of(0xb02e26, 0x3c44aa), 2000, true), looks.find("two").dye());
            press(menu, "Trim");
            press(menu, "Spire");
            assertEquals(new ItemLooks.Trim("gold", "spire"), looks.find("two").trim());
            for (int i = 0; i < 5; i++) press(menu, "Undo");
            assertNull(looks.find("two"));
            assertEquals(Glint.ON, looks.find("one").glint());
        }
    }

    private static io.github.maltenn.skyblockultimate.api.skyblock.MenuItem at(ClientMenus.Model menu, int slot) {
        return menu.items().stream().filter(item -> item.slot() == slot).findFirst().orElseThrow();
    }

    private static int slot(ClientMenus.Model menu, String name) {
        return menu.items().stream().filter(item -> item.name().replaceAll("\u00a7.", "").equals(name)).findFirst()
                .orElseThrow(() -> new AssertionError(name + " in " + menu.items())).slot();
    }

    private static void press(ClientMenus.Model menu, String name) {
        menu.click(slot(menu, name), 0);
    }
}
