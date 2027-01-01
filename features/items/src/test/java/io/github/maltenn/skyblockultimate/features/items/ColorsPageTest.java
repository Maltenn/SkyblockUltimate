package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Entry;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** /sbu colors from opening a page, a wardrobe and a chest to what the list says, also after a warp. */
class ColorsPageTest {
    private static final String PROFILE = "00000000-0000-0000-0000-00000000000";
    private static final int CRYSTAL = 0x1F0030, FAIRY = 0xFF66B2;

    @TempDir Path folder;
    private ReplayHarness game;
    private RankedPage page;
    private long now = 1_800_000_000_000L;
    private int server;
    private List<SkyblockItem> held = List.of();
    private final Map<String, Integer> usual = new HashMap<>(Map.of("REAPER_BOOTS", 0x1B1B1B, "FAIRY_HELMET", 0xFF99FF,
            "SLIME_HAT", 0x7FFFD5, "FROG_HELMET", 0x102030, "FROG_BOOTS", 0x102030, "VELVET_TOP_HAT", 0, "CRYSTAL_HELMET", 0xE5D1ED,
            "POWER_WITHER_BOOTS", 0xE7413C));

    @BeforeEach
    void start() {
        usual.put("WITHER_BOOTS", 0);
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().services().register(ItemUpgrades.class, new ItemUpgrades() {
            @Override public List<List<UpgradeCost>> starCosts(String id) { return List.of(); }
            @Override public Optional<Prestige> prestige(String id) { return Optional.empty(); }
            @Override public Optional<String> previousTier(String id) { return Optional.empty(); }
            @Override public Map<String, Integer> defaultColors() { return usual; }
            @Override public OptionalInt defaultColor(String id) {
                return usual.containsKey(id) ? OptionalInt.of(usual.get(id)) : OptionalInt.empty();
            }
            @Override public Optional<CatalogFacts> facts(String id) {
                return Optional.of(new CatalogFacts(id.contains("BOOTS") ? "BOOTS" : "HELMET", Optional.empty(), Optional.empty(), false, Optional.empty()));
            }
        });
        game.services().setInventory(match -> held.stream().anyMatch(match));
        game.services().installRankedPages(opened -> {
            page = opened;
            return true;
        });
        warp("hub", 1);
    }

    @AfterEach
    void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void warp(String island, int profile) {
        game.warp("mini" + ++server, island, profile == 1 ? "Apple" : "Pear", PROFILE + profile);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
        game.ticks(20);
    }

