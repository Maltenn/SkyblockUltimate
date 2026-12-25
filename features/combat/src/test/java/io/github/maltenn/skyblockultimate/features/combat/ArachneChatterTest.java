package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArachneChatterTest {
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b11";
    private static final String BAR = ArachnePatterns.BAR.examples().getFirst();
    private static final String DOWN = "                              ARACHNE DOWN!";
    private static final String BLOW = "            [MVP+] Alex dealt the final blow.";
    private static final String FIRST = "          1st Damager - [MVP+] FlamingZoom - 1,459,691";
    private static final String OWN = "                 Your Damage: 1,155,000 (Position #1)";
    private static final String CALLING = "☄ littlegremlins placed an Arachne's Calling! Something is awakening! (4/4)";
    private static final String CRYSTAL = "☄ SultanHakeem placed an Arachne Crystal! Something is awakening!";
    private static final String SLAYER = "  SLAYER QUEST COMPLETE!";
    private static final List<String> SINGLE = List.of(CALLING, CRYSTAL,
            "☄ littlegremlins placed an Arachne's Calling! Something is awakening! (1/4)",
            "☄ [MVP+] littlegremlins placed an Arachne's Calling! (3/4)",
            "[BOSS] Arachne: The Era of Spiders begins now.", "[BOSS] Arachne: Ahhhh...A Calling...",
            "[BOSS] Arachne: With your sacrifice.");

    private long now = 1_000_000;
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(Arachne.QUIET_OUTSIDE, true);
        game.warp("mini1A", "combat_1", "Apple", PROFILE);
        named("Me");
        area("Spider Mound");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void named(String self) {
        game.accept(new Facts.Entities(self, 0, 70, 0, List.of()));
    }

    private void area(String area) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 mini1A"), GameText.of("⏣ " + area))));
    }

    /** As in the game: the filter decides, and every reader gets the line either way. */
    private boolean shown(String line) {
        boolean kept = game.services().chatFilter().decide(line).keeps();
        game.accept(new Facts.Chat(GameText.of(line), false));
        return kept;
    }

    private void hidden(String... lines) {
        for (String line : lines) assertFalse(shown(line), line);
    }

    private void kept(String... lines) {
        for (String line : lines) assertTrue(shown(line), line);
    }

    @Test
    void placementsAndSpeechOnlyHideOutside() {
        SINGLE.forEach(this::hidden);
        area("Arachne's Burrow");
        SINGLE.forEach(this::hidden);
        area("Arachne's Sanctuary");
        SINGLE.forEach(this::kept);
    }

    @Test
    void resultHidesOutsideAndStaysInside() {
        // Nothing says yet whose bar this is.
        kept(BAR);
        hidden(DOWN, "", BLOW, " ", FIRST, "", BAR);
        kept(BAR, "", FIRST);
        area("Arachne's Sanctuary");
        kept(BAR, DOWN, "", BLOW, FIRST, BAR);
    }

    @Test
    void walkingInOrOutMidResultShowsTheRest() {
        hidden(DOWN, BLOW);
        area("Arachne's Sanctuary");
        kept(FIRST);
        area("Spider Mound");
        kept(FIRST, "", BAR);
        area("Arachne's Sanctuary");
        kept(DOWN);
        area("Spider Mound");
        kept(FIRST, BAR);
    }

    @Test
    void anotherSummaryAlwaysShows() {
        for (String other : List.of(SLAYER, "BROODMOTHER DOWN!", "[MVP+] Alex: gg", "RARE DROP! Tarantula Web")) {
            hidden(DOWN, FIRST);
            kept(other, "", FIRST, BLOW, BAR);
        }
        kept(BAR, SLAYER, BAR);
    }

    @Test
    void resultWithoutAnEndRunsOut() {
        hidden(DOWN, FIRST);
        now += ArachneChatter.RESULT_MILLIS;
        hidden(FIRST);
        now++;
        kept(FIRST, "", BAR, SLAYER, BAR);
    }

    @Test
    void ownLinesStayWithTheirFrame() {
        kept("☄ [MVP+] Me placed an Arachne Crystal! Something is awakening!",
                "☄ me placed an Arachne's Calling! Something is awakening! (2/4)",
                "☄ You placed an Arachne's Calling! Something is awakening! (4/4)");
        hidden(DOWN, "");
        kept("[VIP] Me dealt the final blow.", "");
        hidden(FIRST);
        kept("2nd Damager - [VIP] Me - 1,155,000", OWN, "", BAR);
        hidden(DOWN);
        kept(OWN, "+5 Arachne Fragment");
    }

    @Test
    void unknownAreaOrNameKeepsTheLine(@TempDir Path other) {
        game = ReplayHarness.withServices(other, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().services().get(Settings.class).set(Arachne.QUIET_OUTSIDE, true);
        game.warp("mini1A", "combat_1", "Apple", PROFILE);
        SINGLE.forEach(this::kept);
        kept(DOWN, FIRST, BAR);
        area("Spider Mound");
        kept(CALLING, CRYSTAL);
        hidden("[BOSS] Arachne: Can you compete with this!", DOWN);
        kept(FIRST);
        named("Me");
        hidden(CALLING, CRYSTAL);
    }

    @Test
    void offByDefaultAndSwitchesLive() {
        assertFalse(Arachne.QUIET_OUTSIDE.defaultValue());
        hidden(DOWN);
        settings.set(Arachne.QUIET_OUTSIDE, false);
        SINGLE.forEach(this::kept);
        kept(DOWN, FIRST);
        settings.set(Arachne.QUIET_OUTSIDE, true);
        kept(FIRST, BAR);
        SINGLE.forEach(this::hidden);
    }

    @Test
    void warpEndsTheResultAndOtherIslandsAreLeftAlone() {
        hidden(DOWN);
        game.warp("mini2B", "combat_1", "Apple", PROFILE);
        named("Me");
        area("Spider Mound");
        kept(FIRST, BAR);
        hidden(CALLING);
        game.warp("mini3C", "hub", "Apple", PROFILE);
        area("Village");
        SINGLE.forEach(this::kept);
        kept(DOWN, FIRST);
    }

    @Test
    void hiddenLinesStillRunTheTimers() {
        hidden("☄ littlegremlins placed an Arachne's Calling! Something is awakening! (1/4)",
                "☄ littlegremlins placed an Arachne's Calling! (3/4)");
        assertTrue(values.get(AreaBosses.ARACHNE_STATE).isEmpty());
        assertTrue(values.get(Arachne.STATE).isEmpty());
        hidden(CALLING);
        assertEquals("summoning", values.get(AreaBosses.ARACHNE_STATE).orElseThrow());
        assertEquals(20L, values.get(AreaBosses.ARACHNE_SECONDS).orElseThrow());
        assertEquals("calling", values.get(Arachne.KIND).orElseThrow());
        now += 19_000;
        hidden("[BOSS] Arachne: A befitting welcome!");
        assertEquals("alive", values.get(AreaBosses.ARACHNE_STATE).orElseThrow());
        now += 30_000;
        hidden(DOWN);
        assertEquals("down", values.get(AreaBosses.ARACHNE_STATE).orElseThrow());
        assertEquals(30L, values.get(Arachne.LAST_SECONDS).orElseThrow());
        kept(OWN);
        assertEquals(1_155_000L, values.get(Arachne.DAMAGE).orElseThrow());
    }
}
