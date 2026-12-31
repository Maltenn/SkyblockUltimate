package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class CarnivalTest {
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-22T23:59:30Z");
    private ReplayHarness game;
    private Values values;
    private final List<String> events = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private static final String START = "[NPC] Carnival Cowboy: Good luck, pal!";
    private static final String DONE = "Shoot 60 Zombies in a single game of Zombie Shootout.";

    @BeforeEach void setup() {
        game = ReplayHarness.withServices(folder, () -> now, f -> f.id().value().equals("everyday.carnival"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.session().values();
        perk(true);
        game.services().triggers().listenAll((id, fields) -> events.add(id.value()));
        values.observe(ValueKey.of("sbu.alert.line",String.class), v -> v.ifPresent(lines::add));
        island("hub");
        profile("Apple",1);
    }

    private void perk(boolean active) {
        var term = Election.Term.at(now);
        game.election(Optional.of(new Election.Snapshot("Foxy", "", active ? List.of(new Election.Perk("Chivalrous Carnival", "")) : List.of(),
                Optional.empty(), term.year(), now, List.of(), term.open(now))));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void island(String mode) { game.accept(new Facts.Location("mini1A","SKYBLOCK",null,mode,null)); }
    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text),false)); }
    private void board(String... rows) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(rows).map(GameText::of).toList()));
    }
    private void advance(long seconds) { now = now.plusSeconds(seconds); game.ticks((int)seconds * 20); }
    private void shooting() {
        board("⏣ Carnival","Zombie Shootout","Score: 2,300 (+120)","Kills: 41","Accuracy: 82%","Time Left: 20");
    }

    @AfterEach void healthy() { assertEquals(List.of(),game.errors()); }

    @Test void shootoutAndResult() {
        board("⏣ Carnival");
        chat(START);
        shooting();
        String card = values.get(Carnival.CARD).orElseThrow().toString();
        for (var text : List.of("Score","2,300 · 23 tokens","Kills","41 · 82% hit")) assertTrue(card.contains(text),card);
        chat(DONE);
        chat(DONE);
        chat("                             Zombie Shootout");
        assertEquals(List.of("carnival.game_started","carnival.goal_done","carnival.game_ended"),events);
        assertEquals(List.of("Goal done: Shoot 60 Zombies"),lines);
        assertTrue(values.get(Carnival.RECENT).orElseThrow());
        assertTrue(values.get(Carnival.CARD).orElseThrow().toString().contains("New best"));
        advance(8);
        assertTrue(values.get(Carnival.CARD).isEmpty());
        shooting();
        assertEquals(3,events.size());
    }

    @Test void warpBaseline() {
        board("⏣ Carnival");
        shooting();
        island("dynamic");
        chat(START);
        chat(DONE);
        shooting();
        assertTrue(values.get(Carnival.CARD).isEmpty());
        island("hub");
        shooting();
        advance(1);
        assertEquals(List.of("carnival.game_started"),events);
        assertTrue(lines.isEmpty());
        assertEquals(2300L,values.get(Carnival.SCORE).orElseThrow());
    }

    @Test void quietAndInactive() {
        board("⏣ Carnival");
        assertTrue(values.get(Carnival.CARD).isEmpty());
        assertTrue(values.get(Carnival.GAME).isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        perk(false);
        board("⏣ Village");
        shooting();
        chat(START);
        advance(5);
        assertTrue(values.get(Carnival.ACTIVE).isEmpty());
        assertTrue(events.isEmpty());
        assertTrue(lines.isEmpty());
    }

    @Test void ticketsOncePerProfileAndUtcDay() {
        board("⏣ Village");
        board("⏣ Carnival");
        board("⏣ Village");
        board("⏣ Carnival");
        assertEquals(List.of("carnival.tickets_ready"),events);
        chat("You claimed Carnival Ticket x25!");
        assertTrue(values.get(Carnival.TICKETS_CLAIMED_TODAY).orElseThrow());
        profile("Pear",2);
        assertFalse(values.get(Carnival.TICKETS_CLAIMED_TODAY).orElseThrow());
        profile("Apple",1);
        assertTrue(values.get(Carnival.TICKETS_CLAIMED_TODAY).orElseThrow());
        advance(31);
        board("⏣ Village");
        board("⏣ Carnival");
        assertEquals(2,events.size());
        assertEquals(2,lines.size());
    }

    @Test void menuBaseline() {
        shooting();
        game.accept(new Facts.MenuOpened(1,GameText.of("Carnival Goals"),54));
        var items = new ArrayList<SlotItem>();
        for (var goal : CarnivalGoals.Goal.values()) {
            var text = CarnivalPatterns.GOAL_LORE.examples().stream().filter(goal.sentence::startsWith).findFirst().orElseThrow();
            items.add(new SlotItem(items.size(),goal.game.item,null,1,GameText.of("Goal"),
                    List.of(GameText.of(text),GameText.of(items.size()<3 ? "COMPLETE" : "INCOMPLETE"))));
        }
        game.accept(new Facts.MenuContents(1,items));
        assertEquals(12L,values.get(Carnival.GOALS_LEFT).orElseThrow());
        assertTrue(values.get(Carnival.CARD).isEmpty());
        assertTrue(lines.isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test void watchesStayWithCurrentGame() {
        var mobs = game.session().mobs();
        board("⏣ Carnival");
        assertFalse(mobs.wanted());
        chat(START);
        assertEquals(Set.of("minecraft:zombie"),mobs.watchedBodies());
        assertEquals(Set.of("minecraft:redstone_lamp"),mobs.watchedBlocks());
        board("⏣ Carnival","Fruit Digging","Score: 500");
        game.ticks(4);
        assertTrue(mobs.wanted());
        assertTrue(mobs.watchedBodies().isEmpty());
        assertTrue(mobs.watchedBlocks().isEmpty());
        assertFalse(game.services().worldShapes().shapes().isEmpty());
        board("⏣ Carnival","Catch a Fish","Catch Streak: 3");
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(mobs.wanted());
        board("⏣ Carnival");
        advance(3);
        assertFalse(mobs.wanted());
        assertEquals(1, Collections.frequency(events,"carnival.game_ended"));
        chat(START);
        perk(false);
        assertFalse(mobs.wanted());
        assertEquals(1, Collections.frequency(events,"carnival.game_ended"));
    }

    @Test void wikiSignalsAndPersonalBest() {
        shooting();
        chat("  Zombie Shootout game complete");
        assertTrue(values.get(Carnival.RECENT).orElseThrow());
        assertEquals(2300L,values.get(Carnival.BEST).orElseThrow());
        chat(START);
        assertEquals(2300L,values.get(Carnival.BEST).orElseThrow());
        chat("  CARNIVAL GOALS COMPLETE");
        chat(DONE);
        assertFalse(events.contains("carnival.goal_done"));
        board("⏣ Village");
        assertTrue(values.get(Carnival.CARD).isEmpty());
        assertFalse(game.session().mobs().wanted());
    }

    /** Turning the built-in alert off is what a player with an own rule for it does. */
    @Test void ticketsStillFireForOwnRulesWithTheLineOff() {
        game.kernel().settings().set(Carnival.SHOW_TICKETS, false);
        board("⏣ Village");
        board("⏣ Carnival");
        assertEquals(List.of("carnival.tickets_ready"), events);
        assertTrue(lines.isEmpty());
    }

    private void dig(int x, int z) {
        game.kernel().events().post(new io.github.maltenn.skyblockultimate.api.world.BlockChanged("minecraft:sand",
                "minecraft:sandstone", new io.github.maltenn.skyblockultimate.api.world.Vec3(x, 72, z), now.toEpochMilli()));
    }

    private List<String> labels() {
        game.ticks(4);
        return game.services().worldShapes().shapes().stream()
                .filter(io.github.maltenn.skyblockultimate.api.world.Shape.Label.class::isInstance)
                .map(s -> ((io.github.maltenn.skyblockultimate.api.world.Shape.Label) s).text()).toList();
    }

    @Test void fruitCluesStandWhereYouDug() {
        board("⏣ Carnival");
        chat("[NPC] Carnival Pirateman: Good luck, matey!");
        dig(-109, 22);
        chat("MINES! There are 2 bombs hidden nearby.");
        assertTrue(labels().contains("2 bombs"), labels().toString());
        dig(-107, 24);
        chat("TREASURE! There is an Apple nearby.");
        dig(-111, 20);
        chat("ANCHOR! There are no fruits nearby!");
        for (String text : List.of("2 bombs", "Apple", "no fruit")) assertTrue(labels().contains(text), text + labels());
        assertEquals(1, labels().stream().filter(t -> t.endsWith("% bomb") || t.contains("% bomb ")).count());
        game.kernel().settings().set(Carnival.SHOW_FRUIT_LABELS, false);
        game.kernel().settings().set(Carnival.SHOW_FRUIT_SOLVER, false);
        assertTrue(labels().isEmpty(), labels().toString());
    }

    @Test void hiddenPartsReadNothing() {
        var settings = game.kernel().settings();
        settings.set(Carnival.SHOW_SHOOTOUT, false);
        settings.set(Carnival.SHOW_FISH, false);
        board("⏣ Carnival");
        chat(START);
        assertFalse(game.session().mobs().wanted());
        settings.set(Carnival.SHOW_SHOOTOUT, true);
        assertTrue(game.session().mobs().wanted());
        board("⏣ Carnival","Catch a Fish","Catch Streak: 3");
        assertFalse(game.session().mobs().wanted());
        settings.set(Carnival.SHOW_GOAL_LINE, false);
        shooting();
        chat(DONE);
        assertTrue(events.contains("carnival.goal_done"));
        assertTrue(lines.isEmpty());
    }
}
