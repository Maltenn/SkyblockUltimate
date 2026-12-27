package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScathaTest {
    private static final String FIRST = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String SECOND = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17";
    private static final String SPAWN = "You hear the sound of something approaching...";
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-01T12:00:00Z");
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, (InstantSource) () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.kernel().settings().set(Scatha.PET_TITLE, true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island(MiningTab.CRYSTAL_HOLLOWS);
    }

    @AfterEach
    void check() {
        assertEquals(List.of(), game.errors());
    }

    private void island(String island) {
        game.accept(new Facts.Location("mini12B", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private List<Map<String, Object>> listen(String event) {
        List<Map<String, Object>> seen = new ArrayList<>();
        game.services().triggers().listen(Id.of("mining." + event), seen::add);
        return seen;
    }

    private <T> T get(ValueKey<T> key) {
        return values.get(key).orElseThrow();
    }

    private void mob(int id, String line) {
        game.accept(new Facts.Entities("Me", 0, 0, 0, List.of(
                new SeenEntity(id, SeenEntity.MOB, null, 3, 0, 0, .6, 1),
                new SeenEntity(id + 100, SeenEntity.NAME_TAG, line, 3, 1, 0, 0, 0))));
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    @Test
    void scathaUpgrade() {
        var spawned = listen("worm_spawned");
        var types = listen("worm_type");
        chat(SPAWN);
        mob(1, "[Lv10] Scatha 10,000/10,000❤");
        assertEquals(List.of("sound WARNING", "title Scatha!", "sound MOB"), game.alerts());
        assertEquals(List.of(Map.of("kind", "unknown")), spawned);
        assertEquals(List.of(Map.of("kind", "scatha", "streak", 0L)), types);
        assertEquals(1L, get(Scatha.SCATHAS_SESSION));
        assertEquals(0L, get(Scatha.WORMS_SINCE_SCATHA));
    }

    @Test
    void wormsAndRepeatedId() {
        chat(SPAWN);
        mob(1, "[Lv5] Worm 5,000/5,000❤");
        assertEquals(List.of("sound WARNING", "title Worm"), game.alerts());
        assertEquals(1L, get(Scatha.WORMS_SINCE_SCATHA));
        chat(SPAWN);
        mob(1, "[Lv5] Worm 5,000/5,000❤");
        assertEquals(1L, get(Scatha.WORMS_SESSION));
        mob(2, "Worm");
        assertEquals(2L, get(Scatha.WORMS_SINCE_SCATHA));
    }

    @Test
    void unresolved() {
        var types = listen("worm_type");
        chat(SPAWN);
        advance(3);
        mob(2, "Scatha");
        assertEquals(List.of(Map.of("kind", "unknown", "streak", 0L)), types);
        assertEquals("unknown", get(Scatha.WORM_LAST));
        assertEquals(List.of("sound WARNING", "title Worm or Scatha coming"), game.alerts());
    }

    @Test
    void pet() {
        var pets = listen("scatha_pet");
        chat(SPAWN);
        mob(1, "Scatha");
        assertEquals(1L, get(Scatha.SCATHAS_SINCE_PET));
        int start = game.alerts().size();
        chat("PET DROP! Scatha (+124% ✯ Magic Find)");
        game.kernel().events().post(new ItemGained("PET", "BAL;4", "Bal", 1));
        advance(4);
        game.kernel().events().post(new ItemGained("PET", "SCATHA;4", "[Lvl 1] Scatha", 1));
        assertEquals(List.of("title Legendary Scatha Pet!"), game.alerts().subList(start, game.alerts().size()));
        assertEquals(List.of(Map.of("rarity", "legendary", "magic_find", 124L, "scathas_before", 1L)), pets);
        assertEquals(0L, get(Scatha.SCATHAS_SINCE_PET));
        assertEquals("legendary", get(Scatha.SCATHA_LAST_PET));
        assertEquals(1L, get(Scatha.SCATHA_PETS_TOTAL));
    }

    @Test
    void petTimeout() {
        var pets = listen("scatha_pet");
        chat("PET DROP! Rat");
        advance(5);
        assertTrue(pets.isEmpty());
        chat("PET DROP! Scatha");
        advance(5);
        game.kernel().events().post(new ItemGained("PET", "SCATHA;4", "[Lvl 1] Scatha", 1));
        assertEquals(List.of("title Scatha Pet!"), game.alerts());
        assertEquals("unknown", get(Scatha.SCATHA_LAST_PET));
        assertEquals(List.of(Map.of("rarity", "unknown", "magic_find", -1L, "scathas_before", 0L)), pets);
    }

    @Test
    void cooldown() {
        var ready = listen("worm_ready");
        game.kernel().settings().set(Scatha.READY_ALERT, true);
        chat(SPAWN);
        assertEquals(30L, get(Scatha.WORM_COOLDOWN));
        advance(30);
        advance(3);
        assertEquals(0L, get(Scatha.WORM_COOLDOWN));
        assertEquals(List.of(Map.of()), ready);
        assertTrue(game.alerts().containsAll(List.of("title Next worm can spawn", "sound PING")));
    }

    private void died(MobDied death) {
        game.kernel().events().post(death);
        if (death.hitByPlayerRecently()) {
            game.kernel().events().post(new KillCredited(death, KillCredited.Proof.HIT));
        }
    }

    @Test
    void bowKillCountsWithItsCombatXp() {
        var kills = listen("worm_killed");
        mob(7, "[Lv10] Scatha 100/100❤");
        game.accept(new Facts.Entities("Me", 0, 0, 0, List.of(
                new SeenEntity(7, SeenEntity.DEAD, null, 3, 0, 0, 0, 0))));
        assertEquals(List.of(), kills);
        var xp = new Facts.Chat(GameText.of("5,470/5,095❤     +438.3 Combat (81.41%)     623/663✎ Mana"), true);
        game.accept(xp).accept(xp);
        assertEquals(List.of(Map.of("kind", "scatha")), kills);
    }

    @Test
    void kills() {
        var kills = listen("worm_killed");
        for (boolean hit : List.of(false, true)) {
            died(new MobDied(7, "Scatha", OptionalLong.empty(), List.of(), hit));
        }
        died(new MobDied(8, "", OptionalLong.empty(), List.of("[Lv5] Worm"), true));
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("mining.scatha"));
        assertEquals(1, tracker.total("scatha_kills"));
        assertEquals(1, tracker.session("worm_kills"));
        assertEquals(List.of(Map.of("kind", "scatha"), Map.of("kind", "worm")), kills);
    }

    @Test
    void aWormYouHitCountsThroughTheRealReader() {
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("mining.scatha"));
        for (int id : List.of(1, 2)) {
            mob(id, "[Lv10] Scatha 1,000/1,000❤");
            if (id == 1) game.session().mobs().attacked(id);
            game.accept(new Facts.Entities("Me", 0, 0, 0, List.of(
                    new SeenEntity(id, SeenEntity.DEAD, null, 3, 0, 0, 0, 0))));
        }
        assertEquals(1, tracker.total("scatha_kills"));
    }

    @Test
    void gates() {
        island(MiningTab.DWARVEN_MINES);
        var spawned = listen("worm_spawned");
        chat(SPAWN);
        assertTrue(spawned.isEmpty());
        assertTrue(values.get(Scatha.WORM_COOLDOWN).isEmpty());
        island(MiningTab.CRYSTAL_HOLLOWS);
        chat(SPAWN);
        mob(1, "Flaming Worm");
        mob(2, "[Lvl 100] Scatha");
        advance(3);
        assertEquals("unknown", get(Scatha.WORM_LAST));
    }

    @Test
    void profile() {
        chat(FIRST);
        chat(SPAWN);
        mob(1, "Scatha");
        chat(SECOND);
        assertTrue(values.get(Scatha.WORM_COOLDOWN).isEmpty());
        assertTrue(values.get(Scatha.WORM_LAST).isEmpty());
        assertEquals(0L, get(Scatha.SCATHAS_TOTAL));
        chat(FIRST);
        assertEquals(1L, get(Scatha.SCATHAS_TOTAL));
        assertEquals(1L, get(Scatha.SCATHAS_SINCE_PET));
    }

    @Test
    void panel() {
        island("hub");
        values.publish(Scatha.WORMS_SESSION).set(9L);
        values.publish(Scatha.SCATHAS_SESSION).set(2L);
        values.publish(Scatha.WORM_LAST).set("scatha");
        values.publish(Scatha.WORMS_SINCE_SCATHA).set(3L);
        values.publish(Scatha.SCATHAS_SINCE_PET).set(41L);
        assertEquals(Element.EMPTY, MiningHud.content(values));
        values.publish(Scatha.WORM_COOLDOWN).set(12L);
        assertEquals(Ui.card(Element.EMPTY, List.of(Ui.row("Next worm in", "12s"),
                Ui.row("Scathas", "2 · 9 worms"), Ui.row("Since last pet", "41 Scathas"))),
                MiningHud.content(values));
    }

    private void wear() {
        game.session().values().publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.ARMOR_HELMET).set(
                io.github.maltenn.skyblockultimate.domain.item.ItemReader.read(Map.of("id",
                        io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops.HELMET), "Hat", List.of(), 1).orElseThrow());
    }

    @Test
    void theArchfiendHelmetDecidesFirstAndThePetMayArriveMeanwhile() {
        var pets = listen("scatha_pet");
        wear();
        chat("PET DROP! Scatha");
        chat("WOMP WOMP! You just DELETED a [Lvl 1] Scatha!");
        advance(1);
        assertEquals(0L, get(Scatha.SCATHA_PETS_TOTAL));
        chat("PET DROP! Scatha");
        game.kernel().events().post(new ItemGained("PET", "SCATHA;4", "[Lvl 1] Scatha", 1));
        chat("JACKPOT! You just DOUBLED a [Lvl 1] Scatha!");
        assertEquals(2L, get(Scatha.SCATHA_PETS_TOTAL));
        assertEquals("legendary", pets.getFirst().get("rarity"));
    }

    @Test
    void theFirstNoticeComesAtOnceWhileTheScathaCardDoesNotRun(@TempDir Path other) {
        game = MiningAlone.game(other, () -> now, "mining.events");
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island(MiningTab.CRYSTAL_HOLLOWS);
        chat(SPAWN);
        assertEquals(List.of("title Worm or Scatha coming", "sound WARNING"), game.alerts());
    }

    @Test
    void withoutTheTypeTheFirstNoticeComesAtOnce() {
        game.kernel().settings().set(Scatha.TYPE_ALERT, false);
        chat(SPAWN);
        assertEquals(List.of("title Worm or Scatha coming", "sound WARNING"), game.alerts());
        advance(3);
        assertEquals(2, game.alerts().size());
    }
}
