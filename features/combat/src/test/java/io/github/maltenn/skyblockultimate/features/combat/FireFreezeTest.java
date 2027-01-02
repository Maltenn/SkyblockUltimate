package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.FireFreeze.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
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
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FireFreezeTest {
    private static final SkyblockItem STAFF = new SkyblockItem("FIRE_FREEZE_STAFF", Optional.empty(),
            "Fire Freeze Staff", List.of(), 1, Optional.empty(), "", false, Optional.empty(), 0, 0, false,
            Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    private final List<Map<String, Object>> casts = new ArrayList<>();
    private final List<Map<String, Object>> landed = new ArrayList<>();
    private final List<Map<String, Object>> ending = new ArrayList<>();
    private final List<Map<String, Object>> cues = new ArrayList<>();
    private ReplayHarness game;
    private Instant now = Instant.EPOCH;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        settings = game.kernel().settings();
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
        });
        var triggers = game.services().triggers();
        triggers.listen(Id.of("combat.fire_freeze_cast"), casts::add);
        triggers.listen(Id.of("combat.fire_freeze_landed"), landed::add);
        triggers.listen(Id.of("combat.fire_freeze_ending"), ending::add);
        triggers.listen(Id.of("combat.fire_freeze_professor_now"), cues::add);
        location("dungeon");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void zombie() {
        var tag = new SeenEntity(1, SeenEntity.NAME_TAG, "[Lv90] Zombie 2,000/2,000❤", 2, 66, 0, .5, 1);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(tag)));
        game.ticks(2);
    }

    private void click() {
        game.kernel().events().post(new ItemUsed(STAFF, new Vec3(0, 65.62, 0), new Vec3(0, 0, 1), now.toEpochMilli()));
    }

    private void spend() { game.accept(new Facts.Chat(GameText.of("-500 Mana (Fire Freeze)"), true)); }
    private void professor() {
        game.accept(new Facts.Chat(GameText.of(FireFreezePatterns.PROFESSOR.examples().getFirst()), false));
    }

    private void advance(long ms) {
        now = now.plusMillis(ms);
        game.ticks(2);
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }
    private String card() { return content(values).toString(); }

    @Test
    void confirmedCastTracksImpactReminderAndExpiry() {
        int idle = game.kernel().scheduler().pending();
        click();
        spend();
        zombie();
        assertEquals("charging", values.get(PHASE).orElseThrow());
        assertTrue(values.get(CONFIRMED).orElseThrow());
        assertEquals(1L, values.get(CASTS).orElseThrow());
        assertEquals(List.of(Map.of("confirmed", true, "island", "dungeon")), casts);
        assertEquals(50L, values.get(LANDS_TENTHS).orElseThrow());
        assertEquals(1L, values.get(IN_CIRCLE).orElseThrow());
        assertEquals(32, shapes().stream().filter(Shape.Line.class::isInstance).count());
        assertEquals(33, shapes().size());
        assertEquals("Freeze in 5.0s", assertInstanceOf(Shape.Label.class, shapes().getLast()).text());
        assertTrue(card().contains("~10s"));
        advance(5000);
        assertEquals(1L, values.get(FROZEN).orElseThrow());
        assertEquals(100L, values.get(FROZEN_TENTHS).orElseThrow());
        assertEquals(1, shapes().size());
        var label = assertInstanceOf(Shape.Label.class, shapes().getFirst());
        assertEquals("Frozen 10.0s", label.text());
        assertFalse(label.throughWalls() || label.showDistance());
        assertEquals(List.of(Map.of("caught", 1L, "island", "dungeon")), landed);
        advance(5000);
        advance(100);
        assertEquals(List.of(Map.of("count", 1L, "seconds_left", 5L)), ending);
        assertEquals("Freeze again", values.get(Id.of("sbu.alert.line")).orElseThrow());
        advance(4900);
        game.ticks(45);
        assertTrue(shapes().isEmpty());
        assertEquals("ready", values.get(PHASE).orElseThrow());
        assertEquals(Element.EMPTY, content(values));
        assertEquals(idle, game.kernel().scheduler().pending());
    }

    @Test
    void coveredActionBarAndMiss() {
        click();
        advance(1600);
        spend();
        assertFalse(values.get(CONFIRMED).orElseThrow());
        assertTrue(card().contains("Maybe charging"));
        assertTrue(casts.isEmpty());
        advance(3400);
        assertEquals(List.of(Map.of("caught", 0L, "island", "dungeon")), landed);
        assertTrue(card().contains("Missed"));
        click();
        assertTrue(shapes().isEmpty());
        advance(2000);
        game.ticks(20);
        assertTrue(card().contains("Cooldown"));
        advance(3000);
        game.ticks(20);
        assertEquals(Element.EMPTY, content(values));
    }

    @Test
    void sharedDeadlineBlocksClicksAndOverridesFallback() {
        var timers = values.publish(AbilityCooldowns.COOLDOWNS);
        timers.set(new AbilityCooldowns(List.of(new AbilityCooldowns.Entry("Fire Freeze", STAFF.id(), 0, 2000))));
        click();
        assertTrue(shapes().isEmpty());
        assertFalse(card().contains("~2s"));
        advance(2000);
        click();
        assertEquals(32, shapes().size());
        timers.set(new AbilityCooldowns(List.of(new AbilityCooldowns.Entry("Fire Freeze", STAFF.id(), 2000, 8000))));
        assertEquals(6L, values.get(READY_SECONDS).orElseThrow());
        advance(6000);
        timers.set(new AbilityCooldowns(List.of()));
        click();
        assertEquals(32, shapes().size());
    }

    @Test
    void manaAloneRequiresHeldStaffAndFreezeWord() {
        spend();
        assertTrue(casts.isEmpty());
        values.publish(SkyblockValues.HELD_ITEM).set(STAFF);
        settings.set(SHOW, "always");
        assertTrue(card().contains("Ready"));
        game.accept(new Facts.Chat(GameText.of("-500 Mana (Unfreeze)"), true));
        assertTrue(casts.isEmpty());
        game.accept(new Facts.Chat(GameText.of("-17 Mana (FIRE FREEZE)"), true));
        spend();
        assertEquals(1, casts.size());
        assertEquals(32, shapes().size());
    }

    @Test
    void hubLabelsAreOptInAndHiddenCardKeepsRules() {
        location("hub");
        settings.set(SHOW, "off");
        settings.set(AGAIN_ALERT, false);
        click();
        zombie();
        assertEquals(32, shapes().size());
        assertEquals(1L, values.get(IN_CIRCLE).orElseThrow());
        assertEquals(Element.EMPTY, content(values));
        advance(5000);
        assertTrue(shapes().isEmpty());
        assertEquals(1L, values.get(FROZEN).orElseThrow());
        settings.set(HUB_LABELS, true);
        assertEquals(1, shapes().size());
        advance(5000);
        assertEquals(1, ending.size());
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(Id.of("sbu.alert.line")).isEmpty());
    }

    @Test
    void professorOnlyInDungeonAndOnlyFromBoss() {
        location("hub");
        professor();
        assertTrue(values.get(PROFESSOR_TENTHS).isEmpty());
        location("dungeon");
        game.accept(new Facts.Chat(GameText.of("Party > [MVP+] Alex: Oh? You found my Guardians' one weakness?"), false));
        assertTrue(values.get(PROFESSOR_TENTHS).isEmpty());
        professor();
        assertEquals(30L, values.get(PROFESSOR_TENTHS).orElseThrow());
        advance(900);
        assertEquals(21L, values.get(PROFESSOR_TENTHS).orElseThrow());
        assertTrue(card().contains("Cast in 2.1s"));
        advance(2100);
        advance(100);
        assertEquals(List.of(Map.of("seconds", 3.0)), cues);
        assertEquals("Cast Fire Freeze", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertTrue(card().contains("Cast now"));
        advance(2900);
        assertEquals(Element.EMPTY, content(values));
        assertTrue(values.get(PROFESSOR_TENTHS).isEmpty());
    }

    @Test
    void changingSettingsRecomputesTheCircleAndGroupsReminders() {
        click();
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.NAME_TAG, "[Lv90] Zombie 2,000/2,000❤", 2, 66, 0, .5, 1),
                new SeenEntity(2, SeenEntity.NAME_TAG, "[Lv90] Guardian 2,000/2,000❤", -4, 66, 0, .5, 1))));
        settings.set(RADIUS, 3.0);
        assertEquals(1L, values.get(IN_CIRCLE).orElseThrow());
        settings.set(RADIUS, 5.0);
        settings.set(IMMUNE, "Manticore, zOmBiE");
        assertEquals(1L, values.get(IN_CIRCLE).orElseThrow());
        settings.reset(IMMUNE);
        settings.set(RING, false);
        assertEquals(2, shapes().size());
        advance(4000);
        settings.set(DELAY_SECONDS, 4.0);
        assertEquals(2L, values.get(FROZEN).orElseThrow());
        settings.set(TITLE, true);
        settings.set(SOUND, false);
        settings.set(FREEZE_SECONDS, 6.0);
        advance(1000);
        advance(100);
        assertEquals(List.of(Map.of("count", 2L, "seconds_left", 5L)), ending);
        assertEquals(List.of("title Freeze again"), game.alerts());
    }

    @Test
    void mutedProfessorCueCanBeRetimedOrDisabled() {
        settings.set(PROFESSOR_ALERT, false);
        professor();
        advance(2000);
        settings.set(PROFESSOR_SECONDS, 2.1);
        assertEquals(1L, values.get(PROFESSOR_TENTHS).orElseThrow());
        advance(100);
        assertEquals(List.of(Map.of("seconds", 2.1)), cues);
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(Id.of("sbu.alert.line")).isEmpty());
        settings.set(PROFESSOR, false);
        professor();
        assertEquals(Element.EMPTY, content(values));
    }

    @Test
    void changingIslandClearsEverything() {
        professor();
        click();
        spend();
        zombie();
        location("hub");
        cleared();
        assertEquals(1L, values.get(CASTS).orElseThrow());
    }

    @Test
    void disablingClearsEverything() {
        settings.set(PROFESSOR_SECONDS, 6.0);
        professor();
        click();
        spend();
        zombie();
        advance(5000);
        settings.set(Setting.toggle("combat.fire_freeze.enabled", true), false);
        game.kernel().features().refresh();
        cleared();
    }

    private void cleared() {
        advance(1000);
        for (var key : List.of(PHASE, LANDS_TENTHS, IN_CIRCLE, FROZEN, FROZEN_TENTHS, READY_SECONDS,
                CONFIRMED, PROFESSOR_TENTHS)) assertTrue(values.get(key).isEmpty(), key.toString());
        assertEquals(Element.EMPTY, content(values));
        assertTrue(shapes().isEmpty());
        assertTrue(cues.isEmpty());
    }

    private void sound(String id, float pitch, float volume, Vec3 at) {
        game.kernel().events().post(new SoundHeard(id, pitch, volume, at, false, now.toEpochMilli()));
    }

    private void charge(float pitch, Vec3 at) { sound(FreezeSounds.CHARGE, pitch, .2f, at); }
    private List<String> labels() {
        return shapes().stream().filter(Shape.Label.class::isInstance).map(s -> ((Shape.Label) s).text()).toList();
    }

    @Test
    void theSoundsTimeTheOwnCircleAndConfirmIt() {
        click();
        advance(150);
        charge(2, new Vec3(.5, 64, .5));
        assertTrue(values.get(CONFIRMED).orElseThrow());
        assertEquals(List.of(Map.of("confirmed", true, "island", "dungeon")), casts);
        assertEquals(50L, values.get(LANDS_TENTHS).orElseThrow(), "Counted from the server's sound");
        assertTrue(labels().isEmpty(), "Not a second circle");
        spend();
        assertEquals(1, casts.size());
        advance(1000);
        charge(1.4f, new Vec3(0, 64, 0));
        assertEquals(38L, values.get(LANDS_TENTHS).orElseThrow(), "A late server moves the impact");
        sound(FreezeSounds.LAND, .492f, .6f, new Vec3(0, 64, 0));
        assertEquals(1, landed.size());
    }

    @Test
    void aTeammatesCircleIsMarkedWithoutACardOrAlert() {
        int idle = game.kernel().scheduler().pending();
        var there = new Vec3(3, 64, 0);
        charge(2, there);
        zombie();
        assertEquals(33, shapes().stream().filter(Shape.Line.class::isInstance).count() + 1);
        assertTrue(labels().contains("Freeze 5.0s"), labels().toString());
        advance(2500);
        charge(.75f, there);
        assertTrue(labels().contains("Freeze 2.5s"), labels().toString());
        advance(2500);
        sound(FreezeSounds.LAND, .492f, .6f, there);
        assertTrue(labels().stream().anyMatch(s -> s.startsWith("Frozen 10.0s")), labels().toString());
        assertEquals(Element.EMPTY, content(values));
        assertTrue(casts.isEmpty() && landed.isEmpty() && ending.isEmpty() && game.alerts().isEmpty());
        advance(10_100);
        game.ticks(4);
        assertTrue(shapes().isEmpty());
        assertEquals(idle, game.kernel().scheduler().pending());
    }

    @Test
    void ordinaryGuardiansAndAnvilsMarkNothing() {
        var there = new Vec3(3, 64, 0);
        sound(FreezeSounds.CHARGE, 1, 1, there);
        sound(FreezeSounds.LAND, 1, .6f, there);
        charge(1, there);
        assertTrue(shapes().isEmpty(), "One sound in the middle proves nothing");
        charge(.9f, there);
        assertFalse(shapes().isEmpty(), "Falling as only a charge does");
        settings.set(OTHERS, false);
        assertTrue(shapes().isEmpty());
        charge(2, there);
        assertTrue(shapes().isEmpty());
        settings.set(OTHERS, true);
        charge(2, there);
        assertFalse(shapes().isEmpty());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        assertTrue(shapes().isEmpty(), "Gone after a warp");
    }
}
