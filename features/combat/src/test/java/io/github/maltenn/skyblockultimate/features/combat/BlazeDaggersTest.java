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
import io.github.maltenn.skyblockultimate.api.world.Shape;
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
        settings.set(BlazeDaggers.BOX, true);
        settings.set(BossHighlight.BOX, true);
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
            entities.add(new Facts.SeenEntity(20, Facts.SeenEntity.MOB, null, 6, 64, 6, 0.6, 2.9));
            entities.add(tag(21, "☠ Inferno Demonlord 15M❤", 6, 67.4));
            entities.add(tag(22, shield, 6, 67.1));
            entities.add(tag(23, "Spawned by: " + owner, 6, 66.8));
        }
        if (demon != null) {
            entities.add(new Facts.SeenEntity(1, Facts.SeenEntity.MOB, null, 3, 64, 3, 0.6, 2.9));
            entities.add(tag(2, "ⓆⓊⒶⓏⒾⒾ 1M❤", 3, 67.4));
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
        assertTrue(card.contains("Spirit · 6 hits") && card.contains("Right-click: Spirit"));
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
        mobs("Other", "ASHEN ♨8", null);
        cleared();
        mobs("Other", "ASHEN ♨8", "Shield CRYSTAL");
        cleared();
        // Still the other player's while their boss hides and yours comes near.
        mobs(null, null, "Shield CRYSTAL");
        mobs("Me", "02:41", "Shield CRYSTAL");
        cleared();
        assertEquals(List.of(), changes);
        mobs(null, null, null);
        now = now.plusSeconds(11);
        held.set(item("MAWDUST_DAGGER", "Attuned: Crystal"));
        mobs("Me", "02:41", "Shield CRYSTAL");
        assertTrue(SlayerTracker.content(values).toString().contains("Crystal"));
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

    private List<Shape.Outline> boxes() {
        return harness.services().worldShapes().shapes().stream().map(Shape.Outline.class::cast).toList();
    }

    private static List<Facts.SeenEntity> body(int id, double x, String... tags) {
        List<Facts.SeenEntity> seen = new ArrayList<>();
        seen.add(new Facts.SeenEntity(id, Facts.SeenEntity.MOB, null, x, 64, x, 0.6, 1.95));
        for (int i = 0; i < tags.length; i++) seen.add(tag(id + 1 + i, tags[i], x, 66.6 - .3 * i));
        return seen;
    }

    private void see(List<List<Facts.SeenEntity>> mobs) {
        harness.accept(new Facts.Entities("Me", 0, 64, 0, mobs.stream().flatMap(List::stream).toList()));
    }

    @Test
    void bossBoxTakesTheAttunementsColourOnceAndFillsOnAMatch() {
        held.set(item("MAWDUST_DAGGER", "Attuned: Crystal"));
        mobs("Me", "SPIRIT ♨6", null);
        assertEquals(1, boxes().size());
        assertEquals(0xFFFFFFFF, boxes().getFirst().argb());
        assertFalse(boxes().getFirst().filled());
        assertFalse(boxes().getFirst().throughWalls());
        held.set(item("MAWDUST_DAGGER", "Attuned: Spirit"));
        assertTrue(boxes().getFirst().filled());
        mobs("Me", "AURIC ♨8", null);
        assertEquals(0xFFFFFF55, boxes().getFirst().argb());
        assertFalse(boxes().getFirst().filled());
        mobs("Me", "IMMUNE", null);
        assertEquals(0xFFFF5555, boxes().getFirst().argb());
        assertFalse(boxes().getFirst().filled());
        settings.set(BlazeDaggers.BOX, false);
        mobs("Me", "AURIC ♨8", null);
        assertEquals(0xFFFF5555, boxes().getFirst().argb());
        mobs("Other", "AURIC ♨8", null);
        assertEquals(List.of(), boxes());
    }

    @Test
    void ownDemonsAreBoxedAlsoWhileTheBossHides() {
        held.set(item("MAWDUST_DAGGER", "Attuned: Crystal"));
        var mine = body(20, 4, "☠ Inferno Demonlord 15M❤", "IMMUNE", "Spawned by: Me");
        var theirs = body(40, 12, "☠ Inferno Demonlord 15M❤", "IMMUNE", "Spawned by: Other");
        see(List.of(mine, theirs));
        see(List.of(body(60, 5, "ⓆⓊⒶⓏⒾⒾ 1M❤", "CRYSTAL ♨8"), body(70, 6, "ⓉⓎⓅⒽⓄⒺⓊⓈ 1M❤", "ASHEN ♨8"),
                body(80, 12, "ⓆⓊⒶⓏⒾⒾ 1M❤", "SPIRIT ♨8"), body(90, 40, "ⓉⓎⓅⒽⓄⒺⓊⓈ 1M❤", "AURIC ♨8")));
        assertEquals(java.util.Set.of(0xFF55FFFF, 0xFF8A8A8A), boxes().stream().map(Shape.Outline::argb)
                .collect(java.util.stream.Collectors.toSet()));
        assertEquals(1, boxes().stream().filter(Shape.Outline::filled).count());
        // Decided at first sight: running over to the other fight does not change whose demon it is.
        see(List.of(body(60, 12, "ⓆⓊⒶⓏⒾⒾ 1M❤", "IMMUNE"), body(80, 5, "ⓆⓊⒶⓏⒾⒾ 1M❤", "SPIRIT ♨8")));
        assertEquals(List.of(), boxes());
        see(List.of(body(60, 12, "ⓆⓊⒶⓏⒾⒾ 1M❤", "SPIRIT ♨8"), body(80, 5, "ⓆⓊⒶⓏⒾⒾ 1M❤", "SPIRIT ♨8")));
        assertEquals(1, boxes().size());
        settings.set(BlazeDaggers.BOX, false);
        see(List.of(body(60, 12, "ⓆⓊⒶⓏⒾⒾ 1M❤", "SPIRIT ♨8")));
        assertEquals(List.of(), boxes());
    }

    @Test
    void aDemonFirstSeenWithoutYourBossIsNotYours() {
        see(List.of(body(60, 5, "ⓆⓊⒶⓏⒾⒾ 1M❤", "CRYSTAL ♨8")));
        see(List.of(body(20, 5, "☠ Inferno Demonlord 15M❤", "02:41", "Spawned by: Me"), body(60, 5.5, "ⓆⓊⒶⓏⒾⒾ 1M❤", "CRYSTAL ♨8")));
        assertEquals(1, boxes().size());
        assertEquals(0xFFFF5555, boxes().getFirst().argb());
        harness.warp("mini2B", "crimson_isle", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        assertEquals(List.of(), boxes());
    }

    @Test
    void aBossWhoseOwnerLineIsMissingForAReadDecidesNothing() {
        var demon = body(60, 5, "Quazii 1M❤", "CRYSTAL ♨8");
        var named = body(20, 4, "☠ Inferno Demonlord IV 15M❤", "IMMUNE", "Spawned by: Me");
        see(List.of(body(20, 4, "☠ Inferno Demonlord IV 15M❤", "IMMUNE"), demon));
        assertEquals("", values.get(BlazeDaggers.ATTUNEMENT).filter("crystal"::equals).orElse(""));
        see(List.of(named, demon));
        assertTrue(boxes().stream().anyMatch(box -> box.argb() == 0xFF55FFFF));
        // A second demon comes in a read that misses the line: the boss is still yours.
        see(List.of(body(20, 4, "☠ Inferno Demonlord IV 15M❤", "IMMUNE"), demon, body(70, 6, "Typhoeus 1M❤", "ASHEN ♨8")));
        assertTrue(boxes().stream().anyMatch(box -> box.argb() == 0xFF8A8A8A));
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
        now = now.plusSeconds(11); // the next demon: whose it is was decided at first sight
        mobs("Me", "02:41", "ASHEN ♨8");
        assertEquals("ashen", values.get(BlazeDaggers.ATTUNEMENT).orElseThrow());
        quest();
        now = now.plusSeconds(11);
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
