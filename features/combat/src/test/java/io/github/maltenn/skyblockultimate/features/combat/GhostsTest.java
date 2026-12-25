package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.Ghosts.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AuctionPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GhostsTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private List<String> lines;
    private Settings settings;
    private Tracker tracker;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        lines = Lines.of(game);
        game.prices().name("SORROW", "Sorrow").lowestBin("SORROW", 1_200_000)
                .name("VOLTA", "Volta").lowestBin("VOLTA", 500)
                .name("COAL", "Enchanted Coal").lowestBin("COAL", 100);
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        tracker = game.kernel().services().get(Trackers.class).tracker(TRACKER);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mining_3", "The Mist");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String island, String area) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
        board(area);
    }

    private void board(String area) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m1A"), GameText.of("⏣ " + area))));
    }

    private void tab(String line) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Bestiary:"), GameText.of(" " + line))));
    }

    private void chat(String line, String... hover) {
        game.accept(new Facts.Chat(GameText.of(line), false, List.of(hover)));
    }

    private void xp(String skill) {
        var empty = OptionalDouble.empty();
        game.kernel().events().post(new SkillXpGained(skill, 150, empty, empty, empty));
    }

    private void purse(long amount) {
        game.kernel().events().post(new PurseChanged(0, amount));
    }

    private List<Map<String, Object>> listen(String name) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("ghosts." + name), events::add);
        return events;
    }

    @Test
    void bestiaryDifferences() {
        tab("Ghost 21: 29,614/40,000");
        assertEquals(0L, values.get(KILLS).orElseThrow());
        tab("Ghost 21: 29,620/40,000");
        xp("Combat");
        assertEquals(6L, values.get(KILLS).orElseThrow());
        assertEquals("bestiary", values.get(SOURCE).orElseThrow());
        tab("Ghost 21: 29,820/40,000");
        assertEquals(6L, values.get(KILLS).orElseThrow());
        tab("Ghost 21: 29,823/40,000");
        assertEquals(9L, values.get(KILLS).orElseThrow());
    }

    @Test
    void fallbackAndMax() {
        for (int i = 0; i < 3; i++) xp("Combat");
        xp("Mining");
        assertEquals(3L, values.get(KILLS).orElseThrow());
        assertEquals(450, tracker.session("combat_xp"));
        assertEquals("xp", values.get(SOURCE).orElseThrow());
        assertTrue(content(values).toString().contains("add Bestiary to /widget"));
        tab("Ghost 25: MAX");
        xp("Combat");
        assertEquals("MAX", values.get(LEVEL).orElseThrow());
        assertTrue(values.get(COUNT).isEmpty());
        assertEquals(4L, values.get(KILLS).orElseThrow());
        assertFalse(content(values).toString().contains("/widget"));
    }

    @Test
    void forcedBestiaryAndStaleWidget() {
        settings.set(KILL_SOURCE, "bestiary");
        xp("Combat");
        assertEquals("none", values.get(SOURCE).orElseThrow());
        assertEquals(0L, values.get(KILLS).orElseThrow());
        settings.set(KILL_SOURCE, "auto");
        tab("Ghost 21: 29,614/40,000");
        now = now.plusSeconds(61);
        game.ticks(21);
        assertEquals("xp", values.get(SOURCE).orElseThrow());
        xp("Combat");
        tab("Ghost 21: 29,616/40,000");
        assertEquals(2L, values.get(KILLS).orElseThrow());
        tab("Zombie 21: 29,614/40,000");
        assertEquals("xp", values.get(SOURCE).orElseThrow());
    }

    @Test
    void dropsAndThresholds() {
        var sorrows = listen("sorrow");
        var drops = listen("drop");
        tab("Ghost 21: 29,614/40,000");
        tab("Ghost 21: 29,654/40,000");
        chat("RARE DROP! Sorrow (+210% \uE01A Magic Find)");
        assertEquals(40L, sorrows.getFirst().get("kills_since_previous"));
        assertEquals(0L, values.get(SINCE).orElseThrow());
        assertEquals(210.0, values.get(MF).orElseThrow());
        assertEquals(1200000L, values.get(PROFIT_SESSION).orElseThrow());
        game.ticks(1);
        assertTrue(lines.getFirst().endsWith("after 40 kills"));
        chat("RARE DROP! Volta");
        assertEquals(210.0, values.get(MF).orElseThrow());
        assertEquals("Sorrow 1 · Volta 1", values.get(DROPS).orElseThrow());
        chat("RARE DROP! Plasma");
        assertTrue(values.get(UNPRICED).orElseThrow());
        assertFalse(drops.getLast().containsKey("value"));
        assertFalse(drops.getLast().containsKey("mf"));
        assertEquals(1, lines.size());
        settings.set(ALERT_VALUE, 0L);
        chat("RARE DROP! Plasma");
        chat("RARE DROP! Volta");
        game.ticks(1);
        assertEquals(3, lines.size());
    }

    @Test
    void coinsAndBag() {
        var bags = listen("bag_of_cash");
        purse(500);
        purse(20000);
        game.accept(new Facts.MenuOpened(1, GameText.of("Slayer"), 54));
        purse(500);
        game.accept(new Facts.MenuClosed(1));
        assertEquals(500L, values.get(COINS).orElseThrow());
        chat(GhostPatterns.BAG.examples().getFirst());
        purse(1000000);
        assertEquals(1000500L, values.get(COINS).orElseThrow());
        assertEquals(1000500L, values.get(PROFIT_SESSION).orElseThrow());
        assertEquals(List.of(Map.of()), bags);
        assertTrue(lines.contains("Bag of cash · 1M coins"));
    }

    @Test
    void activeRatesAndSessionReset() {
        xp("Combat");
        now = now.plusSeconds(30);
        purse(500);
        assertEquals(120.0, values.get(KPH).orElseThrow());
        assertEquals(18000.0, values.get(XPH).orElseThrow());
        assertEquals(60000L, values.get(CPH).orElseThrow());
        assertEquals(60000L, values.get(PPH).orElseThrow());
        tracker.resetSession();
        game.ticks(21);
        assertEquals(0L, values.get(KILLS).orElseThrow());
        assertEquals(1L, values.get(TOTAL).orElseThrow());
        assertEquals(1L, values.get(SINCE).orElseThrow());
        assertEquals(0L, values.get(PPH).orElseThrow());
    }

    @Test
    void combos() {
        var events = listen("kill_combo_ended");
        for (String combo : List.of("32", "1,187", "1.186", "1,", "40")) {
            chat("Your Kill Combo has expired! You reached a " + combo + " Kill Combo!");
        }
        assertEquals(4, events.size());
        assertEquals(1186L, events.get(2).get("combo"));
        assertEquals(1187L, values.get(BEST).orElseThrow());
        assertEquals(Map.of("combo", 40L, "best", 1187L), events.getLast());
    }

    @Test
    void sacks() {
        String summary = "[Sacks] +5 items. (Last 30s.)";
        String rows = "+3 Volta (Combat Sack)\n+2 Enchanted Coal (Mining Sack)\n-1 Enchanted Coal (Mining Sack)";
        chat(summary, rows);
        assertEquals(200L, values.get(PROFIT_SESSION).orElseThrow());
        assertTrue(values.get(DROPS).isEmpty());
        settings.set(SACK_LOOT, false);
        chat(summary, rows);
        assertEquals(2, tracker.session("sack_Enchanted Coal"));
        assertEquals(0, tracker.session("sack_Volta"));
    }

    /** A sack that compacts reports the raw items in, the raw items out and what they became. */
    @Test
    void compactedSacksCountOnce() {
        game.prices().name("COAL", "Coal").name("ENCHANTED_COAL", "Enchanted Coal").name("ENCHANTED_COAL_BLOCK", "Enchanted Coal Block");
        chat("[Sacks] +170 items. (Last 30s.)", "+170 Coal (Mining Sack)\n+3 Enchanted Coal (Mining Sack)",
                "-320 Coal (Mining Sack)");
        assertEquals(170, tracker.session("sack_Coal"));
        assertEquals(1, tracker.session("sack_Enchanted Coal"));
    }

    /** Every island change starts the features again, so a listener that stays adds up for the whole evening. */
    @Test
    void collectedAuctionsHaveNoListenerLeftOnceTheFeaturesStop() {
        assertTrue(game.chat().listening().contains(AuctionPatterns.COLLECTED));
        for (String id : List.of("combat.ghosts", "combat.slayer_profit")) {
            settings.set(Setting.toggle(id + ".enabled", true), false);
        }
        game.kernel().features().refresh();
        assertFalse(game.chat().listening().contains(AuctionPatterns.COLLECTED));
    }

    @Test
    void gatesAndBaseline() {
        tab("Ghost 21: 29,614/40,000");
        board("Royal Mines");
        assertFalse(values.get(IN_MIST).orElseThrow());
        assertSame(Element.EMPTY, content(values));
        chat("RARE DROP! Sorrow");
        purse(500);
        xp("Combat");
        tab("Ghost 21: 29,624/40,000");
        assertEquals(29624, tracker.total("bestiary_kills"));
        board("The Mist");
        tab("Ghost 21: 29,625/40,000");
        chat("[MVP+] Someone: RARE DROP! Sorrow (+210% \uE01A Magic Find)");
        assertEquals(1L, values.get(KILLS).orElseThrow());
        location("combat_3", "The Mist");
        chat("RARE DROP! Sorrow");
        purse(500);
        xp("Combat");
        assertSame(Element.EMPTY, content(values));
        assertEquals(0, tracker.total("profit"));
        assertEquals(1, tracker.total("kills"));
    }

    @Test
    void npcValuation() {
        game.prices().valuation(Valuation.NPC).npc("SORROW", 90);
        tab("Ghost 21: 29,614/40,000");
        chat("RARE DROP! Sorrow");
        assertEquals(90L, values.get(PROFIT_SESSION).orElseThrow());
        assertTrue(Ghosts.content(values).toString().contains("NPC"));
    }

    private void wear() {
        game.session().values().publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.ARMOR_HELMET).set(
                io.github.maltenn.skyblockultimate.domain.item.ItemReader.read(Map.of("id",
                        io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops.HELMET), "Hat", List.of(), 1).orElseThrow());
    }

    @Test
    void theArchfiendHelmetDoublesOrDeletesADrop() {
        wear();
        chat("RARE DROP! Volta");
        chat("WOMP WOMP! You just DELETED a Volta!");
        chat("RARE DROP! Sorrow");
        chat("JACKPOT! You just DOUBLED a Sorrow!");
        game.ticks(10);
        assertEquals("Sorrow 2", values.get(DROPS).orElseThrow());
    }

    @Test
    void aDropTheHelmetStillHoldsCountsWhenYouWarpAway() {
        var drops = listen("drop");
        wear();
        chat("RARE DROP! Sorrow");
        assertTrue(drops.isEmpty());
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(1, drops.size());
        assertEquals(1L, drops.getFirst().get("count"));
    }

    @Test
    void aWidgetBeforeTheProfileIdStaysTheSource() {
        tab("Ghost 21: 29,614/40,000");
        assertEquals("bestiary", values.get(SOURCE).orElseThrow());
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");
        assertEquals("bestiary", values.get(SOURCE).orElseThrow());
        assertEquals("21", values.get(LEVEL).orElseThrow());
        assertEquals(0L, values.get(KILLS).orElseThrow());
    }
}
