package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PackmasterTest {
    private static final List<String> TYPES = List.of("Warrior", "Ranger", "Howling", "Explosive");
    @TempDir Path folder;
    private long now = 10_000;
    private ReplayHarness game;
    private Values values;
    private final OpenView view = new OpenView();
    private String owner = "Me's SLAYER BOSS";
    private String boss = "☠ Packmaster Soul 60M/60M❤";
    private String state = "03:58";
    private final List<Map<String, Object>> possessed = new ArrayList<>(), open = new ArrayList<>();

    private void setup(String quest) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().getFirst());
        values = game.kernel().services().get(Values.class);
        game.services().setVisibleBlocks(view);
        game.kernel().settings().set(BossHighlight.BOX, true);
        game.services().triggers().listen(Id.of("slayer.packmaster_possessed"), possessed::add);
        game.services().triggers().listen(Id.of("slayer.packmaster_vulnerable"), open::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        quest(quest);
    }

    private void quest(String quest) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slayer Quest"),
                GameText.of(quest), GameText.of("Slay the boss!"))));
    }

    @AfterEach
    void clean() {
        if (game != null) assertEquals(List.of(), game.errors());
    }

    /** The four chiefs stand at x 0, 4, 8 and 12; the boss's tags float at {@code x}, over a body or not. */
    private void read(double x, boolean body) {
        var seen = new ArrayList<SeenEntity>();
        for (int i = 0; i < TYPES.size(); i++) {
            seen.add(new SeenEntity(10 + i, SeenEntity.MOB, null, 4 * i, 64, 0, .6, .85));
            seen.add(tag(20 + i, "☠ " + TYPES.get(i) + " Wolf 3M/3M❤", 4 * i, 65.2));
            seen.add(tag(30 + i, owner, 4 * i, 64.9));
        }
        if (body) seen.add(new SeenEntity(1, SeenEntity.MOB, null, x, 64, 0, .6, .85));
        seen.add(tag(2, boss, x, 65.9));
        seen.add(tag(3, owner, x, 65.6));
        seen.add(tag(4, state, x, 65.3));
        game.accept(new Facts.Entities("Me", 0, 64, 5, seen));
        now += 200;
    }

    private static SeenEntity tag(int id, String text, double x, double y) {
        return new SeenEntity(id, SeenEntity.NAME_TAG, text, x, y, 0, .5, 1.975);
    }

    private List<Shape.Label> marks() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(Shape.Label.class::cast).filter(l -> l.text().equals("Possessed")).toList();
    }

    private String card() {
        return SlayerTracker.content(values).toString();
    }

    @Test
    void theWolfRepellentIsMutedOnlyDuringAWolfQuest() {
        setup("Voidgloom Seraph IV");
        var rules = new ArrayList<Sounds.Exact>();
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public boolean quietAvailable() { return true; }
            @Override public Subscription watch(Set<String> ids) { return () -> {}; }
            @Override public Subscription quiet(Sounds.Exact rule) {
                rules.add(rule);
                return () -> assertTrue(rules.remove(rule));
            }
        });
        var settings = game.kernel().settings();
        settings.set(Packmaster.MUTE_REPELLENT, true);
        assertEquals(List.of(), rules, "another quest");
        quest("Sven Packmaster V");
        assertEquals(Packmaster.REPELLENT, rules);
        settings.set(Packmaster.MUTE_REPELLENT, false);
        assertEquals(List.of(), rules);
        settings.set(Packmaster.MUTE_REPELLENT, true);
        assertEquals(Packmaster.REPELLENT, rules);
        quest("Voidgloom Seraph IV");
        assertEquals(List.of(), rules);

        var whoosh = Packmaster.REPELLENT.getFirst();
        assertEquals(0, whoosh.gapMs(), "muted, not thinned out");
        assertTrue(whoosh.matches(1, 113 / 63f));
        assertFalse(whoosh.matches(1, 1), "a thrown trident sounds as always");
        assertTrue(Packmaster.REPELLENT.getLast().matches(.5f, 100 / 63f));
    }

    @Test
    void theChiefsAreNotTheBoss() {
        setup("Sven Packmaster V");
        boss = "☠ Packmaster Soul 48M/60M❤";
        state = "Vulnerable (2s) 1 03:18";
        read(20, true);
        assertEquals(48_000_000L, values.get(BossHighlight.HEALTH).orElseThrow());
        assertEquals("03:18", values.get(BossHighlight.TIMER).orElseThrow());
        assertEquals(1L, values.get(Packmaster.FRENZY).orElseThrow());
        assertEquals(2L, values.get(Packmaster.SECONDS).orElseThrow());
        assertEquals(List.of(Map.of("seconds", 2L, "protected", 0L)), open);
        assertTrue(card().contains("Hit the boss"));
        assertTrue(card().contains("1/3"));
        assertFalse(game.alerts().stream().anyMatch(a -> a.contains("Hit the boss")), "off until asked for");
        state = "Vulnerable (5s) Protected (80%) 03:12";
        read(20, true);
        assertTrue(card().contains("5s · 80% protected"));
        assertEquals(1, open.size());
    }

    @Test
    void theTagOverAWolfNamesIt() {
        setup("Sven Packmaster V");
        read(20, true);
        assertEquals("seen", values.get(Packmaster.STATE).orElseThrow());
        assertTrue(marks().isEmpty());
        read(8.9, false);
        assertEquals("possessing", values.get(Packmaster.STATE).orElseThrow());
        assertTrue(marks().isEmpty(), "one look is not enough");
        read(8.9, false);
        assertEquals("Howling Wolf", values.get(Packmaster.WOLF).orElseThrow());
        assertEquals(8, marks().getFirst().position().x());
        assertFalse(marks().getFirst().throughWalls());
        // Straight above it the reader gives the wolf's body the boss's name.
        read(8, false);
        assertEquals("Howling Wolf", values.get(Packmaster.WOLF).orElseThrow());
        assertEquals(60_000_000L, values.get(BossHighlight.HEALTH).orElseThrow());
        assertEquals(List.of(Map.of("wolf", "Howling Wolf")), possessed);
        assertTrue(card().contains("Howling Wolf"));
        // One glance past another wolf does not move the mark, staying there does.
        read(4, false);
        assertEquals("Howling Wolf", values.get(Packmaster.WOLF).orElseThrow());
        for (int i = 0; i < 4; i++) read(4, false);
        assertEquals("Ranger Wolf", values.get(Packmaster.WOLF).orElseThrow());
        read(5.5, true);
        assertTrue(values.get(Packmaster.WOLF).isEmpty());
        assertTrue(marks().isEmpty());
        game.kernel().settings().set(Packmaster.MARK, false);
        read(4, false);
        read(4, false);
        assertEquals("Ranger Wolf", values.get(Packmaster.WOLF).orElseThrow());
        assertTrue(marks().isEmpty());
    }

    @Test
    void attacksOfAPossessedWolfCountToo() {
        setup("Sven Packmaster V");
        read(30, true);
        for (int i = 0; i < 4; i++) read(30, false);
        assertTrue(values.get(Packmaster.WOLF).isEmpty());
        // One spit is any Ranger Wolf, three in a row are not.
        sound("llama.spit", 4);
        read(30, false);
        assertTrue(values.get(Packmaster.WOLF).isEmpty());
        sound("llama.spit", 4);
        sound("llama.spit", 4);
        assertDoesNotThrow(() -> read(30, false));
        read(30, false);
        assertTrue(values.get(Packmaster.WOLF).isEmpty() || values.get(Packmaster.WOLF).get().equals("Ranger Wolf"));
        sound("evoker_fangs.attack", 8);
        sound("evoker_fangs.attack", 8);
        read(30, false);
        assertEquals("Howling Wolf", values.get(Packmaster.WOLF).orElseThrow());
    }

    private void sound(String id, double x) {
        game.kernel().events().post(new SoundHeard("minecraft:entity." + id, 1, 1, new Vec3(x, 64, 0), false, now));
    }

    @Test
    void soulsAddUpAndAnExplosionRulesOut() {
        var fight = new PackFight(box -> true);
        var body = new io.github.maltenn.skyblockultimate.api.world.Box(new Vec3(-.3, 64, -.3), new Vec3(.3, 65, .3));
        var none = java.util.OptionalLong.empty();
        var wolf = new io.github.maltenn.skyblockultimate.api.world.Mob(5, "Explosive Wolf",
                java.util.OptionalInt.empty(), none, none, false, java.util.Optional.of("Me"), true,
                List.of("☠ Explosive Wolf"), new Vec3(0, 64, 0), java.util.Optional.of(body));
        var soul = new io.github.maltenn.skyblockultimate.api.world.Mob(6, PackFight.SOUL,
                java.util.OptionalInt.empty(), java.util.OptionalLong.of(30), java.util.OptionalLong.of(60), true,
                java.util.Optional.of("Me"), true, List.of("☠ Packmaster Soul"), new Vec3(9, 66, 0), java.util.Optional.empty());
        assertTrue(fight.read(List.of(wolf), 0).isEmpty());
        assertEquals(2, fight.read(List.of(wolf, soul), 0).orElseThrow().phase());
        for (int i = 0; i < 3; i++) fight.souls(new Vec3(0, 64.5, 1), 2);
        fight.souls(new Vec3(0, 64.5, 1), 1);
        assertTrue(fight.read(List.of(wolf, soul), 200).orElseThrow().target().isEmpty());
        for (int i = 0; i < 4; i++) fight.souls(new Vec3(0, 64.5, 1), 2);
        assertEquals("Explosive", fight.read(List.of(wolf, soul), 400).orElseThrow().target().orElseThrow().type());
        fight.sound("minecraft:entity.generic.explode", new Vec3(0, 64, 1), 600);
        assertTrue(fight.read(List.of(wolf, soul), 600).orElseThrow().target().isEmpty());
        assertTrue(fight.read(List.of(wolf), 2000).isPresent(), "a tag that blinks does not end the fight");
        assertTrue(fight.read(List.of(wolf), 9000).isEmpty());
    }

    @Test
    void particlesAreOnlyHeardWhileTheBossIsOut() {
        setup("Sven Packmaster V");
        read(30, true);
        var soul = new ParticleSent("minecraft:soul", new Vec3(0, 64.5, 0), new Vec3(0, 0, 0), 2, false, now);
        for (int i = 0; i < 5; i++) game.kernel().events().post(soul);
        read(30, false);
        assertTrue(values.get(Packmaster.WOLF).isEmpty());
        for (int i = 0; i < 5; i++) game.kernel().events().post(soul);
        read(30, false);
        assertEquals("Warrior Wolf", values.get(Packmaster.WOLF).orElseThrow());
    }

    @Test
    void lowerTiersShowBloodfrenzyAndWarnOnce() {
        setup("Sven Packmaster IV");
        game.kernel().settings().set(Packmaster.FRENZY_ALERT, 3L);
        boss = "☠ Sven Packmaster IV 8M/10M❤";
        state = "4 03:30";
        read(20, true);
        read(20, true);
        assertTrue(card().contains("Bloodfrenzy"));
        assertTrue(values.get(Packmaster.STATE).isEmpty());
        assertEquals(1, game.said().stream().filter(a -> a.toString().contains("Bloodfrenzy 4")).count());
        state = "03:20";
        read(20, true);
        assertFalse(card().contains("Bloodfrenzy"));
    }

    /** One line at a time: to the boss while it has a body, to its wolf once that is sure. */
    @Test
    void theLineToTheBossFollowsItIntoTheWolf() {
        setup("Sven Packmaster V");
        read(20, true);
        assertTrue(leads().isEmpty(), "off until asked for");
        game.kernel().settings().set(BossHighlight.LINE, true);
        read(20, true);
        assertEquals(List.of(20.0), leads());
        for (int i = 0; i < 3; i++) read(8, false);
        assertEquals(List.of(8.0), leads());
        long boxes = game.services().worldShapes().shapes().stream().filter(Shape.Outline.class::isInstance)
                .map(Shape.Outline.class::cast).filter(o -> o.box().center().x() == 8).count();
        assertEquals(1, boxes, "not a second box for the boss");
        view.wall = true;
        read(8, false);
        assertTrue(leads().isEmpty(), "not to a wolf behind a wall");
    }

    /** The name tag, the particles and the attacks of a wolf behind a wall reach the game, not the player's eyes. */
    @Test
    void aWolfBehindAWallIsNeitherMarkedNorNamed() {
        setup("Sven Packmaster V");
        view.wall = true;
        read(20, true);
        read(8, false);
        for (int i = 0; i < 5; i++) {
            game.kernel().events().post(new ParticleSent("minecraft:soul", new Vec3(8, 64.5, 0), new Vec3(0, 0, 0), 2, false, now));
            sound("evoker_fangs.attack", 8);
            read(8, false);
        }
        assertEquals("possessing", values.get(Packmaster.STATE).orElseThrow());
        assertTrue(values.get(Packmaster.WOLF).isEmpty(), "not on the card and not as a value");
        assertTrue(marks().isEmpty());
        assertEquals(List.of(), possessed);
        view.wall = false;
        read(8, false);
        read(8, false);
        assertEquals("Howling Wolf", values.get(Packmaster.WOLF).orElseThrow());
        view.wall = true;
        read(8, false);
        assertEquals("Howling Wolf", values.get(Packmaster.WOLF).orElseThrow(), "a tree in between for a moment");
        for (int i = 0; i < 6; i++) read(8, false);
        assertTrue(values.get(Packmaster.WOLF).isEmpty());
        assertTrue(marks().isEmpty());
        view.wall = false;
        for (int i = 0; i < 2; i++) read(8, false);
        assertEquals("Howling Wolf", values.get(Packmaster.WOLF).orElseThrow());
        assertEquals(1, marks().size());
    }

    private List<Double> leads() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Lead.class::isInstance)
                .map(s -> ((Shape.Lead) s).to().x()).toList();
    }

    /** The count follows a high stack back down, and a new rise warns again. The end of the fight clears it. */
    @Test
    void bloodfrenzyWarnsAgainAfterItFell() {
        setup("Sven Packmaster V");
        game.kernel().settings().set(Packmaster.FRENZY_ALERT, 5L);
        for (String next : List.of("Vulnerable (2s) 4 03:18", "6 03:17", "7 03:16", "Protected (80%) 03:15", "5 03:10")) {
            state = next;
            read(20, true);
        }
        assertEquals(List.of("Bloodfrenzy 6", "Bloodfrenzy 5"), game.said().stream().map(Object::toString)
                .filter(a -> a.contains("Bloodfrenzy")).map(a -> a.replaceAll(".*(Bloodfrenzy \\d+).*", "$1")).toList());
        now += 5000;
        game.accept(new Facts.Entities("Me", 0, 64, 5, List.of()));
        assertTrue(values.get(Packmaster.FRENZY).isEmpty());
    }

    @Test
    void anotherPlayersFightStaysQuiet() {
        owner = "Someone's SLAYER BOSS";
        setup("Sven Packmaster V");
        read(20, true);
        read(8, false);
        read(8, false);
        assertTrue(values.get(Packmaster.STATE).isEmpty());
        assertTrue(values.get(BossHighlight.HEALTH).isEmpty());
        assertTrue(marks().isEmpty());
    }
}
