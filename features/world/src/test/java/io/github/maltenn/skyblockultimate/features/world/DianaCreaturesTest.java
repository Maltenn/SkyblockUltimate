package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaCreatures.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DianaCreaturesTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private long now;
    private final List<Map<String, Object>> digs = new ArrayList<>();
    private final List<Map<String, Object>> streaks = new ArrayList<>();
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);

    private void start(boolean all) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.diana_mobs"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), all ? module : only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        settings.set(STREAK_LINE, true);
        tracker = game.kernel().services().get(Trackers.class).tracker(TRACKER);
        game.services().triggers().listen(DUG, digs::add);
        game.services().triggers().listen(STREAK, streaks::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.showEveryCard();
    }

    private void dig(String name) {
        game.accept(new Facts.Chat(GameText.of("Look out! You dug out a " + name + "!"), false, List.of()));
    }

    private Object value(String key) {
        return values.get(Id.of("diana." + key)).orElseThrow();
    }

    private String hud() {
        game.hud().setExpanded(true);
        var canvas = new TextCanvas(240, 120);
        game.hud().frame(canvas, new HudSpace(1400, 1000, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    /** Griffin check says when a spade is held. Without it, not even here, the item itself does. */
    @Test
    void theSpadeShowsTheCardWithoutGriffinCheck() {
        now = 1750000000000L;
        start(false);
        dig("Minotaur");
        now += 3_600_000;
        game.ticks(40);
        assertTrue(game.session().values().get(Id.of("diana.creatures_card")).isEmpty());
        values.publish(SkyblockValues.HELD_ITEM).set(DianaGearReadTest.item("ANCESTRAL_SPADE", "SPADE"));
        assertTrue(game.session().values().get(Id.of("diana.creatures_card")).isPresent());
    }

    private void nextPage() {
        assertTrue(game.hud().click(Id.of("world.diana_mobs")));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertFalse(game.alerts().stream().anyMatch(s -> s.startsWith("chat ")));
    }

    @Test
    void digAndRareResults() {
        start(false);
        dig("Ancient Gaia Construct");
        assertEquals(Map.of("species", "gaia_construct", "name", "Gaia Construct", "rare", false,
                "session", 1L, "term", 1L, "profile", 1L), digs.getFirst());
        now += 1000;
        dig("Sphinx");
        assertEquals(2L, value("creatures_session"));
        assertEquals(2L, value("creatures_term"));
        assertEquals(2L, value("creatures_profile"));
        assertInstanceOf(Double.class, value("creatures_per_hour"));
        assertEquals("sphinx", value("last_creature"));
        assertEquals(0L, value("since_sphinx"));
        assertEquals(2L, value("since_minos_inquisitor"));
        assertEquals(Map.of("kind", "sphinx", "since", 1L, "seconds", -1L, "partial", true,
                "back_to_back", false, "average", 1.0), streaks.getFirst());
        assertTrue(values.get(LINE).orElseThrow().contains("after 1 mob (since counting began)"));
        assertTrue(game.alerts().isEmpty());
        settings.set(SOUND, true);
        now += 1000;
        dig("Sphinx");
        assertEquals("Sphinx back to back!", game.lastLine());
        assertEquals(List.of("sound PING"), game.alerts());
        assertEquals(1L, streaks.getLast().get("seconds"));
        nextPage();
        assertTrue(hud().contains("avg"));
        nextPage();
        assertTrue(hud().contains("Since King Minos"));
        nextPage();
        assertTrue(hud().contains("Total"));
    }

    @Test
    void onlyOwnHubRitualLines() {
        start(false);
        var ritual = values.publish(RITUAL);
        ritual.set(false);
        dig("Sphinx");
        assertFalse(hud().contains("Diana mobs"));
        ritual.set(true);
        dig("Manticore");
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "garden", null));
        dig("King Minos");
        assertEquals(1, digs.size());
        assertEquals(1, tracker.total("all"));
        assertFalse(hud().contains("Diana mobs"));
    }

    @Test
    void duplicateGuardIsForWholeLines() {
        start(false);
        dig("Minos Hunter");
        now += 100;
        dig("Sphinx");
        dig("Minos Hunter");
        assertEquals(2, digs.size());
        now += 900;
        dig("Minos Hunter");
        assertEquals(3L, value("creatures_profile"));
        assertEquals(2L, digs.getLast().get("profile"));
    }

    @Test
    void sessionResetAndCardLifetime() {
        start(false);
        assertFalse(hud().contains("Diana mobs"));
        var spade = values.publish(SPADE);
        spade.set(true);
        assertTrue(hud().contains("Diana mobs"));
        settings.set(SCOPE, "session");
        dig("Mystery Beast");
        spade.set(false);
        assertTrue(hud().contains("Mystery Beast"));
        tracker.resetSession();
        game.ticks(20);
        assertEquals(0L, value("creatures_session"));
        assertFalse(hud().contains("Mystery Beast"));
        settings.set(SCOPE, "profile");
        assertTrue(hud().contains("Mystery Beast"));
        now += 600_000;
        game.ticks(20);
        assertFalse(hud().contains("Diana mobs"));
        settings.set(HUD_ALWAYS, true);
        assertTrue(hud().contains("Diana mobs"));
        settings.set(Setting.toggle("world.diana_mobs.enabled", true), false);
        game.kernel().features().refresh();
        assertFalse(hud().contains("Diana mobs"));
    }

    @Test
    void petFallbackAndSettings() {
        start(false);
        var pet = values.publish(PET);
        pet.set("Griffin");
        values.publish(RARITY).set("RARE");
        dig("Minos Hunter");
        assertEquals(0L, value("since_sphinx"));
        // Neither can come out for a Rare Griffin.
        assertFalse(hud().contains("Since King Minos"));
        assertFalse(hud().contains("Since Sphinx"));
        settings.set(GATE, false);
        dig("Gaia Construct");
        assertEquals(1L, value("since_sphinx"));
        nextPage();
        assertTrue(hud().contains("Since Sphinx"));
        settings.set(GATE, true);
        pet.set("Tiger");
        dig("Siamese Lynx");
        assertEquals(2L, value("since_sphinx"));
        values.publish(GRIFFIN).set("EPIC");
        settings.set(DianaRare.EXTRA_NAMES, "Mystery Beast");
        settings.set(STREAK_LINE, false);
        dig("Manticore");
        dig("Mystery Beast");
        assertEquals(2L, value("since_sphinx"));
        assertEquals("other_rare", streaks.getLast().get("kind"));
        assertEquals(1L, streaks.getLast().get("since"));
        assertTrue(values.get(LINE).isEmpty());
    }

    @Test
    void learnedSpeciesSurvivesReactivationAndExtraNameChanges() {
        start(false);
        settings.set(DianaRare.EXTRA_NAMES, "Mystery Beast");
        dig("Mystery Beast");
        settings.set(DianaRare.EXTRA_NAMES, "");
        var enabled = Setting.toggle("world.diana_mobs.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(hud().contains("mystery beast"));
        assertTrue(hud().contains("100.0%"));
        settings.set(PERCENT, false);
        assertFalse(hud().contains("100.0%"));
        now += 1000;
        dig("Mystery Beast");
        assertEquals(false, digs.getLast().get("rare"));
        assertEquals(2L, digs.getLast().get("profile"));
        assertEquals(1, streaks.size());
    }

    @Test
    void bothListenersReceiveOneDig() {
        start(true);
        var announced = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(DianaRare.DUG, announced::add);
        dig("Minos Inquisitor");
        assertEquals(1, announced.size());
        assertEquals(1, digs.size());
        assertEquals(1, streaks.size());
        assertEquals(announced.getFirst().get("kind"), streaks.getFirst().get("kind"));
        assertEquals(List.of("title Minos Inquisitor!", "sound MOB"), game.alerts());
    }

    private void cocoon(String name) {
        game.accept(new Facts.Chat(GameText.of("CAUGHT! You cocooned a " + name + "!"), false, List.of()));
    }

    @Test
    void cocoonsCountYourOwnCreatureWithoutTouchingTheStreaks() {
        start(false);
        var hatched = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(HATCHED, hatched::add);
        dig("Gaia Construct");
        now += 1000;
        dig("Empyrean Minos Inquisitor");
        cocoon("Empyrean Minos Inquisitor");
        cocoon("Gaia Construct");
        cocoon("Crypt Ghoul");
        assertEquals(3L, value("creatures_session"));
        assertEquals(1L, value("creatures_cocooned"));
        assertEquals(1, hatched.size());
        assertEquals("minos_inquisitor", hatched.getFirst().get("species"));
        assertEquals(0L, value("since_minos_inquisitor"));
        assertEquals(2L, value("since_sphinx"));
        assertEquals(1, streaks.size());
        now += 1000;
        dig("Minos Inquisitor");
        assertEquals(true, streaks.getLast().get("back_to_back"));
        now += 600_000;
        cocoon("Minos Inquisitor");
        settings.set(COCOONS, false);
        now += 1000;
        dig("Harpy");
        cocoon("Harpy");
        assertEquals(1, hatched.size());
        assertEquals(1L, tracker.total("cocoon.minos_inquisitor"));
    }

    @Test
    void countRowsFollowDigsResetsSettingsAndProfiles() {
        start(false);
        values.publish(SPADE).set(true);
        settings.set(SCOPE, "session");
        dig("Gaia Construct");
        assertTrue(hud().contains("Gaia Construct"));
        // The same total as before the reset, with another creature behind it.
        tracker.resetSession();
        now += 1000;
        dig("Minos Hunter");
        assertTrue(hud().contains("Minos Hunter"));
        assertFalse(hud().contains("Gaia Construct"));
        settings.set(SCOPE, "profile");
        assertTrue(hud().contains("50.0%"));
        settings.set(PERCENT, false);
        assertFalse(hud().contains("50.0%"));
        settings.set(ROWS, 1L);
        assertFalse(hud().contains("Minos Hunter"));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Banana"), false, List.of()));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false, List.of()));
        assertEquals(0L, value("creatures_profile"));
        assertFalse(hud().contains("Gaia Construct"));
    }
}
