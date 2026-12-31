package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The list as the wiki describes it: gray while open. Its real text is not proven, so most of this is about silence. */
class NewMobTypesTest {
    private static final String ONE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String TWO = "691d6a3b-23ea-4541-80b5-771facc73b17";
    private static final String CLAIM = "Click to claim!";
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private int server;

    @BeforeEach
    void start() {
        launch();
        warp("hub", ONE);
    }

    private void launch() {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.kernel().services().get(Settings.class).set(MobTypes.TAGS, true);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void warp(String mode, String profile) {
        game.warp("mini" + ++server + "A", mode, "Apple", profile);
        game.ticks(200);
    }

    private static SlotItem item(int slot, String id, String name, String... lore) {
        return new SlotItem(slot, id, null, 1, GameText.of(name), Stream.of(lore).map(GameText::of).toList());
    }

    private void menu(String title, List<SlotItem> items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, items));
    }

    private void list(Set<MobType> open, Set<MobType> ready) {
        var items = new ArrayList<SlotItem>();
        for (MobType type : MobType.values()) {
            boolean gray = open.contains(type);
            items.add(item(items.size() + 10, gray ? "minecraft:gray_dye" : "minecraft:lime_dye", type.longName(),
                    ready.contains(type) ? CLAIM : "Some lore"));
        }
        menu("Mob Types", items);
    }

    private void close() { game.accept(new Facts.MenuClosed(1)); }

    private void tasks(int xp) {
        menu("Ways to Level Up", List.of(item(24, "minecraft:spawner", "Collect Mob Types", "Total Progress: 54.3%",
                "                 " + xp + "/35 XP")));
        close();
    }

    private void kill(int id, String tag) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(new SeenEntity(id, SeenEntity.MOB, null, 2, 64, 0, 0.6, 2),
                new SeenEntity(id + 500, SeenEntity.NAME_TAG, tag, 2, 66, 0, 0, 0))));
        game.session().mobs().attacked(id);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(new SeenEntity(id, SeenEntity.DEAD, null, 2, 64, 0, 0, 0))));
        game.readLines();
    }

    private static final String SPIDER = "[Lv2] \uE074 Splitter Spider 0/180❤";
    private static final String ZOMBIE = "[Lv1] \uE084 Graveyard Zombie 0/100❤";

    private String tag(String text) {
        return game.services().nameTagText().edit(new Tag(1, text, List.of(new Span(text, 1, false)))).orElseThrow()
                .spans().getFirst().text();
    }

    private long waiting() { return values.get(NewMobTypes.WAITING).orElse(-1L); }

    private List<String> said() {
        return game.said().stream().filter(line -> line.contains("mob type") || line.contains("Ike")).toList();
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var text = new StringBuilder();
        panels.drawList().replay(new Painter() {
            public void text(String s, float x, float y, TextStyle style, int color, TextShadow shadow) { text.append(s).append('|'); }
            public void fillRect(float x, float y, float w, float h, float radius, int color) {}
            public void strokeRect(float x, float y, float w, float h, float line, float radius, int color) {}
            public void item(String id, float x, float y, float size) {}
            public void pushClip(float x, float y, float w, float h) {}
            public void popClip() {}
            public void pushTransform(float x, float y, float scale) {}
            public void popTransform() {}
        });
        return text.toString();
    }

    @Test
    void nothingBeforeTheListWasRead() {
        kill(1, SPIDER);
        assertEquals(-1, waiting());
        assertTrue(values.get(NewMobTypes.OPEN).isEmpty());
        assertFalse(tag(ZOMBIE).contains("new"));
        assertEquals(List.of(), said());
    }

    @Test
    void aKillOfAnOpenTypeWaitsUntilTheListSaysOtherwise() {
        tasks(22);
        list(Set.of(MobType.ARTHROPOD, MobType.CUBIC), Set.of(MobType.UNDEAD));
        assertEquals(1, waiting());
        assertTrue(panel().contains("Splitter Spider"), panel());
        assertTrue(panel().contains("Emerald Slime"), panel());
        assertFalse(panel().contains("Graveyard Zombie"), panel());
        close();
        assertTrue(tag(SPIDER).contains("Arthropod (new) "));
        assertFalse(tag(ZOMBIE).contains("new"));
        kill(1, ZOMBIE);
        assertEquals(List.of(), said());
        kill(2, SPIDER);
        assertEquals("New mob type: Arthropod · claim it with /mobtypes", game.lastLine());
        assertEquals(2, waiting());
        assertFalse(tag(SPIDER).contains("new"));
        kill(3, SPIDER);
        assertEquals(1, said().size(), said().toString());

        warp("spiders_den", ONE);
        assertEquals(2, waiting());
        assertEquals("cubic", values.get(NewMobTypes.OPEN).orElseThrow());
        warp("hub", TWO);
        assertEquals(-1, waiting());
        warp("hub", ONE);
        list(Set.of(MobType.CUBIC), Set.of());
        assertEquals(0, waiting());
    }

    /** A miniboss has "MINIBOSS" above its name, as in the F5 run of 2026-12-29. */
    @Test
    void aKillCountsWithALineAboveTheName() {
        tasks(23);
        list(Set.of(MobType.SUBTERRANEAN), Set.of(MobType.UNDEAD));
        close();
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(new SeenEntity(1, SeenEntity.MOB, null, 2, 64, 0, 0.6, 2),
                new SeenEntity(501, SeenEntity.NAME_TAG, "\uE07B\uE083 Angry Archaeologist 0❤", 2, 66, 0, 0, 0),
                new SeenEntity(502, SeenEntity.NAME_TAG, "MINIBOSS", 2, 66.3, 0, 0, 0))));
        game.session().mobs().attacked(1);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(new SeenEntity(1, SeenEntity.DEAD, null, 2, 64, 0, 0, 0))));
        game.readLines();
        assertEquals("New mob type: Subterranean · claim it with /mobtypes", game.lastLine());
    }

    @Test
    void remindsOncePerGameStart() {
        tasks(22);
        list(Set.of(MobType.CUBIC), Set.of(MobType.UNDEAD, MobType.ENDER));
        close();
        warp("hub", ONE);
        assertEquals(List.of(), said(), "the player has just looked");
        game.services().flush();
        launch();
        warp("hub", ONE);
        assertEquals("2 mob types to claim · /mobtypes", game.lastLine());
        warp("combat_1", ONE);
        assertEquals(1, said().size());
    }

    @Test
    void theMarkCanBeTurnedOff() {
        tasks(24);
        list(Set.of(MobType.UNDEAD), Set.of());
        assertTrue(tag(ZOMBIE).contains("(new)"));
        game.kernel().services().get(Settings.class).set(NewMobTypes.MARKS, false);
        assertFalse(tag(ZOMBIE).contains("(new)"));
        kill(1, ZOMBIE);
        assertEquals(1, waiting());
    }

    @Test
    void aFinishedListIsSilent() {
        tasks(35);
        list(Set.of(), Set.of());
        assertEquals(0, waiting());
        assertTrue(values.get(NewMobTypes.OPEN).isEmpty());
        assertFalse(panel().contains("Easiest"), panel());
        kill(1, SPIDER);
        assertEquals(List.of(), said());
    }

    /** SkyBlock Leveling counted more types than such a list leaves room for. */
    @Test
    void aListThatCannotBeRightIsNotBelieved() {
        tasks(19);
        list(Set.of(MobType.values()), Set.of());
        assertEquals(-1, waiting());
        close();
        var six = Set.of(MobType.AIRBORNE, MobType.CUBIC, MobType.ENDER, MobType.FROZEN, MobType.PEST, MobType.TIMID);
        list(six, Set.of());
        assertEquals(0, waiting());
        close();
        tasks(20);
        assertEquals(-1, waiting(), "one more was claimed since");
    }

    /** Gray for an open type is known from one picture only. Until the game's own count agrees, nothing is claimed. */
    @Test
    void theListIsBelievedOnlyWhenTheCountAgrees() {
        var open = Set.of(MobType.ARTHROPOD, MobType.CUBIC, MobType.ENDER);
        list(open, Set.of());
        assertEquals(-1, waiting(), "SkyBlock Leveling was never read");
        assertTrue(values.get(NewMobTypes.OPEN).isEmpty());
        assertEquals("Open Ways to Level Up once|", panel());
        close();
        assertFalse(tag(SPIDER).contains("new"));
        kill(1, SPIDER);
        assertEquals(List.of(), said());

        // The count comes later and fits: 22 done, and the spider killed meanwhile waits.
        tasks(22);
        assertEquals(1, waiting());
        assertEquals("cubic,ender", values.get(NewMobTypes.OPEN).orElseThrow());
        assertFalse(tag(SPIDER).contains("new"));

        // Claimed since, and SkyBlock Leveling not opened again: the profile's proof holds.
        list(Set.of(MobType.CUBIC), Set.of());
        assertEquals(0, waiting());
        assertEquals("cubic", values.get(NewMobTypes.OPEN).orElseThrow());
        assertFalse(panel().contains("Level Up"), panel());
    }

    /** Should gray stand for claimed, five claimed types look like five open ones. The count of five says no. */
    @Test
    void grayThatMeansClaimedIsNotTakenForOpen() {
        var five = Set.of(MobType.UNDEAD, MobType.ARTHROPOD, MobType.SKELETAL, MobType.ANIMAL, MobType.AQUATIC);
        tasks(5);
        list(five, Set.of());
        assertEquals(-1, waiting());
        assertTrue(values.get(NewMobTypes.OPEN).isEmpty());
        assertFalse(panel().contains("Easiest"), panel());
        close();
        assertFalse(tag(ZOMBIE).contains("new"));
        kill(1, ZOMBIE);
        assertEquals(List.of(), said());
        warp("hub", ONE);
        assertEquals(-1, waiting());

        // Read our way the same profile has 20 open, and that fits its count.
        var twenty = new java.util.HashSet<>(Set.of(MobType.values()));
        twenty.removeAll(five);
        list(twenty, Set.of());
        assertEquals(0, waiting());
        assertTrue(panel().contains("Easiest"), panel());
    }

    /** 12 and 13 fit both ways round, so the count proves nothing. */
    @Test
    void aCountThatFitsBothWaysProvesNothing() {
        var twelve = Arrays.stream(MobType.values()).limit(12).collect(java.util.stream.Collectors.toSet());
        tasks(12);
        list(twelve, Set.of(MobType.TIMID));
        assertEquals(-1, waiting());
    }

    @Test
    void aNewProfileIsBelievedOnlyWithEverythingGray() {
        tasks(0);
        list(Set.of(MobType.values()), Set.of());
        assertEquals(0, waiting());
        assertTrue(tag(ZOMBIE).contains("(new)"));
        close();
        warp("hub", TWO);
        tasks(0);
        list(Set.of(), Set.of());
        assertEquals(-1, waiting(), "no kill, and nothing gray: gray does not stand for open here");
        assertEquals("", panel(), "nothing in it for the player, so nothing is asked");
    }

    /** A line that says so on a coloured icon is proof without the count. */
    @Test
    void aCollectedLineOnAColouredIconIsProof() {
        var items = new ArrayList<SlotItem>();
        for (MobType type : MobType.values()) {
            boolean open = type == MobType.CUBIC;
            items.add(item(items.size() + 10, open ? "minecraft:gray_dye" : "minecraft:lime_dye", type.longName(),
                    open ? "Kill one!" : "COLLECTED"));
        }
        menu("Mob Types", items);
        assertEquals(0, waiting());
        assertEquals("cubic", values.get(NewMobTypes.OPEN).orElseThrow());
    }

    @Test
    void anotherMenuOfThatNameChangesNothing() {
        var items = new ArrayList<SlotItem>();
        for (int i = 0; i < 30; i++) items.add(item(i, "minecraft:gray_dye", "Something else"));
        menu("Mob Types", items);
        assertEquals(-1, waiting());
        close();
        menu("Bestiary", Arrays.stream(MobType.values())
                .map(type -> item(type.ordinal(), "minecraft:gray_dye", type.longName(), CLAIM)).toList());
        assertEquals(-1, waiting());
        assertFalse(panel().contains("Easiest"));
    }

    @Test
    void aVeteranHasNotEverythingOpen() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                Stream.of("Info", "Area: Hub", "SB Level: [120] 10/100 XP").map(GameText::of).toList()));
        tasks(0);
        list(Set.of(MobType.values()), Set.of());
        assertEquals(-1, waiting());
    }

    @Test
    void whatNeedsAHigherLevelComesLast() {
        var types = Set.of(MobType.ENDER, MobType.INFERNAL, MobType.UNDEAD, MobType.ARTHROPOD);
        assertEquals(List.of(MobType.UNDEAD, MobType.ARTHROPOD, MobType.ENDER, MobType.INFERNAL),
                TypeSpot.of(types, 0).stream().map(TypeSpot::type).toList());
        var early = TypeSpot.of(types, 8);
        assertEquals(List.of(MobType.UNDEAD, MobType.ARTHROPOD, MobType.ENDER, MobType.INFERNAL),
                early.stream().map(TypeSpot::type).toList());
        assertEquals("The End, Combat XII", early.get(2).where(8));
        assertEquals("Enderman · The End", early.get(2).where(12));
        for (MobType type : MobType.values()) assertEquals(1, TypeSpot.of(Set.of(type), 60).size(), type.id());
    }

    /** Six rows fit beside the menu: they are the ones a player can surely do now. */
    @Test
    void whatThePlayerCanSurelyReachComesFirstAndEventsLast() {
        var all = Set.of(MobType.values());
        var order = TypeSpot.of(all, 12).stream().map(TypeSpot::type).toList();
        assertEquals(List.of(MobType.UNDEAD, MobType.AQUATIC, MobType.ARTHROPOD, MobType.SKELETAL, MobType.CONSTRUCT,
                MobType.ENDER, MobType.WITHER), order.subList(0, 7));
        assertEquals(List.of(MobType.FROZEN, MobType.SPOOKY, MobType.MYTHOLOGICAL), order.subList(22, 25));
        // Dwarven Mines, Galatea and the Barn ask for what we do not read, the Crimson Isle for Combat XXII.
        assertTrue(order.indexOf(MobType.ANIMAL) < order.indexOf(MobType.INFERNAL));
        assertTrue(order.indexOf(MobType.HUMANOID) > order.indexOf(MobType.WITHER));
        assertTrue(order.indexOf(MobType.MAGMATIC) > order.indexOf(MobType.AIRBORNE));
        // Without a known level the End is not sure, the Hub and Combat I are.
        assertEquals(List.of(MobType.UNDEAD, MobType.AQUATIC, MobType.ARTHROPOD, MobType.SKELETAL, MobType.CONSTRUCT),
                TypeSpot.of(all, 0).stream().map(TypeSpot::type).toList().subList(0, 5));
        // A player in the End: the Crimson Isle's Blaze is sure at Combat XXII.
        assertEquals(MobType.INFERNAL, TypeSpot.of(all, 22).get(7).type());
    }

    private void combat(int level) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                Stream.of("Info", "Area: Hub", "Skills:", " Combat " + level + ": 50%").map(GameText::of).toList()));
    }

    @Test
    void ikeIsNamedOnceAndOnlyWhenTheGameSaysNoTypeWasCollected() {
        warp("hub", ONE);
        assertEquals(List.of(), said(), "nothing is known yet");
        tasks(0);
        game.ticks(200);
        assertEquals(List.of(), said(), "the Combat level is not known");
        combat(3);
        warp("hub", ONE);
        assertEquals(1, said().size(), said().toString());
        assertTrue(said().getFirst().contains("/sbu area ike"));
        warp("dynamic", ONE);
        assertEquals(1, said().size());
    }

    @Test
    void whoWasSentToMichaelHasNotMetIke() {
        combat(1);
        game.accept(new Facts.Chat(GameText.of("[NPC] Ike: You heard what Michael said about Mob Types?"), false));
        game.accept(new Facts.Chat(GameText.of("[NPC] Ike: Then go talk to him, bro."), false));
        tasks(0);
        game.ticks(200);
        assertEquals(1, said().size(), said().toString());
    }

    /** Past Combat XIV the levels Ike gives are no reason to send anybody. */
    @Test
    void aVeteranIsNotToldOfIke() {
        combat(15);
        tasks(0);
        game.ticks(200);
        warp("hub", ONE);
        assertEquals(List.of(), said());
    }

    @Test
    void nobodyIsToldOfIkeOnAlpha() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("alpha.hypixel.net"))));
        assertTrue(values.get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.ALPHA).orElse(false));
        combat(3);
        tasks(0);
        game.ticks(200);
        assertEquals(List.of(), said());
    }

    @Test
    void whoMetIkeIsNotSentToHim() {
        combat(1);
        game.accept(new Facts.Chat(GameText.of("[NPC] Ike: Hello!"), false));
        tasks(0);
        game.ticks(200);
        assertEquals(List.of(), said());
    }
}
