package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaRare.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.EntityAttacked;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DianaRareTest {
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;
    private int x;
    private final List<Map<String, Object>> ended = new ArrayList<>();
    private final List<Map<String, Object>> seen = new ArrayList<>();
    private final List<Map<String, Object>> owners = new ArrayList<>();
    private final List<Map<String, Object>> digs = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.diana_rare"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only).showNotices();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(x, 64, 0)); }
        });
        game.services().triggers().listen(ENDED, ended::add);
        game.services().triggers().listen(SEEN, seen::add);
        game.services().triggers().listen(DECIDED, owners::add);
        game.services().triggers().listen(DUG, digs::add);
        DianaHunter.remember(values);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "hub");
        scan();
    }

    private void location(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/17/26 " + server))));
    }

    private void scan(SeenEntity... rows) {
        game.accept(new Facts.Entities("Me", x, 64, 0, List.of(rows)));
        for (Shape shape : shapes()) {
            if (shape instanceof Shape.Outline o) assertFalse(o.throughWalls());
            else assertFalse(assertInstanceOf(Shape.Label.class, shape).throughWalls());
        }
    }

    private SeenEntity body() { return new SeenEntity(1, SeenEntity.MOB, "", 3, 64, 0, .6, 2); }

    private SeenEntity tag(String name) {
        return new SeenEntity(2, SeenEntity.NAME_TAG, "[Lv90] " + name + " 12.4M/40M❤", 3, 66, 0, .5, 1);
    }

    private void dig(String name) {
        game.accept(new Facts.Chat(GameText.of("Oh dear! You dug out a " + name + "!"), false, List.of()));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private String hud() {
        game.hud().setExpanded(true);
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertFalse(game.alerts().stream().anyMatch(s -> s.startsWith("chat ")));
    }

    @Test
    void ringAroundTheNearest() {
        scan(body(), tag("Minos Inquisitor"));
        assertTrue(shapes().stream().noneMatch(Shape.Round.class::isInstance));
        settings.set(LOOTSHARE_RING, true);
        assertEquals(30, assertInstanceOf(Shape.Round.class, shapes().getFirst()).radius());
        settings.set(LOOTSHARE_RING, false);
    }

    /** The tag stays about a second after the body, first with the old health and then with none. */
    @Test
    void theTagOfTheDeadOneIsNoOtherMob() {
        dig("Minos Inquisitor");
        scan(body(), tag("Minos Inquisitor"));
        now = 1100;
        game.ticks(11);
        assertEquals(1, seen.size());
        var before = game.alerts();
        scan(new SeenEntity(1, SeenEntity.DEAD, "", 3, 64, 0, 0, 0), tag("Minos Inquisitor"));
        scan(new SeenEntity(2, SeenEntity.NAME_TAG, "[Lv90] Minos Inquisitor 0/40M❤", 3, 66, 0, .5, 1));
        assertEquals(1, ended.size());
        assertEquals(1, seen.size(), seen.toString());
        assertEquals(before, game.alerts());
    }

    @Test
    void localDigThroughDeath() {
        dig("Minotaur");
        dig("Minos Inquisitor");
        assertTrue(hud().contains("Waiting for mob"));
        assertEquals(List.of(Map.of("kind", "minos_inquisitor")), digs);
        scan(body(), tag("Ancient Minos Inquisitor"));
        assertEquals("maybe", values.get(OWNER).orElseThrow());
        assertEquals(List.of(Map.of("kind", "minos_inquisitor", "owner", "maybe",
                "distance", 3L, "health", 12_400_000L)), seen);
        now = 1100;
        game.ticks(11);
        assertEquals("own", values.get(OWNER).orElseThrow());
        assertEquals(List.of(Map.of("kind", "minos_inquisitor", "owner", "own")), owners);
        assertEquals(List.of("title Minos Inquisitor!", "sound MOB"), game.alerts());
        assertTrue(values.get(LINE).isEmpty());
        assertEquals(2, shapes().size());
        var box = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertEquals(0xFF7AA2F7, box.argb());
        assertFalse(box.throughWalls());
        assertFalse(box.filled());
        assertEquals(new Shape.Label(new Vec3(3, 66.6, 0), "Minos Inquisitor · 12.4M/40M",
                box.argb(), false, false), shapes().getLast());
        assertTrue(hud().contains("12.4M/40M"));
        settings.set(ALERT_END, true);
        scan(new SeenEntity(1, SeenEntity.DEAD, "", 3, 64, 0, 0, 0));
        assertEquals(List.of(Map.of("kind", "minos_inquisitor", "owner", "own",
                "outcome", "killed", "seconds", 1L)), ended);
        assertEquals("Inquisitor killed", values.get(LINE).orElseThrow());
        assertEquals(1L, values.get(KILLS).orElseThrow());
        assertTrue(values.get(KIND).isEmpty());
        assertTrue(shapes().isEmpty());
        assertTrue(hud().contains("Killed"));
        now += 10_000;
        scan();
        assertFalse(hud().contains("Rare mob"));
    }

    private void enter(String profile, String id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + profile), false, List.of()));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + id), false, List.of()));
    }

    @Test
    void sessionCountsOutliveAWarpButNotTheProfile() {
        String mango = "11111111-1111-1111-1111-111111111111", kiwi = "22222222-2222-2222-2222-222222222222";
        enter("Mango", mango);
        dig("Manticore");
        scan(body(), tag("Manticore"));
        now = 1100;
        game.ticks(11);
        kill();
        game.warp("mini2B", "hub", "Mango", mango);
        scan();
        assertEquals(1L, values.get(OWN).orElseThrow());
        assertEquals(1L, values.get(KILLS).orElseThrow());
        assertTrue(values.get(KIND).isEmpty());
        game.warp("mini3C", "hub", "Kiwi", kiwi);
        scan();
        assertEquals(0L, values.get(OWN).orElseThrow());
        dig("Sphinx");
        settings.set(Setting.toggle("world.diana_rare.enabled", true), false);
        game.kernel().features().refresh();
        settings.set(Setting.toggle("world.diana_rare.enabled", true), true);
        game.kernel().features().refresh();
        assertEquals(0L, values.get(OWN).orElseThrow());
    }

    @Test
    void nearbyOnceAndImmediateSettings() {
        scan(body(), tag("Manticore"));
        assertEquals("Manticore nearby", values.get(LINE).orElseThrow());
        assertTrue(game.alerts().isEmpty());
        assertEquals(0xFFE0AF68, ((Shape.Outline) shapes().getFirst()).argb());
        x = 40;
        scan(body(), tag("Manticore"));
        assertTrue(shapes().isEmpty());
        game.ticks(45);
        x = 0;
        scan(body(), tag("Manticore"));
        assertTrue(values.get(LINE).isEmpty());
        assertEquals(1, seen.size());
        settings.set(OUTLINE, false);
        assertEquals(1, shapes().size());
        settings.set(COLOR_OTHER, "112233");
        assertEquals(0xFF112233, ((Shape.Label) shapes().getFirst()).argb());
        settings.set(OTHERS, false);
        assertTrue(shapes().isEmpty());
        assertFalse(hud().contains("Rare mob"));
        settings.set(OTHERS, true);
        assertFalse(shapes().isEmpty());
        settings.set(Setting.toggle("world.diana_rare.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(shapes().isEmpty());
        assertFalse(game.session().mobs().wanted());
    }

    @Test
    void tagOnlyAndExtraNames() {
        scan(tag("Ancient Gorgon"));
        assertTrue(shapes().isEmpty());
        settings.set(EXTRA_NAMES, "gorgon");
        assertEquals("other_rare", values.get(KIND).orElseThrow());
        assertEquals(1, shapes().size());
        assertInstanceOf(Shape.Label.class, shapes().getFirst());
        scan();
        assertTrue(shapes().isEmpty());
        now = 5100;
        game.ticks(11);
        assertEquals("gone", ended.getFirst().get("outcome"));
    }

    @Test
    void settingsAndServerReset() {
        settings.set(TITLE, false);
        settings.set(SOUND, false);
        dig("Sphinx");
        assertEquals("Sphinx!", values.get(LINE).orElseThrow());
        assertTrue(game.alerts().isEmpty());
        scan(body(), tag("Sphinx"));
        location("mini3C", "hub");
        assertEquals("reset", ended.getFirst().get("outcome"));
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(KIND).isEmpty());
        scan(tag("Gorgon"));
        settings.set(EXTRA_NAMES, "Gorgon");
        assertFalse(shapes().isEmpty());
        settings.set(EXTRA_NAMES, "");
        assertTrue(values.get(KIND).isEmpty());
        assertTrue(shapes().isEmpty());
    }

    @Test
    void releasesDemandWhenInactive() {
        assertTrue(game.session().mobs().wanted());
        var ritual = values.publish(ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class));
        ritual.set(false);
        assertFalse(game.session().mobs().wanted());
        dig("Sphinx");
        scan(body(), tag("Sphinx"));
        assertTrue(values.get(OWN).isEmpty());
        assertTrue(shapes().isEmpty());
        ritual.set(true);
        assertTrue(game.session().mobs().wanted());
        location("mini2B", "garden");
        assertFalse(game.session().mobs().wanted());
        dig("Sphinx");
        assertTrue(digs.isEmpty());
        assertTrue(game.alerts().isEmpty());
    }

    private void attack() {
        game.kernel().events().post(new EntityAttacked(1, new Vec3(3, 64, 0), now));
    }

    private SeenEntity splash(int id, String amount) {
        return new SeenEntity(id, SeenEntity.NAME_TAG, amount, 3, 65, 0, .5, 1);
    }

    private void fight() {
        scan(body(), tag("Manticore"));
        attack();
        scan(body(), tag("Manticore"), splash(3, "256,000"));
    }

    private void kill() {
        scan(new SeenEntity(1, SeenEntity.DEAD, "", 3, 64, 0, 0, 0));
    }

    private void receipt() {
        game.services().triggers().fire(Id.of("fishing.lootshare_received"), Map.of());
    }

    @Test
    void progressAndOneQuietCrossingThenServerReset() {
        var crossings = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(REACHED, crossings::add);
        settings.set(ALERT_OTHER, false);
        scan(body(), tag("Manticore"), splash(7, "1M"));
        assertFalse(hud().contains("Loot share"));
        attack();
        scan(body(), tag("Manticore"), splash(7, "1M"), splash(3, "256,000"));
        assertTrue(hud().contains("~64%"), hud());
        assertTrue(shapes().toString().contains("share ~64%"));
        assertFalse(values.get(CONTESTED).orElseThrow());
        assertFalse(values.get(SECURED).orElseThrow());
        attack();
        scan(body(), tag("Manticore"), splash(4, "144k"));
        assertEquals("Loot share likely safe", values.get(LINE).orElseThrow());
        assertTrue(hud().contains("Likely safe"));
        assertTrue(shapes().toString().contains("loot share likely safe"));
        assertTrue(values.get(SECURED).orElseThrow());
        game.ticks(45);
        attack();
        scan(body(), tag("Manticore"), splash(5, "100k"));
        assertEquals(List.of(Map.of("kind", "manticore", "damage", 400000L, "percent", 1.0)), crossings);
        assertTrue(values.get(LINE).isEmpty());
        location("mini2B", "hub");
        scan(body(), tag("Manticore"), splash(5, "100k"));
        assertTrue(values.get(LINE).isEmpty());
        assertTrue(values.get(DAMAGE).isEmpty());
        assertFalse(hud().contains("Loot share"));
    }

    @Test
    void ownAndDisabledDoNotCount() {
        dig("Manticore");
        fight();
        assertEquals(256000L, values.get(DAMAGE).orElseThrow());
        now = 1100;
        game.ticks(11);
        assertEquals("own", values.get(OWNER).orElseThrow());
        attack();
        scan(body(), tag("Manticore"), splash(4, "1M"));
        assertTrue(values.get(DAMAGE).isEmpty());
        assertFalse(hud().contains("Loot share"));
        settings.set(LOOTSHARE, false);
        location("mini2B", "hub");
        assertFalse(game.kernel().events().hasSubscribers(EntityAttacked.class));
        fight();
        assertTrue(values.get(DAMAGE).isEmpty());
        settings.set(LOOTSHARE, true);
        assertTrue(game.kernel().events().hasSubscribers(EntityAttacked.class));
    }

    @Test
    void thresholdAndSilentMode() {
        settings.set(ALERT_OTHER, false);
        settings.set(LOOTSHARE_ALERT, false);
        settings.set(LOOTSHARE_PERCENT, 2.0);
        fight();
        assertEquals(32L, values.get(PROGRESS).orElseThrow());
        attack();
        scan(body(), tag("Manticore"), splash(4, "600k"));
        assertTrue(values.get(SECURED).orElseThrow());
        assertTrue(values.get(LINE).isEmpty());
    }

    @Test
    void oneReceiptPerKillEitherOrderAndTimeout() {
        var results = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(RESULT, results::add);
        fight();
        kill();
        now = 5000;
        receipt();
        assertEquals(List.of(Map.of("kind", "manticore", "damage", 256000L, "percent", .64,
                "secured", false, "contested", false, "received", true)), results);
        fight();
        receipt();
        kill();
        assertEquals(2, results.size());
        assertEquals(true, results.getLast().get("received"));
        fight();
        kill();
        now += 5001;
        game.ticks(11);
        assertEquals(3, results.size());
        assertEquals(false, results.getLast().get("received"));
        settings.set(FISHING, false);
        fight();
        kill();
        receipt();
        now += 6000;
        game.ticks(11);
        assertEquals(3, results.size());
    }

    @Test
    void replacementTakesOverCardAndDoesNotRepeatAlert() {
        var crossings = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(REACHED, crossings::add);
        scan(body(), tag("Manticore"));
        attack();
        scan(body(), tag("Manticore"), splash(3, "500k"));
        now = 500;
        scan(new SeenEntity(9, SeenEntity.MOB, "", 4, 64, 0, .6, 2),
                new SeenEntity(10, SeenEntity.NAME_TAG, "[Lv90] Manticore 12.4M/40M❤", 4, 66, 0, .5, 1));
        assertEquals(500000L, values.get(DAMAGE).orElseThrow());
        assertEquals(4L, values.get(DISTANCE).orElseThrow());
        assertTrue(hud().contains("Likely safe"));
        assertEquals(1, crossings.size());
    }

    @Test
    void killingHitCanArriveInDeathCapture() {
        var results = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(RESULT, results::add);
        scan(body(), tag("Manticore"));
        attack();
        scan(new SeenEntity(1, SeenEntity.DEAD, "", 3, 64, 0, 0, 0), splash(3, "500k"));
        receipt();
        assertEquals(500000L, results.getFirst().get("damage"));
    }

    @Test
    void playersAroundTheMobGoOnlyWhenAsked() {
        var limits = game.services().renderLimits();
        scan(body(), tag("Manticore"));
        assertTrue(limits.current().local().players().isEmpty());
        settings.set(HIDE_PLAYERS, true);
        game.ticks(50);
        assertTrue(limits.current().local().players().iterator().next().contains(new Vec3(3, 64, 0)));
        location("mini2B", "garden");
        assertTrue(limits.current().local().players().isEmpty());
    }

    private SeenEntity player(int id) {
        return new SeenEntity(id, SeenEntity.BODY, "minecraft:player", 4, 64, 0, .6, 1.8, "real", null);
    }

    private SeenEntity profile(int id, String uuid) {
        return new SeenEntity(id, SeenEntity.PLAYER_PROFILE, "P" + id, 4, 64, 0, .6, 1.8, uuid, null);
    }

    @Test
    void playersAroundTheMobCanFadeInstead() {
        party();
        var limits = game.services().renderLimits();
        settings.set(HIDE_PLAYERS, true);
        settings.set(PLAYERS_LOOK, "fade");
        assertTrue(game.session().mobs().watchedBodies().isEmpty(), "Nothing is read without a mob");
        var far = new SeenEntity(72, SeenEntity.BODY, "minecraft:player", 30, 64, 0, .6, 1.8, "real", null);
        var npc = new SeenEntity(73, SeenEntity.BODY, "minecraft:player", 4, 64, 0, .6, 1.8, "npc", null);
        SeenEntity[] all = {body(), tag("Manticore"), player(70), profile(70, id(7)), player(71), profile(71, id(1)),
            far, profile(72, id(8)), npc, player(74)};
        scan(all);
        scan(all);
        assertEquals(List.of(), limits.veils(), "The party is asked first");
        roster();
        scan(all);
        assertEquals(java.util.Set.of(70), limits.veils().getFirst().bodies());
        assertEquals(30, limits.veils().getFirst().opacity());
        assertTrue(limits.current().local().players().isEmpty());
        settings.set(PLAYERS_OPACITY, 50L);
        assertEquals(50, limits.veils().getFirst().opacity());
        settings.set(PLAYERS_LOOK, "hide");
        assertEquals(List.of(), limits.veils());
        assertFalse(limits.current().local().players().isEmpty());
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
        settings.set(PLAYERS_LOOK, "fade");
        scan(all);
        assertFalse(limits.veils().isEmpty());
        location("mini2B", "hub");
        assertEquals(List.of(), limits.veils());
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
    }

    /** A mob with its name tag. */
    private SeenEntity[] mobs(Object... idNameX) {
        var rows = new ArrayList<SeenEntity>();
        for (int i = 0; i < idNameX.length; i += 3) {
            int id = (int) idNameX[i], at = (int) idNameX[i + 2];
            rows.add(new SeenEntity(id, SeenEntity.MOB, "", at, 64, 0, .6, 2));
            rows.add(new SeenEntity(id + 1, SeenEntity.NAME_TAG, "[Lv50] " + idNameX[i + 1] + " 100k/100k❤", at, 66, 0, .5, 1));
        }
        return rows.toArray(SeenEntity[]::new);
    }

    private List<Integer> outlined() {
        return shapes().stream().map(s -> (int) Math.round(((Shape.Outline) s).box().center().x())).sorted().toList();
    }

    @Test
    void theOtherMobsGetAnOutlineOnlyWhenAsked() {
        var row = mobs(10, "Minotaur", 3, 20, "Harpy", 6, 30, "Zombie", 9, 40, "Harpy", 50);
        scan(row);
        assertEquals(List.of(), shapes());
        settings.set(COMMON, "all");
        scan(row);
        assertEquals(List.of(3, 6), outlined());
        settings.set(EXTRA_NAMES, "Harpy");
        scan(row);
        assertTrue(shapes().stream().anyMatch(Shape.Label.class::isInstance), "An extra name has the rare marks");
        assertEquals(2, shapes().stream().filter(Shape.Outline.class::isInstance).count(), "and only those");
        settings.set(EXTRA_NAMES, "");
        settings.set(COMMON, "off");
        assertEquals(List.of(), shapes());
    }

    @Test
    void yourOwnMobsAreTheOnesYouDug() {
        settings.set(COMMON, "yours");
        scan(mobs(10, "Minotaur", 3));
        dig("Minotaur");
        now = 200;
        scan(mobs(10, "Minotaur", 3, 20, "Minotaur", 5, 30, "Minotaur", 12));
        assertEquals(List.of(5), outlined(), "The first stood there before, the last is too far");
        now = 1000;
        scan(mobs(40, "Siamese Lynx", 2, 50, "Siamese Lynx", 4, 60, "Siamese Lynx", 7));
        now = 1500;
        dig("Siamese Lynxes");
        scan(mobs(40, "Siamese Lynx", 2, 50, "Siamese Lynx", 4, 60, "Siamese Lynx", 7));
        assertEquals(List.of(2, 4), outlined(), "The mobs may come before the line");
        now = 2000;
        scan(mobs(20, "Minotaur", 5));
        assertEquals(List.of(5), outlined(), "Still yours");
        now = 2500;
        scan();
        game.accept(new Facts.Chat(GameText.of("CAUGHT! You cocooned a Minotaur!"), false, List.of()));
        now = 9000;
        scan(mobs(70, "Minotaur", 6));
        assertEquals(List.of(6), outlined(), "It hatched");
        location("mini2B", "hub");
        assertEquals(List.of(), shapes());
        scan(mobs(70, "Minotaur", 6));
        assertEquals(List.of(), shapes());
    }

    @Test
    void theLynxesHaveNamesOfTheirOwn() {
        settings.set(COMMON, "yours");
        scan();
        dig("Siamese Lynxes");
        now = 200;
        scan(mobs(10, "Bagheera", 3, 20, "Azrael", 5));
        assertEquals(List.of(3, 5), outlined());
    }

    @Test
    void theTwinThatIsStillThereDidNotGoIntoTheCocoon() {
        settings.set(COMMON, "yours");
        scan();
        dig("Minotaur");
        dig("Minotaur");
        now = 200;
        scan(mobs(10, "Minotaur", 1, 20, "Minotaur", 7));
        assertEquals(List.of(1, 7), outlined());
        now = 1000;
        scan(mobs(10, "Minotaur", 1));
        game.accept(new Facts.Chat(GameText.of("CAUGHT! You cocooned a Minotaur!"), false, List.of()));
        now = 7000;
        scan(mobs(10, "Minotaur", 1, 70, "Minotaur", 14));
        assertEquals(List.of(1, 14), outlined(), "14 is seven blocks from the one that vanished, thirteen from its twin");
    }

    private final List<String> sent = new ArrayList<>();
    private boolean asked;

    private static String id(int i) { return new java.util.UUID(0, i).toString(); }

    private void party() {
        var names = Map.of(id(0), "Me", id(1), "Alice", id(2), "Bob");
        game.services().setParty(new io.github.maltenn.skyblockultimate.api.skyblock.Party() {
            public boolean available() { return true; }
            public boolean refresh() { return asked = true; }
            public Optional<String> localName() { return Optional.of("Me"); }
            public Optional<String> name(String uuid) { return Optional.ofNullable(names.get(uuid)); }
            public Optional<String> uuid(String name) { return Optional.empty(); }
            public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
    }

    /** Carl plays in another lobby, so nobody knows his name here. */
    private void roster() {
        game.accept(new Facts.PartyInfo(true, List.of(new Facts.PartyInfo.Member(id(0), "MEMBER", true),
                new Facts.PartyInfo.Member(id(1), "LEADER", false), new Facts.PartyInfo.Member(id(2), "MEMBER", false),
                new Facts.PartyInfo.Member(id(3), "MEMBER", false))));
    }

    private void says(String line) { game.accept(new Facts.Chat(GameText.of(line), false, List.of())); }

    @Test
    void thePartyTellsWhoHasTheShare() {
        party();
        roster();
        scan(body(), tag("Manticore"));
        assertFalse(hud().contains("Party loot"), "nobody told anything yet");
        says("Guild > [MVP+] Bob: Loot share secured!");
        says("Party > [MVP+] Bob: how do I get loot share?");
        assertFalse(hud().contains("Party loot"));
        says("Party > [MVP++] Alice: x: 3, y: 64, z: 0 | Manticore");
        assertTrue(hud().contains("1/3"), hud());
        assertEquals(List.of("you", "Bob"), values.get(PARTY).orElseThrow().silent());
        says("Party > Bob: [SBO] Lootshared Manticore!");
        assertTrue(hud().contains("2/3 · you?"), hud());
        attack();
        scan(body(), tag("Manticore"), splash(3, "500k"));
        assertTrue(hud().contains("3/3") && !hud().contains("?"), hud());
        // The next mob starts again.
        kill();
        now += 6000;
        game.ticks(11);
        scan(new SeenEntity(9, SeenEntity.MOB, "", 4, 64, 0, .6, 2),
                new SeenEntity(10, SeenEntity.NAME_TAG, "[Lv90] Sphinx 12.4M/40M❤", 4, 66, 0, .5, 1));
        assertFalse(hud().contains("Party loot"), hud());
        says("Party > Bob: gg [SBO-LS]");
        assertTrue(hud().contains("1/3"), hud());
        settings.set(LOOTSHARE_PARTY, false);
        assertFalse(hud().contains("Party loot"));
    }

    @Test
    void aReportJustBeforeTheMobCountsAndAWarpForgets() {
        party();
        says("Party > Alice: loot share secured!");
        assertTrue(asked, "the roster is not known yet");
        now += 29_000;
        scan(body(), tag("Manticore"));
        assertTrue(hud().contains("1 reported"), hud());
        roster();
        assertTrue(hud().contains("1/3"), hud());
        location("mini2B", "hub");
        roster();
        scan(body(), tag("Manticore"));
        assertFalse(hud().contains("Party loot"), hud());
        says("Party > Alice: Loot share secured!");
        assertTrue(hud().contains("1/3"), hud());
        scan();
        now += 6000;
        game.ticks(11);
        now += 60_000;
        scan(body(), tag("Manticore"));
        assertTrue(hud().contains("1/3"), "the same mob in sight again");
        location("mini3C", "hub");
        says("Party > Alice: Loot share secured!");
        now += 31_000;
        scan(body(), tag("Manticore"));
        assertFalse(hud().contains("Party loot"), "too long ago for this mob");
    }

    @Test
    void theShareKeyTellsTheParty() {
        party();
        roster();
        var offers = game.services().shareOffers();
        offers.setKey("G");
        scan(body(), tag("Manticore"));
        attack();
        scan(body(), tag("Manticore"), splash(3, "500k"));
        assertEquals("Loot share secured!", offers.next().orElseThrow().text());
        now += 1000;
        offers.press(true, sent::add);
        assertEquals(List.of("pc Loot share secured!"), sent);
        kill();

        settings.set(LOOTSHARE_REPORT, "sbo");
        location("mini2B", "hub");
        roster();
        scan(body(), tag("Manticore"));
        attack();
        scan(body(), tag("Manticore"), splash(3, "500k"));
        assertEquals("Loot share secured! [SBO-LS]", offers.next().orElseThrow().text());
        kill();
        assertTrue(offers.next().isEmpty(), "a dead mob needs no report");
        settings.set(LOOTSHARE_REPORT, "off");
        location("mini3C", "hub");
        roster();
        scan(body(), tag("Manticore"));
        attack();
        scan(body(), tag("Manticore"), splash(3, "500k"));
        assertTrue(offers.next().isEmpty());
    }

    @Test
    void hatchedFromYourOwnCocoon() {
        dig("Manticore");
        scan(body(), tag("Manticore"));
        now = 1100;
        game.ticks(11);
        assertEquals("own", values.get(OWNER).orElseThrow());
        kill();
        game.accept(new Facts.Chat(GameText.of("CAUGHT! You cocooned a Manticore!"), false, List.of()));
        assertEquals(1, digs.size());
        now = 7600;
        scan(new SeenEntity(11, SeenEntity.MOB, "", 3, 64, 0, .6, 2),
                new SeenEntity(12, SeenEntity.NAME_TAG, "[Lv90] Manticore 40M/40M\u2764", 3, 66, 0, .5, 1));
        now = 8700;
        game.ticks(11);
        assertEquals("own", values.get(OWNER).orElseThrow());
        assertEquals(1L, values.get(OWN).orElseThrow());
    }
}
