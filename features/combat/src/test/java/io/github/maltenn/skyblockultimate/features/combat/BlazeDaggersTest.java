package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.DaggerAdviceTest.item;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class BlazeDaggersTest {
    private static final String STRIKE = "Strike using the AURIC attunement on your dagger!";
    private static final String REDUCED = "Your hit was reduced by Hellion Shield!";
    private Instant now = Instant.EPOCH;
    private ReplayHarness harness;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private final List<Map<String, Object>> changes = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules()
                .toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        settings = harness.kernel().services().get(Settings.class);
        held = values.publish(SkyblockValues.HELD_ITEM);
        harness.services().triggers().listen(Id.of("slayer.blaze_attunement"), changes::add);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        location("crimson_isle");
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), harness.errors());
    }

    private void location(String island) {
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        harness.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void mobs(String owner, String shield, String demon) {
        List<Facts.SeenEntity> entities = new ArrayList<>();
        if (owner != null) {
            entities.add(new Facts.SeenEntity(20, Facts.SeenEntity.MOB, null, 10, 64, 10, 0.6, 2.9));
            entities.add(tag(21, "☠ Inferno Demonlord 15M❤", 10, 67.4));
            entities.add(tag(22, shield, 10, 67.1));
            entities.add(tag(23, "Spawned by: " + owner, 10, 66.8));
        }
        if (demon != null) {
            entities.add(new Facts.SeenEntity(1, Facts.SeenEntity.MOB, null, 3, 64, 3, 0.6, 2.9));
            entities.add(tag(2, "Quazii 1M❤", 3, 67.4));
            entities.add(tag(3, demon, 3, 67.1));
        }
        harness.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    private static Facts.SeenEntity tag(int id, String text, double x, double y) {
        return new Facts.SeenEntity(id, Facts.SeenEntity.NAME_TAG, text, x, y, x, 0.5, 1.975);
    }

    private void cleared() {
        for (var key : List.of(BlazeDaggers.ATTUNEMENT, BlazeDaggers.HITS_LEFT, BlazeDaggers.DAGGER,
                BlazeDaggers.DAGGER_MODE, BlazeDaggers.ACTION, BlazeDaggers.ADVICE, BlazeDaggers.WRONG_HITS)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
    }

    @Test
    void heldChangesAndInventoryRefreshWithoutRepeatingTheAlert() {
        held.set(item("MAWDUST_DAGGER", "Attuned: Crystal"));
        mobs("Me", "SPIRIT ♨6", "ASHEN ♨8");
        assertEquals("spirit", values.get(BlazeDaggers.ATTUNEMENT).orElseThrow());
        assertEquals(6L, values.get(BlazeDaggers.HITS_LEFT).orElseThrow());
        assertEquals("crystal", values.get(BlazeDaggers.DAGGER_MODE).orElseThrow());
        assertEquals("switch", values.get(BlazeDaggers.ACTION).orElseThrow());
        String card = SlayerTracker.content(values).toString();
        assertTrue(card.contains("SPIRIT · 6") && card.contains("Right-click: Spirit"));
        assertFalse(card.contains("Phase"));
        assertEquals("SPIRIT", values.get(BossHighlight.PHASE).orElseThrow());
        held.set(item("MAWDUST_DAGGER", "Attuned: Spirit"));
        assertEquals("hit", values.get(BlazeDaggers.ACTION).orElseThrow());
        mobs("Me", "SPIRIT ♨2", null);
        assertEquals("Hit · next soon", values.get(BlazeDaggers.ADVICE).orElseThrow());
        harness.services().setInventory(p -> p.test(item("HEARTMAW_DAGGER", "Attuned: Crystal")));
        held.set(item("FIREDUST_DAGGER"));
        assertEquals("swap", values.get(BlazeDaggers.ACTION).orElseThrow());
        assertEquals("Deathripper · Spirit then right-click", values.get(BlazeDaggers.ADVICE).orElseThrow());
        assertTrue(values.get(BlazeDaggers.DAGGER_MODE).isEmpty());
        harness.services().setInventory(p -> false);
        mobs("Me", "SPIRIT ♨1", null);
        assertEquals("missing", values.get(BlazeDaggers.ACTION).orElseThrow());
        assertEquals(List.of(Map.of("attunement", "spirit", "previous", "", "action", "switch")), changes);
        assertEquals(List.of("sound PING"), harness.alerts());
        mobs(null, null, null);
        cleared();
    }

    @Test
    void demonsWithoutHealthAndChangesAlreadyMatched() {
        held.set(item("MAWDUST_DAGGER", "Attuned: Crystal"));
        mobs("Other", "ASHEN ♨8", null);
        cleared();
        mobs("Other", "ASHEN ♨8", "Shield CRYSTAL");
        assertTrue(SlayerTracker.content(values).toString().contains("CRYSTAL"));
        assertTrue(values.get(BlazeDaggers.HITS_LEFT).isEmpty());
        assertEquals(List.of(), harness.alerts());
        assertEquals("hit", changes.getFirst().get("action"));
        settings.set(BlazeDaggers.TITLE, true);
        mobs("Me", "02:41", "IMMUNE");
        mobs(null, null, "IMMUNE");
        assertEquals("wait", values.get(BlazeDaggers.ACTION).orElseThrow());
        assertEquals(Map.of("attunement", "immune", "previous", "crystal", "action", "wait"), changes.get(1));
        assertEquals(2, changes.size());
        assertEquals(List.of("sound PING", "title Immune"), harness.alerts());
    }

    @Test
    void hiddenChatStillCountsAndFallbackExpiresOnTheClock() {
        List<Map<String, Object>> mistakes = new ArrayList<>();
        harness.services().triggers().listen(Id.of("slayer.blaze_wrong_hit"), mistakes::add);
        var filter = harness.services().chatFilter();
        assertTrue(filter.decide(STRIKE).keeps());
        settings.set(BlazeDaggers.HIDE_CHAT, true);
        settings.set(BlazeDaggers.SOUND, false);
        assertTrue(filter.decide(STRIKE).hide());
        assertTrue(filter.decide(REDUCED).hide());
        assertTrue(filter.decide("Me: " + REDUCED).keeps());
        held.set(item("FIREDUST_DAGGER", "Attuned: Ashen"));
        mobs("Me", "SPIRIT ♨3", null);
        chat(STRIKE);
        assertEquals("spirit", values.get(BlazeDaggers.ATTUNEMENT).orElseThrow());
        now = now.plusMillis(2999);
        mobs(null, null, null);
        assertEquals("auric", values.get(BlazeDaggers.ATTUNEMENT).orElseThrow());
        assertTrue(values.get(BlazeDaggers.HITS_LEFT).isEmpty());
        chat(REDUCED);
        chat(REDUCED);
        assertEquals(2L, values.get(BlazeDaggers.WRONG_HITS).orElseThrow());
        assertEquals(2, mistakes.size());
        assertEquals(Map.of("attunement", "auric", "dagger", "My FIREDUST_DAGGER"), mistakes.getFirst());
        assertEquals(List.of(), harness.alerts());
        now = now.plusMillis(1);
        harness.ticks(2);
        cleared();
        chat(STRIKE);
        assertEquals(2L, values.get(BlazeDaggers.WRONG_HITS).orElseThrow());
        location("hub");
        cleared();
        assertTrue(filter.decide(REDUCED).keeps());
        location("crimson_isle");
        chat(STRIKE);
        assertEquals(0L, values.get(BlazeDaggers.WRONG_HITS).orElseThrow());
    }

    @Test
    void demonsWearTheColourOfTheirShield() {
        long[] ashen = {0};
        Runnable count = () -> ashen[0] = harness.services().worldShapes().shapes().stream()
                .filter(s -> s instanceof io.github.maltenn.skyblockultimate.api.world.Shape.Outline box
                        && box.argb() == DaggerAdvice.Attunement.ASHEN.color() && !box.throughWalls()).count();
        mobs("Me", "SPIRIT ♨6", "ASHEN ♨8");
        count.run();
        assertEquals(0, ashen[0], "no fight in the sidebar");
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slayer Quest"),
                GameText.of("Inferno Demonlord IV"), GameText.of(SlayerTracker.SLAY))));
        mobs("Me", "SPIRIT ♨6", "ASHEN ♨8");
        count.run();
        assertEquals(1, ashen[0]);
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
        mobs("Me", "SPIRIT ♨6", "ASHEN ♨8");
        count.run();
        assertEquals(0, ashen[0]);
    }

    private void quest(String... lines) {
        List<GameText> rows = new ArrayList<>(List.of(GameText.of("12/14/26 m1A"), GameText.of("⏣ Smoldering Tomb")));
        for (String line : lines) rows.add(GameText.of(line));
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), rows));
    }

    @Test
    void strangersDemonsStayQuietWithoutAQuestOrADagger() {
        settings.set(BlazeDaggers.TITLE, true);
        for (String shield : List.of("ASHEN ♨8", "SPIRIT ♨8", "IMMUNE")) {
            mobs("Other", "02:41", shield);
            cleared();
        }
        assertEquals(List.of(), harness.alerts());
        assertEquals(List.of(), changes);
        quest("Slayer Quest", "Inferno Demonlord IV");
        mobs("Me", "02:41", "ASHEN ♨8");
        assertEquals("ashen", values.get(BlazeDaggers.ATTUNEMENT).orElseThrow());
        quest();
        mobs("Other", "02:41", "ASHEN ♨7");
        cleared();
    }

    @Test
    void aHelperKeepsTheCardThroughAShortItemSwap() {
        held.set(item("FIREDUST_DAGGER", "Attuned: Ashen"));
        mobs("Other", "02:41", "ASHEN ♨8");
        assertEquals("hit", values.get(BlazeDaggers.ACTION).orElseThrow());
        held.set(item("WAND_OF_ATONEMENT"));
        now = now.plusSeconds(9);
        mobs("Other", "02:41", "ASHEN ♨7");
        assertEquals(7L, values.get(BlazeDaggers.HITS_LEFT).orElseThrow());
        now = now.plusSeconds(1);
        mobs("Other", "02:41", "ASHEN ♨7");
        cleared();
    }
}
