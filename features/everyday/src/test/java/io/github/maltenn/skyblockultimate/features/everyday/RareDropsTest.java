package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.ChatAlerts.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RareDropsTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private final List<Map<String, Object>> drops = new ArrayList<>();
    private static final String CORE = "CRAZY RARE DROP! Judgement Core";

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("drop.rare"), drops::add);
        profile("Apple", 1);
        // The collection log's own new-slot cue is tested in CollectionLogTest.
        settings.set(CollectionLog.SOUND, "none");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    @Test
    void rulesAndTitleIncludeCurrentDrop() {
        chat(CORE);
        now = now.plusSeconds(60);
        chat(CORE);
        assertEquals(2, drops.size());
        assertEquals(2L, drops.getLast().get("total"));
        assertEquals(60L, drops.getLast().get("since_seconds"));
        assertEquals(0L, drops.getLast().get("drops_since"));
        settings.set(TITLE_TEXT, "{item} #{total}");
        chat(CORE);
        assertTrue(game.alerts().contains("title Judgement Core #3"));
        chat("VERY RARE DROP! (2x Foul Flesh)");
        assertEquals("Foul Flesh", drops.getLast().get("item"));
        assertEquals(2L, drops.getLast().get("count"));
        assertEquals(2L, drops.getLast().get("session"));
    }

    @Test
    void gatesOnlyAffectAnnouncements() {
        chat("PET DROP! Rat");
        // The banner of the collection log is not on screen here, so the notice comes after half a second.
        game.ticks(10);
        assertEquals(List.of("sound RARE", "title Rat"), game.alerts());
        settings.set(PETS, false);
        chat("PET DROP! Rat");
        settings.set(ALWAYS, "Sorrow, judgement core");
        settings.set(NEVER, "JUDGEMENT CORE");
        settings.set(LINE, true);
        chat(CORE);
        assertEquals(3, drops.size());
        assertEquals(2, game.alerts().size());
        chat("RARE DROP! Sorrow");
        assertTrue(game.alerts().contains("title Sorrow"));
        assertEquals("chat [SBU] Sorrow · #1 · first on this profile", game.alerts().getLast());
        assertTrue(game.hovers().getLast().contains("Lifetime 1"));
    }

    private long heard(String drop) {
        long before = game.alerts().stream().filter(line -> line.startsWith("sound")).count();
        chat(drop);
        return game.alerts().stream().filter(line -> line.startsWith("sound")).count() - before;
    }

    /** Marc's recording 2026-12-30: 96 notices for two cheap drops in 85 minutes of Revenant Horror. */
    @Test
    void aCheapDropOfAGrindIsNewsOnce() {
        game.prices().name("FOUL_FLESH", "Foul Flesh").lowestBin("FOUL_FLESH", 20_000)
                .name("DEAR_FLESH", "Dear Flesh").lowestBin("DEAR_FLESH", 900_000);
        assertEquals(1, heard("VERY RARE DROP! (2x Foul Flesh)"));
        now = now.plusSeconds(60);
        assertEquals(0, heard("VERY RARE DROP! (2x Foul Flesh)"));
        assertEquals(2, drops.size(), "rules and the log still count it");
        assertEquals(1, heard("VERY RARE DROP! Dear Flesh"));
        assertEquals(1, heard("VERY RARE DROP! Dear Flesh"), "worth a word every time");
        assertEquals(1, heard("VERY RARE DROP! Odd Flesh"));
        assertEquals(1, heard("VERY RARE DROP! Odd Flesh"), "without a price nobody knows");
        now = now.plusSeconds(16 * 60);
        assertEquals(1, heard("VERY RARE DROP! (2x Foul Flesh)"));
        settings.set(ALWAYS, "Foul Flesh");
        assertEquals(1, heard("VERY RARE DROP! (2x Foul Flesh)"));
        settings.set(ALWAYS, "");
        settings.set(DROP_LEVEL, "rare");
        assertEquals(1, heard("VERY RARE DROP! (2x Foul Flesh)"));
        settings.set(DROP_LEVEL, "very_rare");
        settings.set(LINE, true);
        assertEquals(1, heard("VERY RARE DROP! (2x Foul Flesh)"), "a player who set the alert up gets it");
        settings.set(LINE, false);
        settings.set(TITLE_TEXT, "Got {name}");
        assertEquals(1, heard("VERY RARE DROP! (2x Foul Flesh)"), "own words too");
    }

    @Test
    void lootshareWindow() {
        settings.set(LINE, true);
        game.services().triggers().fire(Id.of("fishing.lootshare_received"), Map.of());
        now = now.plusSeconds(1);
        chat(CORE);
        assertEquals(true, drops.getLast().get("lootshare"));
        assertTrue(game.alerts().getLast().contains(" loot share"));
        now = now.plusSeconds(4);
        chat(CORE);
        assertEquals(false, drops.getLast().get("lootshare"));
        assertEquals(1L, drops.getLast().get("ls_total"));
    }

    @Test
    void whatWasDugOutIsNoLootShare() {
        game.services().triggers().fire(Id.of("fishing.lootshare_received"), Map.of());
        now = now.plusSeconds(1);
        chat("RARE DROP! You dug out a Griffin Feather!");
        assertEquals(false, drops.getLast().get("lootshare"));
        assertEquals(0L, drops.getLast().get("ls_total"));
    }

    @Test
    void pricesSessionResetAndProfileHistory() {
        game.prices().name("COAL", "Coal").npc("COAL", 10);
        chat("RARE DROP! (2x Coal)");
        assertEquals(20.0, values.get(LAST_VALUE).orElseThrow());
        assertEquals(20.0, values.get(VALUE).orElseThrow());
        game.services().trackers().tracker(Id.of("everyday_drops")).resetSession();
        game.ticks(20);
        assertEquals(0L, values.get(SESSION).orElseThrow());
        assertEquals(1L, values.get(TOTAL).orElseThrow());
        profile("Pear", 2);
        assertTrue(values.get(LAST).isEmpty());
        assertTrue(values.get(LAST_VALUE).isEmpty());
        assertEquals(0L, values.get(TOTAL).orElseThrow());
        chat(CORE);
        profile("Apple", 1);
        assertEquals("Coal", values.get(LAST).orElseThrow());
        chat("RARE DROP! Coal");
        assertEquals(3L, drops.getLast().get("total"));
        assertEquals(1L, drops.getLast().get("session"));
        chat(CORE);
        assertTrue(values.get(LAST_VALUE).isEmpty());
    }

    private Optional<TextInputs.Hint> hint(String text) {
        return game.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.CHAT, text, List.of(), -1));
    }

    @Test
    void shareRequiresAPlayerFill() {
        List<Object> filled = new ArrayList<>();
        game.services().triggers().listen(Id.of("drop.share_filled"), fields -> filled.add(fields.get("item")));
        var empty = hint("!drop").orElseThrow();
        assertEquals(Tone.WARNING, empty.tone());
        assertTrue(empty.replacement().isEmpty());
        chat(CORE);
        var offer = hint(" !DROP ").orElseThrow();
        assertEquals(Tone.SUCCESS, offer.tone());
        assertEquals("/pc RARE DROP! Judgement Core #1", offer.replacement().orElseThrow());
        assertTrue(filled.isEmpty());
        hint(offer.replacement().orElseThrow());
        assertEquals(List.of("Judgement Core"), filled);
        var again = hint("!drop").orElseThrow();
        assertEquals(Tone.WARNING, again.tone());
        assertEquals(offer.replacement(), again.replacement());
        settings.set(SHARE, false);
        assertTrue(hint("!drop").isEmpty());
    }

    @Test
    void npcValuation() {
        game.prices().valuation(Valuation.NPC).name("COAL", "Coal").npc("COAL", 10).lowestBin("COAL", 900);
        chat("RARE DROP! (2x Coal)");
        assertEquals(20, values.get(VALUE).orElseThrow());
        assertTrue(values.get(DropCard.VIEW).orElseThrow().content().toString().contains("NPC"));
    }

    /** Diana's loot, Diana Magic Find and the Collection log count the same drops. */
    @Test
    void dropsStillCountForOthersWithTheAlertsOff() {
        settings.set(ANIMATION, true);
        settings.set(LINE, true);
        settings.set(CollectionLog.BANNER, "off");
        chat(CORE);
        game.ticks(20);
        drops.clear();
        var before = List.copyOf(game.said());
        int alerts = game.alerts().size();
        settings.set(Setting.toggle("everyday.chat_alerts.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        long filled = values.get(CollectionLog.FILLED).orElseThrow();
        chat("CRAZY RARE DROP! (Scythe Blade) (+140% ✯ Magic Find)");
        game.ticks(20);
        assertEquals(1, drops.size());
        assertEquals("Scythe Blade", drops.getFirst().get("item"));
        assertEquals(1L, drops.getFirst().get("count"));
        assertEquals(140L, drops.getFirst().get("magic_find"));
        assertEquals(false, drops.getFirst().get("lootshare"));
        assertEquals(filled + 1, values.get(CollectionLog.FILLED).orElseThrow());
        assertEquals(before, game.said(), "no title, line or chat");
        assertEquals(alerts, game.alerts().size(), "and no sound");
        assertTrue(values.get(SESSION).isEmpty());
        assertTrue(values.get(DropCard.VIEW).isEmpty());
        assertEquals(1.0, game.services().trackers().tracker(Id.of("everyday_drops")).total("drops"));
    }
}
