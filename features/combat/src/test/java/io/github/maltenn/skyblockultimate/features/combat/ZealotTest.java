package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ZealotTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Tracker tracker;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        tracker = game.services().trackers().tracker(Zealots.TRACKER);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("combat_3");
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void death(String tag) {
        game.kernel().events().post(new KillCredited(
                new MobDied(7, "Enderman", OptionalLong.empty(), List.of(tag), true), KillCredited.Proof.HIT));
    }

    @Test
    void scopeAndBruisers() {
        death("Enderman");
        death("Zealot Bruiser");
        death("[Lv55] Zealot 13,000❤");
        assertEquals(2L, values.get(Zealots.KILLS).orElseThrow());
        game.kernel().services().get(Settings.class).set(Zealots.COUNT_BRUISERS, false);
        death("Zealot Bruiser");
        death("[Lv55] Zealot 13,000❤");
        location("hub");
        death("Zealot");
        chat("RARE DROP! Summoning Eye");
        assertTrue(values.get(Zealots.KILLS).isEmpty());
        assertEquals(3, tracker.total("kills"));
        assertEquals(0, tracker.total("eyes"));
    }

    @Test
    void spawnAndDropAreIndependent() {
        var drops = new ArrayList<Map<String, Object>>();
        var spawns = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("zealots.eye_dropped"), drops::add);
        game.services().triggers().listen(Id.of("zealots.special_spawned"), spawns::add);
        death("Zealot");
        chat("A special Zealot has spawned nearby!");
        assertEquals(1, spawns.size());
        assertEquals(1, tracker.session("specials_spawned"));
        assertEquals(List.of("card Special Zealot: Nearby", "sound RARE"), game.alerts());
        game.kernel().services().get(Settings.class).set(Zealots.SPAWN_ALERT, false);
        chat("A special Zealot has spawned nearby!");
        assertEquals(2, game.alerts().size());
        chat("Player: RARE DROP! Summoning Eye");
        assertEquals(0L, values.get(Zealots.EYES).orElseThrow());
        assertEquals(1L, values.get(Zealots.SINCE).orElseThrow());
        assertTrue(values.get(Zealots.AVERAGE).isEmpty());
        now = now.plusSeconds(60);
        death("Special Zealot");
        chat("RARE DROP! Summoning Eye (+123% ✯ Magic Find)");
        assertEquals(2L, drops.getFirst().get("kills_since_previous"));
        assertEquals(0L, values.get(Zealots.SINCE).orElseThrow());
        assertEquals(2.0, values.get(Zealots.AVERAGE).orElseThrow());
        assertEquals(120.0, values.get(Zealots.KPH).orElseThrow());
        assertEquals(60.0, values.get(Zealots.EPH).orElseThrow());
        now = now.plusSeconds(600);
        death("Zealot");
        assertEquals(180.0, values.get(Zealots.KPH).orElseThrow());
        tracker.resetSession();
        game.ticks(21);
        assertEquals(0.0, values.get(Zealots.KPH).orElseThrow());
        assertEquals(1L, values.get(Zealots.SINCE).orElseThrow());
        chat("RARE DROP! Summoning Eye");
        assertEquals(2L, values.get(Zealots.EYES).orElseThrow());
    }

    @Test
    void nextSpecialUsesSpawnStreakAcrossDropsAndWarps() {
        String profile = "691d6a3b-23ea-4541-80b5-771facc73b16";
        chat("Profile ID: " + profile);
        assertEquals(259L, values.get(Zealots.EXPECTED).orElseThrow());
        assertTrue(Zealots.content(values).toString().contains("259 kills avg, 401 max"));
        for (int n = 0; n < 239; n++) death("Zealot");
        assertEquals(135L, values.get(Zealots.EXPECTED).orElseThrow());
        chat("RARE DROP! Summoning Eye");
        assertEquals(0L, values.get(Zealots.SINCE).orElseThrow());
        assertTrue(Zealots.content(values).toString().contains("135 kills avg, 162 max"));
        game.warp("mini2B", "hub", "Apple", profile);
        assertTrue(values.get(Zealots.EXPECTED).isEmpty());
        game.warp("mini3C", "combat_3", "Apple", profile);
        assertEquals(135L, values.get(Zealots.EXPECTED).orElseThrow());
        assertEquals(162L, values.get(Zealots.LEFT).orElseThrow());
    }

    @Test
    void aSpecialZealotIsCertainAfterFourHundredKills() {
        assertEquals(401L, values.get(Zealots.LEFT).orElseThrow());
        game.kernel().services().get(Settings.class).set(Zealots.COUNT_BRUISERS, false);
        for (int n = 0; n < 399; n++) death("Zealot");
        death("Zealot Bruiser");
        // Bruisers count for it even when the card leaves them out.
        assertEquals(399L, values.get(Zealots.KILLS).orElseThrow());
        assertEquals(1L, values.get(Zealots.LEFT).orElseThrow());
        assertEquals(1L, values.get(Zealots.EXPECTED).orElseThrow());
        assertTrue(Zealots.content(values).toString().contains("next kill"));
        chat("A special Zealot has spawned nearby!");
        assertEquals(401L, values.get(Zealots.LEFT).orElseThrow());
        death("Special Zealot");
        assertEquals(401L, values.get(Zealots.LEFT).orElseThrow());
        // A missed spawn line: say nothing rather than something wrong.
        for (int n = 0; n < 401; n++) death("Zealot");
        assertTrue(values.get(Zealots.LEFT).isEmpty());
        assertTrue(values.get(Zealots.EXPECTED).isEmpty());
        assertFalse(Zealots.content(values).toString().contains("Special Zealot"));
        chat("A special Zealot has spawned nearby!");
        assertEquals(259L, values.get(Zealots.EXPECTED).orElseThrow());
        assertTrue(Zealots.content(values).toString().contains("259 kills avg, 401 max"));
    }

    @Test
    void bestiaryIsAnIndependentProfileSnapshot() {
        String first = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
        chat(first);
        death("Zealot");
        game.accept(new Facts.MenuOpened(1, GameText.of("The End ➜ Zealot"), 54));
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(22, "minecraft:stone", null, 1, GameText.of("Special Zealot"),
                        List.of(GameText.of("Kills: 15"))),
                new SlotItem(4, "minecraft:stone", null, 1, GameText.of("Zealot"),
                        List.of(GameText.of("Kills: 5,432"))))));
        game.accept(new Facts.MenuClosed(1));
        assertEquals(5432, tracker.total("bestiary_kills"));
        assertEquals(1, tracker.session("kills"));
        assertEquals(0, tracker.total("eyes"));
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17");
        assertEquals(0L, values.get(Zealots.KILLS).orElseThrow());
        assertEquals(0, tracker.total("bestiary_kills"));
        chat(first);
        assertEquals(1L, values.get(Zealots.SINCE).orElseThrow());
        assertEquals(5432, tracker.total("bestiary_kills"));
        assertEquals(0, tracker.session("kills"));
    }

    private void mob(int hp, int x) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.MOB, null, x, 64, 0, 0.6, 2.9),
                new SeenEntity(2, SeenEntity.NAME_TAG, "[Lv55] Zealot " + hp + "/13,000❤", x, 67, 0, 0.5, 2))));
    }

    private void hit() {
        game.session().mobs().attacked(1);
    }

    @Test
    void confirmedDeathOnceAndOnlyNearLowHealthFallback() {
        var dead = new Facts.Entities("Me", 0, 64, 0, List.of(new SeenEntity(1, SeenEntity.DEAD, null, 20, 64, 0, 0, 0)));
        var gone = new Facts.Entities("Me", 0, 64, 0, List.of());
        mob(13000, 20);
        hit();
        game.accept(dead).accept(dead);
        assertEquals(1, tracker.total("kills"));
        mob(651, 10);
        hit();
        game.accept(gone);
        mob(650, 17);
        hit();
        game.accept(gone);
        assertEquals(1, tracker.total("kills"));
        mob(650, 16);
        hit();
        game.accept(gone);
        assertEquals(2, tracker.total("kills"));
        mob(1, 3);
        hit();
        location("hub");
        assertEquals(2, tracker.total("kills"));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private static final int RED = 0xFFFF5555;

    private static SeenEntity carrier(int id, String block, int x, boolean sight) {
        return new SeenEntity(id, SeenEntity.CARRIER, "minecraft:" + block, x, 64, 0, 0.6, 2.9, sight ? "sight" : null, null);
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    @Test
    void theSpecialOneIsMarkedUntilItIsGoneAndTheLineNeedsAClearView() {
        var tag = new SeenEntity(2, SeenEntity.NAME_TAG, "[Lv73] Zealot 13,000/13,000❤", 5, 67, 0, 0.5, 2);
        var body = new SeenEntity(1, SeenEntity.MOB, null, 5, 64, 0, 0.6, 2.9);
        var plain = new SeenEntity(3, SeenEntity.MOB, null, 9, 64, 0, 0.6, 2.9);
        var plainTag = new SeenEntity(4, SeenEntity.NAME_TAG, "[Lv115]  Zealot Bruiser 65,000/65,000❤", 9, 67, 0, 0.5, 2);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(body, tag, plain, plainTag,
                carrier(1, "end_portal_frame", 5, true), carrier(7, "ender_chest", 12, true))));
        assertEquals(2, shapes().size());
        var box = (Shape.Outline) shapes().getFirst();
        assertEquals(RED, box.argb());
        assertFalse(box.throughWalls());
        assertEquals(5, ((Shape.Lead) shapes().get(1)).to().x(), 0.001);
        // Behind a wall the outline is hidden by the blocks, and the line would give the place away.
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(body, tag, carrier(1, "end_portal_frame", 5, false))));
        assertEquals(1, shapes().size());
        var settings = game.kernel().services().get(Settings.class);
        settings.set(Zealots.CHEST_BOX, true);
        settings.set(Zealots.PLAIN_BOX, true);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(body, tag, plain, plainTag,
                carrier(1, "end_portal_frame", 5, true), carrier(7, "ender_chest", 12, true))));
        assertEquals(List.of(RED, 0xFF55FF55, 0xFF55FFFF), shapes().stream().filter(Shape.Outline.class::isInstance)
                .map(s -> ((Shape.Outline) s).argb()).toList());
        settings.set(Zealots.SPECIAL_BOX, false);
        settings.set(Zealots.CHEST_BOX, false);
        settings.set(Zealots.PLAIN_BOX, false);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(body, tag, carrier(1, "end_portal_frame", 5, true))));
        assertTrue(shapes().size() == 1 && shapes().getFirst() instanceof Shape.Lead, "the line has its own switch");
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertTrue(shapes().isEmpty());
        assertTrue(game.alerts().isEmpty());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void onlyYourOwnKillsCount() {
        var dead = new SeenEntity(1, SeenEntity.DEAD, null, 20, 64, 0, 0, 0);
        var xp = new Facts.Chat(GameText.of("5,470/5,095❤     +438.3 Combat (81.41%)     623/663✎ Mana"), true);
        // Another player's Zealot, though your own XP is on screen.
        mob(13000, 20);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(dead,
                new SeenEntity(9, SeenEntity.PLAYER, null, 25, 64, 0, 0.6, 1.8))));
        game.accept(xp);
        assertEquals(0, tracker.total("kills"));
        // A bow kill: no left click, then Combat XP.
        mob(13000, 20);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(dead)));
        assertEquals(0, tracker.total("kills"));
        game.accept(xp);
        assertEquals(1, tracker.total("kills"));
        game.accept(xp);
        assertEquals(1, tracker.total("kills"));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void wear() {
        game.session().values().publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.ARMOR_HELMET).set(
                io.github.maltenn.skyblockultimate.domain.item.ItemReader.read(Map.of("id",
                        io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops.HELMET), "Hat", List.of(), 1).orElseThrow());
    }

    @Test
    void theArchfiendHelmetDoublesOrDeletesAnEye() {
        var drops = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("zealots.eye_dropped"), drops::add);
        wear();
        chat("RARE DROP! Summoning Eye");
        chat("WOMP WOMP! You just DELETED a Summoning Eye!");
        game.ticks(10);
        assertEquals(0, tracker.total("eyes"));
        chat("RARE DROP! Summoning Eye");
        chat("JACKPOT! You just DOUBLED a Summoning Eye!");
        assertEquals(2, tracker.total("eyes"));
        assertEquals(2L, drops.getFirst().get("count"));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
