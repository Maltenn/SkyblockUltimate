package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.AskedLine;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The way to a faction quest and to the Town Board, on the ways that come with the mod. */
class QuestLeadTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private static final Vec3 RECRUITER = new Vec3(-120.5, 92, -751.5);
    private static final Vec3 DOJO = new Vec3(-244.5, 108, -597.5), BASTION = new Vec3(-624.5, 120, -961.5);
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private WalkedPaths paths;
    private Subscription learning;
    private Vec3 feet = DOJO;
    private Instant now = Instant.EPOCH;

    @BeforeEach
    void start(@TempDir Path folder) {
        // The test plays Kuudra itself.
        var played = Set.of(Id.of("combat.kuudra_supplies"), Id.of("combat.kuudra_health"));
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().stream()
                .map(m -> new ModuleDescriptor(m.id(), m.dependsOn(), m.features().stream()
                        .filter(f -> !played.contains(f.id())).toList())).toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        paths = game.kernel().services().get(WalkedPaths.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        learning = paths.learn(Id.of("test.paths"));
        paths.mapped(Id.of("test.paths"));
        warp("mini1A", "crimson_isle");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void warp(String server, String mode) {
        game.warp(server, mode, "Apple", PROFILE);
    }

    private void tab(String side, String... quests) {
        var entries = new ArrayList<GameText>();
        for (String text : List.of("Info", side + " Reputation:", " 3,000", "Faction Quests:")) entries.add(GameText.of(text));
        for (String quest : quests) entries.add(GameText.of(quest));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private QuestPlan card() {
        return values.get(CrimsonQuests.NEXT).orElseThrow();
    }

    private void done(String type) {
        chat("You completed your " + type + " quest! Visit the Town Board to claim the rewards.");
    }

    private void page(String area, String title, boolean complete) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + area))));
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(22, "minecraft:paper", null, 1,
                GameText.of(title), complete ? List.of(GameText.of("COMPLETE")) : List.of()))));
        game.accept(new Facts.MenuClosed(1));
    }

    private static Vec3 board(KeyFaction side) {
        return QuestPlace.board(side).point();
    }

    private List<Shape> way() {
        return game.services().worldShapes().tagged().stream().filter(g -> "route".equals(g.category()))
                .flatMap(g -> g.shapes().stream()).toList();
    }

    /** The names the marks carry, nothing when none is drawn. */
    private List<String> marks() {
        return labels(false);
    }

    private List<String> labels(boolean others) {
        return game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(Shape.Label.class::cast).filter(l -> l.argb() == QuestLead.OTHER_COLOR == others)
                .map(Shape.Label::text).toList();
    }

    private static QuestPlace place(FactionQuest.Category category, String name) {
        return QuestPlace.of(new FactionQuest(category, name, 1, 0, FactionQuest.State.TODO), KeyFaction.MAGE).getFirst();
    }

    private void assertNothing(String why) {
        assertEquals(List.of(), way(), why);
        assertEquals(List.of(), marks(), why);
        assertEquals(List.of(), labels(true), why);
    }

    private void assertLeads(String name) {
        assertEquals(List.of(name), marks());
        var way = way();
        assertTrue(way.size() > 2 && way.size() <= 50, "one way " + way.size());
        assertInstanceOf(Shape.Guide.class, way.getFirst());
        assertTrue(way.stream().noneMatch(s -> s instanceof Shape.Line l && l.throughWalls()));
    }

    /** Follows the line until the guide ends. It has to lead to the same place all the way. */
    private void follow(String name, Vec3 to) {
        for (int step = 0; step < 2000 && !marks().isEmpty(); step++) {
            assertEquals(List.of(name), marks(), "steady at " + feet);
            var next = way().size() > 1 && way().get(1) instanceof Shape.Line l ? l.to().add(0, -.6, 0) : to;
            double away = feet.distanceTo(next);
            feet = away <= 2.8 ? next : feet.add((next.x() - feet.x()) * 2.8 / away, (next.y() - feet.y()) * 2.8 / away,
                    (next.z() - feet.z()) * 2.8 / away);
            game.ticks(10);
        }
        assertNothing("there");
        assertTrue(feet.distanceTo(to) <= 17, "ended at " + feet);
    }

    @Test
    void aReadyQuestLeadsToTheBoardOfEachFaction() {
        tab("Mage", " ✖ Force Rank A", " ✖ Slugfish x1");
        game.ticks(40);
        assertNothing("arrival");
        done("Dojo");
        assertLeads("Town Board");
        var shown = way();
        game.ticks(40);
        assertEquals(shown, way(), "standing still");
        follow("Town Board", board(KeyFaction.MAGE));
        game.ticks(100);
        assertNothing("it does not come back");

        warp("mini2B", "crimson_isle");
        feet = DOJO;
        tab("Barbarian", " ✖ Rescue Mission", " ✖ Slugfish x1");
        done("rescue");
        assertLeads("Town Board");
        follow("Town Board", board(KeyFaction.BARBARIAN));
    }

    @Test
    void arrivalAloneDrawsNothing() {
        tab("Mage", " ✔ Force Rank A", " ✖ Kill Kuudra Basic Tier", " ✖ Moldfin x1", " ✖ Bladesoul");
        game.ticks(100);
        assertNothing("a quest that was ready before is no news");
        tab("Mage", " ✔ Force Rank A", " ✖ Kill Kuudra Basic Tier", " ✖ Moldfin x1", " ✖ Bladesoul x2");
        chat("BLADESOUL DOWN!");
        game.ticks(20);
        assertNothing("half way through a quest the player is busy with it");
    }

    @Test
    void theBoardLeadsToTheDojoAndBackAgain() {
        tab("Mage", " ✖ Force Rank A", " ✔ Digested Mushrooms x20", " ✖ Rescue Mission");
        page("Community Center", "Dojo", false);
        assertNothing("not at a board");
        feet = board(KeyFaction.MAGE);
        page("Community Center", "Kuudra", false);
        assertNothing("not one of today's");
        page("Community Center", "Fetch", true);
        assertLeads("Dojo");
        follow("Dojo", DOJO);
        done("Dojo");
        assertLeads("Rescue Recruiter");
        follow("Rescue Recruiter", RECRUITER);
        done("rescue");
        assertNothing("the board is right there");
        page("Community Center", "Dojo", true);
        assertNothing("done and claimed");
    }

    @Test
    void picksTheNextOneOnFootAndKeepsIt() {
        feet = board(KeyFaction.BARBARIAN);
        tab("Barbarian", " ✖ Force Rank A", " ✖ Kill Kuudra Basic Tier", " ✖ Ashfang", " ✖ Volcanic Stonefish x1");
        page("Dragontail", "Dojo", false);
        String first = marks().getFirst();
        // 348 blocks on foot, the others 440 and more.
        assertEquals("Volcanic Stonefish", first);
        assertLeads(first);
        follow(first, place(FactionQuest.Category.Fishing, first).point());
    }

    @Test
    void aBossThatIsDeadIsLeftOut() {
        feet = board(KeyFaction.MAGE);
        tab("Mage", " ✖ Bladesoul x2");
        chat("BLADESOUL DOWN!");
        page("Community Center", "Miniboss", false);
        assertLeads("Bladesoul");
        assertEquals(QuestNeeds.State.LATER, card().steps().getFirst().state(), "" + card());
        tab("Mage", " ✖ Bladesoul x2", " ✖ Force Rank A");
        assertLeads("Dojo");
        done("Dojo");
        assertLeads("Bladesoul");
        now = now.plusSeconds(600);
        game.ticks(20);
        follow("Bladesoul", new Vec3(-294.5, 82, -517.5));
        chat("BLADESOUL DOWN!");
        assertLeads("Town Board");
    }

    @Test
    void neverBesideTheRescueGuide() {
        feet = BASTION;
        tab("Mage", " ✖ Force Rank A", " ✖ Rescue Mission");
        done("Dojo");
        assertLeads("Town Board");
        chat(RescuePatterns.RECRUITER.examples().getFirst());
        game.ticks(20);
        assertFalse(marks().contains("Town Board"), "" + marks());
        chat(RescuePatterns.LEFT.examples().getFirst());
        assertLeads("Town Board");
        chat(RescuePatterns.RECRUITER.examples().getFirst());
        done("rescue");
        assertLeads("Town Board");
    }

    @Test
    void theTwoMinutesWaitForARescueMission() {
        feet = BASTION;
        tab("Mage", " ✖ Force Rank A", " ✖ Rescue Mission");
        done("Dojo");
        chat(RescuePatterns.RECRUITER.examples().getFirst());
        game.ticks(3600);
        assertFalse(marks().contains("Town Board"), "" + marks());
        chat(RescuePatterns.TIMEOUT.examples().getFirst());
        assertLeads("Town Board");
        game.ticks(2380);
        assertLeads("Town Board");
        game.ticks(40);
        assertNothing("two minutes from there");
    }

    @Test
    void namesTheOtherOpenPlacesQuietly() {
        settings.set(CrimsonQuests.OTHERS, true);
        feet = board(KeyFaction.BARBARIAN);
        tab("Barbarian", " ✖ Force Rank A", " ✖ Kill Kuudra Basic Tier", " ✔ Moldfin x1", " ✖ Volcanic Stonefish x1");
        game.ticks(40);
        assertNothing("nothing by itself");
        chat("ASHFANG DOWN!");
        page("Dragontail", "Dojo", false);
        assertLeads("Volcanic Stonefish");
        var others = labels(true);
        assertEquals(3, others.size(), "few");
        assertEquals(Set.of("Dojo", "Kuudra"), Set.copyOf(others.subList(0, 2)), "quests first");
        assertNotEquals("Ashfang", others.get(2), "no more reputation today");
        assertEquals(1, game.services().worldShapes().shapes().stream().filter(Shape.Beam.class::isInstance).count());
        feet = DOJO;
        done("Dojo");
        String next = marks().getFirst();
        assertLeads(next);
        assertNotEquals("Dojo", next);
        assertFalse(labels(true).contains("Dojo"));
        settings.set(CrimsonQuests.OTHERS, false);
        assertEquals(List.of(), labels(true));
        assertLeads(next);
        settings.set(CrimsonQuests.OTHERS, true);
        assertEquals(3, labels(true).size());
        warp("mini2B", "crimson_isle");
        now = now.plusSeconds(4000);
        tab("Barbarian", " ✔ Force Rank A", " ✖ Kill Kuudra Basic Tier");
        game.ticks(40);
        assertNothing("another lobby, much later");
    }

    @Test
    void theOtherBossesGoOnceTheyGaveReputation() {
        settings.set(CrimsonQuests.OTHERS, true);
        feet = board(KeyFaction.MAGE);
        tab("Mage", " ✖ Force Rank A");
        for (String boss : List.of("BLADESOUL", "MAGE OUTLAW", "BARBARIAN DUKE X")) chat(boss + " DOWN!");
        now = now.plusSeconds(600);
        game.ticks(20);
        page("Community Center", "Dojo", false);
        assertLeads("Dojo");
        assertEquals(Set.of("Ashfang", "Magma Boss"), Set.copyOf(labels(true)));
    }

    @Test
    void goesAwayWhenNobodyFollows() {
        tab("Mage", " ✖ Force Rank A");
        done("Dojo");
        game.ticks(2380);
        assertLeads("Town Board");
        game.ticks(20);
        assertNothing("two minutes");
        game.ticks(100);
        assertNothing("for good");
    }

    @Test
    void aBossKilledByOthersHandsOverToTheNextQuest() {
        feet = board(KeyFaction.BARBARIAN);
        tab("Barbarian", " ✖ Ashfang x2", " ✖ Bladesoul x2");
        page("Dragontail", "Miniboss", false);
        String first = marks().getFirst();
        game.ticks(2300);
        assertLeads(first);
        chat(first.toUpperCase(java.util.Locale.ROOT) + " DOWN!");
        String second = first.equals("Ashfang") ? "Bladesoul" : "Ashfang";
        assertLeads(second);
        game.ticks(2300);
        assertLeads(second);
        game.ticks(100);
        assertNothing("two minutes from there");
    }

    @Test
    void withoutWaysAMarkIsLeft() {
        learning.close();
        feet = board(KeyFaction.MAGE);
        tab("Mage", " ✖ Force Rank A", " ✖ Kill Kuudra Basic Tier");
        page("Community Center", "Dojo", false);
        assertEquals(List.of("Dojo"), marks(), "the nearest as the crow flies");
        assertEquals(List.of(), way());
        learning = paths.learn(Id.of("test.paths"));
        game.ticks(10);
        assertLeads("Dojo");
        learning.close();
        game.ticks(10);
        assertEquals(List.of("Dojo"), marks());
        assertEquals(List.of(), way());
    }

    @Test
    void offAndANewDayEndIt() {
        tab("Mage", " ✖ Force Rank A", " ✖ Rescue Mission");
        settings.set(CrimsonQuests.LEAD, false);
        done("Dojo");
        assertNothing("off");
        settings.set(CrimsonQuests.LEAD, true);
        assertNothing("until there is news");
        done("rescue");
        assertLeads("Town Board");
        settings.set(CrimsonQuests.LEAD, false);
        assertNothing("off");
        settings.set(CrimsonQuests.LEAD, true);
        tab("Mage", " ✖ Moldfin x1", " ✖ Rescue Mission");
        done("rescue");
        assertLeads("Town Board");
        tab("Mage", " ✖ Flyfish x1", " ✖ Rescue Mission");
        assertNothing("a new day");
    }

    @Test
    void aWarpEndsIt() {
        tab("Mage", " ✖ Force Rank A");
        done("Dojo");
        assertLeads("Town Board");
        warp("mini2B", "crimson_isle");
        tab("Mage", " ✔ Force Rank A");
        game.ticks(40);
        assertNothing("another lobby");
        warp("mini3C", "hub");
        game.ticks(20);
        assertNothing("the Hub");
    }

    private void kuudra(String... more) {
        warp("mini1A", "crimson_isle");
        var quests = new ArrayList<>(List.of(more));
        quests.add(" ✖ Kill Kuudra Basic Tier");
        tab("Mage", quests.toArray(String[]::new));
        warp("mini4D", "kuudra");
        var tier = values.publish(KuudraHealth.TIER);
        tier.set(1L);
        game.accept(new Facts.Chat(GameText.of("KUUDRA DOWN!"), false));
        assertNothing("no board in the Hollow");
        tier.close();
    }

    @Test
    void aFinishedKuudraQuestLeadsOnTheWayBack() {
        kuudra();
        now = now.plusSeconds(300);
        warp("mini1A", "crimson_isle");
        assertNothing("before the tab list");
        tab("Mage", " ✔ Kill Kuudra Basic Tier");
        assertLeads("Town Board");
        warp("mini1A", "crimson_isle");
        tab("Mage", " ✔ Kill Kuudra Basic Tier");
        assertNothing("once");
    }

    @Test
    void muchLaterItDoesNot() {
        kuudra();
        now = now.plusSeconds(700);
        warp("mini1A", "crimson_isle");
        tab("Mage", " ✔ Kill Kuudra Basic Tier");
        assertNothing("they came for something else");
    }

    /** Known ways lead from both boards to each bundled place, which lies at the boss the timers know. */
    @Test
    void waysLeadToEveryPlace() {
        for (var side : List.of(KeyFaction.MAGE, KeyFaction.BARBARIAN)) {
            for (String[] row : RescuePlaces.rows("quest_places")) {
                var to = new Vec3(Integer.parseInt(row[2]) + .5, Integer.parseInt(row[3]), Integer.parseInt(row[4]) + .5);
                if (to.equals(board(side))) continue;
                var way = paths.trail().to(board(side), to);
                assertFalse(way.isEmpty(), row[1]);
                assertTrue(way.points().getLast().distanceTo(to) < 1, row[0] + " " + row[1] + " ends at " + way.points().getLast());
            }
        }
        for (var boss : CrimsonBoss.values()) {
            var place = place(FactionQuest.Category.Miniboss, boss.displayName());
            boss.seed().ifPresent(seed -> assertTrue(seed.distanceTo(place.point()) < 3, boss.name()));
        }
    }

    /** Every fish and item of the board has a place or says why not, and known ways lead to all of them. */
    @Test
    void everyQuestIsKnown() {
        for (String[] row : RescuePlaces.rows("quest_spots")) {
            if (!row[0].equals("quest")) continue;
            var category = FactionQuest.classify(row[1], true);
            var quest = new FactionQuest(category, row[1], 1, 0, FactionQuest.State.TODO);
            assertFalse(QuestPlan.where(quest).isEmpty(), row[1]);
            var places = QuestPlace.of(quest, KeyFaction.MAGE);
            assertEquals(row[1].equals("Sulphur"), places.isEmpty(), row[1]);
            for (var place : places) {
                var way = paths.trail().to(board(KeyFaction.MAGE), place.point());
                assertFalse(way.isEmpty(), place + "");
                assertTrue(way.points().getLast().distanceTo(place.point()) < place.reach(), place + "");
            }
        }
    }

    @Test
    void theWholeBoardInOneRound() {
        feet = board(KeyFaction.MAGE);
        tab("Mage", " ✖ Force Rank A", " ✖ Kada Lead x3", " ✖ Moldfin x1", " ✖ Ashfang", " ✖ Rescue Mission");
        page("Community Center", "Rescue", false);
        var seen = new ArrayList<String>();
        for (int i = 0; i < 4; i++) {
            String name = marks().getFirst();
            seen.add(name);
            follow(name, name.equals("Dojo") ? DOJO : nearest(name));
            assertTrue(values.get(CrimsonQuests.NEXT).isPresent(), "what it needs stays while it is done");
            game.ticks(4000);
            assertNothing("no hurry there");
            feet = feet.add(30, 0, 0);
            game.ticks(20);
            assertNothing("around there");
            switch (name) {
                case "Dojo" -> done("Dojo");
                case "Ashfang" -> { chat("ASHFANG DOWN!"); chat("ASHFANG DOWN!"); }
                default -> {
                    var left = new ArrayList<String>();
                    for (String quest : List.of("Force Rank A", "Kada Lead x3", "Moldfin x1", "Ashfang", "Rescue Mission"))
                        left.add((seen.contains(quest.replaceAll(" x\\d", "")) || quest.startsWith("Force") && seen.contains("Dojo")
                                ? " ✔ " : " ✖ ") + quest);
                    tab("Mage", left.toArray(String[]::new));
                }
            }
        }
        assertEquals(Set.of("Dojo", "Kada Lead", "Moldfin", "Ashfang"), Set.copyOf(seen));
        assertLeads("Rescue Recruiter");
        chat(RescuePatterns.RECRUITER.examples().getFirst());
        assertTrue(values.get(CrimsonQuests.NEXT).isEmpty(), "the mission has its own card");
        done("rescue");
        assertLeads("Town Board");
        assertTrue(values.get(CrimsonQuests.NEXT).isEmpty());
        follow("Town Board", board(KeyFaction.MAGE));
    }

    private Vec3 nearest(String name) {
        return game.services().worldShapes().shapes().stream().filter(Shape.Beam.class::isInstance)
                .map(s -> ((Shape.Beam) s).base()).findFirst().orElseThrow();
    }

    /** The name of the profile comes seconds after the items: the way that began before it stays. */
    @Test
    void theLateProfileDoesNotEndTheWay() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini4C", "SKYBLOCK", null, "crimson_isle", null));
        tab("Mage", " ✖ Force Rank A", " ✖ Slugfish x1");
        game.ticks(40);
        tab("Mage", " ✔ Force Rank A", " ✖ Slugfish x1");
        assertLeads("Town Board");
        chat("You are playing on profile: Apple");
        chat("Profile ID: " + PROFILE);
        assertLeads("Town Board");
    }

    private String panel() {
        var panels = game.services().menuPanels();
        for (int tick = 0; tick < 20; tick++) panels.tick();
        panels.update(new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(160, 80);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test
    void whatLiesAnywhereDoesNotStayForever() {
        feet = board(KeyFaction.MAGE);
        tab("Mage", " ✖ Sulphur x10");
        page("Community Center", "Fetch", false);
        assertEquals("Sulphur", card().quest().name());
        game.ticks(6000);
        assertEquals("Sulphur", card().quest().name());
        game.ticks(6100);
        assertTrue(values.get(CrimsonQuests.NEXT).isEmpty());
    }

    /** Who asked for the way keeps it after a warp, also when it does not come by itself. */
    @Test
    void askedForItGoesOnWithoutTheSetting() {
        settings.set(CrimsonQuests.LEAD, false);
        tab("Mage", " ✖ Force Rank A");
        game.services().modCommands().run("faction force");
        warp("mini7A", "crimson_isle");
        tab("Mage", " ✖ Force Rank A");
        assertEquals("Force Rank A", card().quest().name());
        settings.set(CrimsonQuests.LEAD, true);
        settings.set(CrimsonQuests.LEAD, false);
        assertTrue(values.get(CrimsonQuests.NEXT).isEmpty());
    }

    @Test
    void theListBesideTheBoard() {
        feet = board(KeyFaction.MAGE);
        tab("Mage", " ✖ Force Rank A", " ✖ Sulphur x10", " ✔ Moldfin x1", " ✖ Mana Ray x2");
        game.accept(new Facts.MenuOpened(1, GameText.of("Dojo"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(22, "minecraft:book", null, 1, GameText.of("Ⓢ Force Rank A"),
                List.of()))));
        game.ticks(20);
        String first = marks().getFirst(), text = panel();
        assertTrue(text.contains("Faction quests") && text.contains("Next") && text.contains("Ready")
                && text.contains("Have 1,200 mana"), text);
        var panels = game.services().menuPanels();
        var cards = new java.util.LinkedHashSet<String>();
        for (float y = 0; y < 200; y++) {
            var part = panels.partAt(20, y).orElse(null);
            if (part == null) continue;
            panels.card(part, false, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
            var canvas = new TextCanvas(160, 80);
            panels.hoverDrawList().replay(canvas);
            cards.add(canvas.toString());
            if (canvas.toString().contains("Force rank A")) {
                part.local().orElseThrow().run();
                break;
            }
        }
        assertEquals("Mana Ray", first);
        assertLeads("Dojo");
        assertTrue(cards.stream().anyMatch(c -> c.contains("Master Tao") && c.contains("Reach 800 points")), cards + "");
        game.accept(new Facts.MenuClosed(1));
        page("Community Center", "Some Shop", false);
        assertLeads("Dojo");
        feet = BASTION;
        game.accept(new Facts.MenuOpened(1, GameText.of("Dojo"), 54));
        assertFalse(panel().contains("Faction quests"), "a menu elsewhere with the same name");
    }

    @Test
    void thePlanGoesOnAfterAWarp() {
        feet = board(KeyFaction.MAGE);
        tab("Mage", " ✖ Force Rank A", " ✖ Kill Kuudra Basic Tier");
        page("Community Center", "Dojo", false);
        assertLeads(marks().getFirst());
        kuudra(" ✖ Force Rank A");
        warp("mini7A", "crimson_isle");
        assertNothing("before the tab list");
        tab("Mage", " ✖ Force Rank A", " ✔ Kill Kuudra Basic Tier");
        assertLeads("Dojo");
        warp("mini7A", "hub");
        now = now.plusSeconds(3700);
        warp("mini8A", "crimson_isle");
        tab("Mage", " ✖ Force Rank A", " ✔ Kill Kuudra Basic Tier");
        assertNothing("an hour later they came for something else");
    }

    @Test
    void byCommand() {
        tab("Mage", " ✖ Force Rank A", " ✖ Moldfin x1", " ✖ Sulphur x10");
        feet = BASTION;
        assertTrue(game.services().modCommands().run("faction moldfin").text().contains("Moldfin"));
        assertLeads("Moldfin");
        game.services().modCommands().run("faction next");
        assertLeads("Dojo");
        game.services().modCommands().run("faction sulphur");
        assertNothing("nobody knows a place");
        assertEquals("Sulphur", card().quest().name());
        assertTrue(game.services().modCommands().run("faction stop").text().contains("No more"));
        assertTrue(values.get(CrimsonQuests.NEXT).isEmpty());
        game.services().modCommands().run("faction");
        assertLeads(marks().getFirst());
    }

    /** The marks without the line. */
    private void assertWaits(String name) {
        assertEquals(List.of(), way());
        assertEquals(List.of(name), marks());
        assertEquals(1, game.services().worldShapes().shapes().stream().filter(Shape.Beam.class::isInstance).count());
    }

    @Test
    void aLineAskedForGoesFirst() {
        var asked = new AskedWays(game);
        warp("mini2B", "crimson_isle");
        feet = board(KeyFaction.BARBARIAN);
        tab("Barbarian", " ✖ Force Rank A", " ✖ Kill Kuudra Basic Tier", " ✖ Ashfang", " ✖ Volcanic Stonefish x1");
        page("Dragontail", "Dojo", false);
        assertLeads("Volcanic Stonefish");
        var others = labels(true);
        var guide = new AskedLine(game);
        guide.set(false);
        assertLeads("Volcanic Stonefish");
        guide.set(true);
        assertWaits("Volcanic Stonefish");
        assertEquals(others, labels(true));
        int before = asked.count;
        feet = BASTION;
        // Longer than the guide waits for somebody who does not follow it.
        game.ticks(3000);
        assertWaits("Volcanic Stonefish");
        assertEquals(before, asked.count, "no way that is not drawn");
        guide.set(false);
        assertLeads("Volcanic Stonefish");
        assertTrue(((Shape.Guide) way().getFirst()).to().distanceTo(BASTION) < 8, "from where the player is now");
        game.ticks(2300);
        assertLeads("Volcanic Stonefish");
        game.ticks(100);
        assertNothing("two minutes from there");
    }

    @Test
    void whatHappensWhileItWaits() {
        var guide = new AskedLine(game);
        guide.set(true);
        tab("Barbarian", " ✖ Ashfang x2", " ✖ Bladesoul x2");
        feet = board(KeyFaction.BARBARIAN);
        page("Dragontail", "Miniboss", false);
        String first = marks().getFirst(), second = first.equals("Ashfang") ? "Bladesoul" : "Ashfang";
        assertWaits(first);
        chat(first.toUpperCase(java.util.Locale.ROOT) + " DOWN!");
        assertWaits(second);
        guide.set(false);
        assertLeads(second);
        warp("mini2B", "crimson_isle");
        guide.set(true);
        tab("Mage", " ✖ Force Rank A", " ✖ Rescue Mission");
        feet = DOJO;
        done("Dojo");
        assertWaits("Town Board");
        feet = board(KeyFaction.MAGE);
        game.ticks(10);
        assertNothing("there is there");
        guide.set(false);
        game.ticks(10);
        assertNothing("for good");
        feet = DOJO;
        done("rescue");
        assertLeads("Town Board");
        guide.set(true);
        warp("mini3C", "crimson_isle");
        tab("Mage", " ✔ Force Rank A");
        guide.set(false);
        game.ticks(20);
        assertNothing("a warp ends it");
    }
}