    private static SkyblockItem piece(String id, String name, String uuid, int rgb, Object... more) {
        var facts = new HashMap<String, Object>(Map.of("dyed_color", rgb));
        for (int i = 0; i < more.length; i += 2) facts.put(more[i].toString(), more[i + 1]);
        return new SkyblockItem(id, Optional.ofNullable(uuid), name, List.of("RARE HELMET"), 1, Optional.empty(), "HELMET", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), facts);
    }

    private void open(String title, int size, int first, SkyblockItem... items) {
        var slots = new ArrayList<SlotItem>();
        for (int i = 0; i < items.length; i++) {
            slots.add(new SlotItem(first + i, "minecraft:leather_helmet", items[i].id(), items[i].count(), GameText.of(items[i].name()),
                    items[i].lore().stream().map(GameText::of).toList()));
        }
        game.accept(new Facts.MenuOpened(1, GameText.of(title), size));
        game.accept(new Facts.MenuContents(1, slots));
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        game.services().menuPanels().update(new MenuContents(menu, List.of(items)), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()), 146);
        game.accept(new Facts.MenuClosed(1));
        game.ticks(20);
    }

    private void look() {
        page = null;
        var reply = game.services().modCommands().run("colors");
        assertTrue(reply.done(), reply.text());
        assertNotNull(page);
    }

    /** "group|name|note|gain" of a tab. */
    private List<String> rows(int tab) {
        return page.rows(tab).stream().map(row -> row.group() + "|" + row.name() + "|" + row.note() + "|" + row.gain()).toList();
    }

    @Test
    void groupsWhatLiesInTheStorageAndSaysHowMuchIsMissing() {
        open("Large Backpack (Slot #3)", 54, 9, piece("REAPER_BOOTS", "Reaper Boots", "a", CRYSTAL),
                piece("FAIRY_HELMET", "Fairy Helmet", "b", 0x070008), piece("FAIRY_HELMET", "Fairy Helmet", "c", FAIRY),
                piece("SLIME_HAT", "Slime Hat", null, 0x7FFFD4), piece("SLIME_HAT", "Slime Hat", "d", 0x112233, "dye_item", "DYE_FROG"),
                piece("SLIME_HAT", "Slime Hat", "e", 0x7FFFD5), piece("NEW_HAT", "New Hat", "f", 0x445566),
                piece("LEATHER_BOOTS", "Leather Boots", "g", 0x998877));
        look();
        assertEquals("3 rare", page.facts());
        assertEquals(0, page.startTab());
        assertEquals("Exotic|Slime Hat|Aquamarine Dye|#7FFFD4", rows(0).getLast());
        assertEquals(List.of("Crystal", "Spook", "Exotic"), page.rows(0).stream().map(RankedPage.Row::group).toList());
        assertEquals("Backpack 3 · just now", page.rows(0).getFirst().price());
        assertEquals("dye:1f0030:REAPER_BOOTS", page.rows(0).getFirst().icon());
        assertTrue(page.summary().toString().contains("1 more with a color"), page.summary().toString());

        var all = page.rows(2);
        assertEquals(16 + 24 + 25, all.size());
        assertEquals(Set.of("Crystal 1 of 16", "Fairy 0 of 24", "Spook 1 of 25"), new HashSet<>(all.stream().map(RankedPage.Row::group).toList()));
        assertEquals(2, all.stream().filter(row -> row.state() == RankedPage.State.READY).count());
        assertEquals("Reaper Boots", all.getFirst().note());
        for (int tab = 0; tab < 3; tab++) for (var row : page.rows(tab)) {
            assertFalse(page.details(row.id()).isEmpty());
            assertTrue(page.actions(row.id()).getFirst().label().startsWith("Copy #"));
        }
        assertEquals("backpack 3", page.actions(page.rows(0).getFirst().id()).getLast().command().orElseThrow().command());
        // Colors come back with the saved pages.
        warp("hub", 1);
        look();
        assertEquals("3 rare", page.facts());
        warp("hub", 2);
        look();
        assertEquals("0 rare", page.facts());
        assertEquals("Open your storage once", page.nothing(0));
    }

    @Test
    void seymourByNearestColorWithDuplicates() {
        open("Large Backpack (Slot #1)", 54, 9, piece("VELVET_TOP_HAT", "Velvet Top Hat", "a", 0x102031),
                piece("VELVET_TOP_HAT", "Velvet Top Hat", "b", 0x7FFFD4), piece("VELVET_TOP_HAT", "Velvet Top Hat", "c", 0x9A6A20),
                piece("VELVET_TOP_HAT", "Velvet Top Hat", "d", 0x9A6A20));
        look();
        assertEquals(1, page.startTab());
        assertEquals("0 rare · 4 from Seymour", page.facts());
        assertEquals(List.of(), rows(0));
        assertEquals("Velvet Top Hat|Velvet Top Hat|Aquamarine Dye|#7FFFD4", rows(1).getFirst());
        assertTrue(rows(1).get(1).startsWith("Velvet Top Hat|Velvet Top Hat|Near "), rows(1).toString());
        assertEquals(2, rows(1).stream().filter(row -> row.contains("|Duplicate|#9A6A20")).count());
        var twin = page.rows(1).getLast();
        assertTrue(page.details(twin.id()).toString().contains("Yours in a color like it"));
        // The nearest armor is named once for all pieces in that color.
        assertTrue(page.details(page.rows(1).get(1).id()).toString().contains("Frog Boots +1"), page.details(page.rows(1).get(1).id()).toString());
    }

    @Test
    void wardrobeKeepsColorsThroughSavesAndOldOnesStillLoad() {
        var menu = WardrobeFixtures.page(1, 3);
        var full = menu.items().stream().filter(item -> item.skyblockId().isPresent()).map(item -> item.slot() == 0
                ? piece(item.skyblockId().get(), item.name(), "x", FAIRY, "dye_item", "DYE_FROG") : item.slot() == 1
                ? piece(item.skyblockId().get(), item.name(), "y", 0) : WardrobeFixtures.item(item, true)).toList();
        var book = new WardrobeBook();
        book.read(SetBook.Kind.ARMOR, menu, new MenuContents(Optional.of(menu), full), 1, any -> OptionalDouble.of(1));
        var back = WardrobeBook.load(book.save());
        assertEquals(List.copyOf(book.known(SetBook.Kind.ARMOR)), List.copyOf(back.known(SetBook.Kind.ARMOR)));
        var kept = KeptItems.of(back).items();
        assertEquals(FAIRY, PieceColor.rgb(kept.getFirst().color()));
        assertTrue(PieceColor.dyed(kept.getFirst().color()));
        assertEquals(1, kept.stream().filter(item -> item.color() == 0).count());
        var old = WardrobeBook.load("w1;ARMOR,1,1,READY|FAIRY_HELMET,,Fairy+Helmet,RARE,5.0,Health,320.0|||;");
        var piece = old.known(SetBook.Kind.ARMOR).iterator().next().pieces().getFirst();
        assertEquals(PieceColor.NONE, piece.color());
        assertEquals(Map.of("Health", 320d), piece.stats());
        assertEquals("w1;ARMOR,1,1,READY|FAIRY_HELMET,,Fairy+Helmet,RARE,5.0,Health,320.0|||;", old.save());

        var slots = menu.items().stream().map(item -> new SlotItem(item.slot(), item.itemId(),
                item.slot() == 30 ? "REAPER_BOOTS" : item.skyblockId().orElse(null), 1, GameText.of(item.name()),
                item.lore().stream().map(GameText::of).toList())).toList();
        game.accept(new Facts.MenuOpened(1, GameText.of(menu.title()), menu.slots()));
        game.accept(new Facts.MenuContents(1, slots));
        var open = game.kernel().services().get(SkyblockState.class).menu();
        var items = open.orElseThrow().items().stream().filter(item -> item.skyblockId().isPresent()).map(item -> item.slot() == 30
                ? piece("REAPER_BOOTS", item.name(), "q", CRYSTAL) : WardrobeFixtures.item(item, true)).toList();
        game.services().menuPanels().update(new MenuContents(open, items), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()), 146);
        game.accept(new Facts.MenuClosed(1));
        warp("hub", 1);
        look();
        assertEquals("Wardrobe, set 4 · just now", page.rows(0).getFirst().price());
        assertEquals("wd 1", page.actions(page.rows(0).getFirst().id()).getLast().command().orElseThrow().command());
    }

    @Test
    void chestsNoteColorsAndOldChestsStillLoad() throws IOException {
        warp("dynamic", 1);
        var at = new Vec3(4, 70, 4);
        game.kernel().events().post(new BlockUsed("minecraft:chest", at, now, Optional.empty()));
        open("Chest", 27, 0, piece("REAPER_BOOTS", "Reaper Boots", "a", 0x1B1B1B), piece("REAPER_BOOTS", "Reaper Boots", "b", CRYSTAL),
                piece("REAPER_BOOTS", "Reaper Boots", "c", CRYSTAL));
        var entries = game.session().values().get(IslandChestStock.STOCK).orElseThrow().chests().getFirst().entries();
        assertEquals(List.of(0x1B1B1B, CRYSTAL, CRYSTAL), entries.stream().map(Entry::color).toList());
        assertEquals(List.of("a", "b", "c").stream().map(StorageStock::fingerprint).toList(),
                entries.stream().map(e -> e.fingerprint().orElseThrow()).toList());
        look();
        assertEquals(List.of("Reaper Boots", "Reaper Boots"), page.rows(0).stream().map(row -> row.name()).toList());
        assertEquals("Island chest · just now", page.rows(0).getFirst().price());
        assertEquals("Outline chest", page.actions(page.rows(0).getFirst().id()).getLast().label());
        warp("hub", 1);
        look();
        assertEquals(2, page.rows(0).size());

        var book = new ChestBook();
        var chest = new Chest(at, at.add(1, 0, 0), 51, now, entries);
        book.put(chest);
        assertEquals(List.of(chest), ChestBook.load(book.label(), book.details()).chests());
        // As the versions before wrote it, byte for byte.
        var plain = new Chest(at, at, 26, now, List.of(new Entry("DIAMOND", "Diamond", 5)));
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            for (int corner : new int[] {4, 70, 4}) out.writeInt(corner);
            out.writeByte(0);
            out.writeByte(26);
            out.writeLong(now);
            out.writeUTF("DIAMOND");
            out.writeUTF("Diamond");
            out.writeInt(5);
        }
        String saved = "1-." + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
        assertEquals(List.of(plain), ChestBook.load(saved).chests());
        assertEquals(saved, ChestBook.load(saved).label());
    }

    @Test
    void theTooltipOnlyAddsWhatIsNew() {
        var crystal = piece("REAPER_BOOTS", "Reaper Boots", "z", CRYSTAL);
        var hat = piece("VELVET_TOP_HAT", "Velvet Top Hat", "h", 0x7FFFD6);
        assertEquals("■ Crystal #1F0030", tip(crystal, CRYSTAL, false), "nothing is claimed before the storage was seen");
        open("Large Backpack (Slot #1)", 54, 9, piece("SLIME_HAT", "Slime Hat", "s", 0x7FFFD5));
        assertEquals("■ Crystal #1F0030 · you have none", tip(piece("REAPER_BOOTS", "Reaper Boots", "z", CRYSTAL), CRYSTAL, false));
        open("Large Backpack (Slot #1)", 54, 9, crystal);
        assertEquals("■ Crystal #1F0030", tip(piece("REAPER_BOOTS", "Reaper Boots", "z", CRYSTAL), CRYSTAL, false));
        assertEquals("", tip(hat, 0x7FFFD6, false));
        assertTrue(tip(hat, 0x7FFFD6, true).matches("■ Color #7FFFD6 · Near Slime Hat \\(0\\.\\d\\)"), tip(hat, 0x7FFFD6, true));
        assertTrue(game.alerts().isEmpty());
        game.kernel().settings().set(Setting.toggle("items.armor_color.enabled", true), false);
        game.kernel().features().refresh();
        assertFalse(game.services().modCommands().run("colors").done());
    }

    private String tip(SkyblockItem item, int rgb, boolean shift) {
        return game.services().tooltips().loreEdits(item, shift, OptionalInt.of(rgb)).stream().flatMap(edit -> edit.lines().stream())
                .map(LoreLine::plain).filter(line -> line.startsWith("■")).findFirst().orElse("");
    }

    @Test
    void blackWitherArmorKeepsWhatItsDateDecides() {
        open("Large Backpack (Slot #1)", 54, 9, piece("POWER_WITHER_BOOTS", "Necron's Boots", "a", 0, "timestamp", 1_700_000_000_000L),
                piece("POWER_WITHER_BOOTS", "Necron's Boots", "b", 0));
        look();
        assertEquals(List.of("Glitched", "Exotic"), page.rows(0).stream().map(RankedPage.Row::group).toList());
        assertTrue(page.details(page.rows(0).getLast().id()).toString().contains("November 20, 2020"));
    }

    @Test
    void openPageFollowsWhatHappens() {
        look();
        assertEquals(2, page.startTab());
        long before = page.version();
        held = List.of(piece("REAPER_BOOTS", "Reaper Boots", "a", FAIRY));
        for (int i = 0; i < 20; i++) page.version();
        assertNotEquals(before, page.version());
        assertEquals("Inventory", page.rows(0).getFirst().price());
    }

    /** Both tables come from tools/dyes/build_dyes.py. */
    @Test
    void dyesAreThoseOfTheDyesPage() throws IOException {
        var dyes = Files.readAllLines(Path.of("../everyday/src/main/resources/data/everyday/dyes.tsv")).stream()
                .filter(line -> !line.startsWith("#")).map(line -> line.split("\t")).map(row -> row[0] + "\t" + row[1] + " Dye\t" + row[2]).toList();
        assertEquals(dyes, UpgradeTable.resource("dye_colors.tsv"));
    }
}
