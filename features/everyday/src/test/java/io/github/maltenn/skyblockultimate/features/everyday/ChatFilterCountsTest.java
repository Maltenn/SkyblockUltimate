package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.setting.SettingsCatalog;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChatFilterCountsTest {
    private static final Id FILTER = Id.of("everyday.chat_filter");

    @Test void selectiveHollowsAndHubFilters(@TempDir Path folder) {
        var harness = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.warp("mini1", "crystal_hollows", "Apple", "00000000-0000-0000-0000-000000000001");
        var settings = harness.kernel().settings();
        var filter = harness.services().chatFilter();
        settings.set(ChatFilters.METAL_ON, true);
        settings.set(ChatFilters.SPADE_ON, true);
        assertTrue(filter.decide("PICK IT UP!").keeps());
        for (String example : FilterPatterns.METAL.examples()) {
            boolean tool = example.contains("Scavenged");
            assertEquals(tool, filter.decide(example).keeps());
            assertEquals(tool, filter.decide("PICK IT UP!").keeps());
            assertTrue(filter.decide("Alex: " + example).keeps());
        }
        assertTrue(filter.decide("Follow the arrows!").keeps());
        assertTrue(filter.decide(FilterPatterns.METAL.examples().getFirst()).hide());
        assertTrue(filter.decide("Alex: hello").keeps());
        assertTrue(filter.decide("PICK IT UP!").keeps());
        harness.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertTrue(filter.decide(FilterPatterns.METAL.examples().getFirst()).keeps());
        settings.set(ChatFilters.COOLDOWNS_ON, true);
        for (String line : FilterPatterns.SPADE.examples()) {
            assertTrue(filter.decide(line).hide());
            assertTrue(filter.decide("Alex: " + line).keeps());
        }
        settings.set(ChatFilters.BURROWS_ON, true);
        for (String line : FilterPatterns.BURROWS.examples()) {
            assertTrue(filter.decide(line).hide(), line);
            assertTrue(filter.decide("Alex: " + line).keeps());
        }
        assertTrue(filter.decide("RARE DROP! You dug out a Minos Relic!").keeps());
        harness.ticks(20);
        assertEquals(5L, harness.session().values().get(Id.of("chat_filter.hidden_spade")).orElseThrow());
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void cheapDropsGoOnlyWithAKnownPrice(@TempDir Path folder) {
        var harness = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.warp("mini1", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        harness.prices().name("FOUL_FLESH", "Foul Flesh").lowestBin("FOUL_FLESH", 900);
        harness.kernel().settings().set(ChatFilters.CHEAP_DROPS_ON, true);
        var filter = harness.services().chatFilter();
        assertTrue(filter.decide("RARE DROP! (2x Foul Flesh)").hide());
        assertTrue(filter.decide("RARE DROP! (20x Foul Flesh)").keeps());
        assertTrue(filter.decide("RARE DROP! Something New").keeps());
        assertTrue(filter.decide("PET DROP! Foul Flesh").keeps());
        assertTrue(filter.decide("Alex: RARE DROP! Foul Flesh").keeps());
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void adsHideOtherPlayersOnly(@TempDir Path folder) {
        var harness = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.services().setParty(new Party() {
            @Override public boolean available() { return false; }
            @Override public Optional<String> localId() { return Optional.empty(); }
            @Override public Optional<String> localName() { return Optional.of("Alex"); }
            @Override public boolean refresh() { return false; }
            @Override public Optional<String> name(String uuid) { return Optional.empty(); }
            @Override public Optional<String> uuid(String name) { return Optional.empty(); }
            @Override public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        harness.warp("mini1", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        harness.kernel().settings().set(ChatFilters.ADS_ON, true);
        var filter = harness.services().chatFilter();
        assertTrue(filter.decide("[12] ⚡ [MVP+] Other: selling a hat").hide());
        for (String line : List.of("[12] ⚡ [MVP+] Alex: selling a hat", "Alex ♲: selling a hat",
                "[NPC] Adventurer: I sell talismans!", "[BOSS] Livid: Carry on!", "[MOB] Hideyho: Visit me!")) {
            assertTrue(filter.decide(line).keeps(), line);
        }
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void presetIsFirstOptionInChatSearch() {
        var catalog = new SettingsCatalog(new GeneratedModule().modules(), (key, fallback) -> fallback);
        // Found by its name, a feature with many settings folds them; opened, the preset comes first.
        assertTrue(catalog.rows("chat").stream().anyMatch(row -> row.kind() == SettingsCatalog.Kind.FEATURE
                && row.feature().id().equals(FILTER)));
        var options = catalog.rows("").stream().filter(row -> row.kind() == SettingsCatalog.Kind.OPTION
                && row.feature().id().equals(FILTER)).toList();
        assertEquals(106, options.size());
        assertEquals(ChatFilters.PRESET, options.getFirst().setting());
        assertEquals(8, SettingsCatalog.split(options).main().size());
    }

    @Test
    void batchesOnlyOurHidesAndKeepsChatSubscribersAndHudWorking(@TempDir Path folder) {
        var harness = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        var settings = harness.kernel().services().get(Settings.class);
        var values = harness.kernel().services().get(Values.class);
        var filter = harness.services().chatFilter();
        assertFalse(harness.hud().widgets().contains(FILTER));
        settings.set(ChatFilters.HUD, true);
        assertEquals(Show.WHEN_ACTIVE, harness.hud().defaultShow(FILTER));
        // The switch is off by default and is what adds the card, so turning it on has to show it at once.
        assertTrue(harness.hud().widget(FILTER).shownByDefault());
        settings.set(ChatFilters.WARPING_ON, true);
        settings.set(ChatFilters.GUILD_EXP_ON, true);
        var seen = new ArrayList<String>();
        String line = "+70 Event EXP";
        var subscription = harness.chat().on(FILTER, FilterPatterns.GUILD_EXP, match -> seen.add(line));
        assertTrue(filter.decide("Warping...").hide());
        assertTrue(filter.decide("Warping...").hide());
        assertTrue(filter.decide(line).hide());
        // ReplayHarness exposes display decisions and the original game facts separately.
        harness.accept(new Facts.Chat(GameText.of(line), false));
        subscription.close();
        assertEquals(List.of(line), seen);
        assertTrue(filter.decide("Someone: hello").keeps());
        harness.ticks(19);
        assertTrue(values.get(ChatFilters.HIDDEN).isEmpty());
        harness.ticks(1);
        assertEquals(3L, values.get(ChatFilters.HIDDEN).orElseThrow());
        assertEquals(2L, values.get(Id.of("chat_filter.hidden_warping")).orElseThrow());
        assertEquals(1L, values.get(Id.of("chat_filter.hidden_guild_exp")).orElseThrow());
        assertTrue(values.get(Id.of("chat_filter.hidden_ads")).isEmpty());
        assertEquals("guild_exp", values.get(ChatFilters.LAST_CATEGORY).orElseThrow());
        assertEquals(line, values.get(ChatFilters.LAST_LINE).orElseThrow());
        assertEquals(2L, values.get(ChatFilters.ACTIVE).orElseThrow());
        assertEquals(Ui.card(Ui.row("Hidden", "3 lines"), Ui.row("Last", "guild exp")),
                ChatFilters.content(values));

        settings.set(ChatFilters.PRESET, "quiet");
        harness.ticks(20);
        assertEquals(9L, values.get(ChatFilters.ACTIVE).orElseThrow());
        harness.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "dungeon", null));
        assertTrue(filter.decide("Tank Milestone 3").hide());
        harness.ticks(20);
        assertEquals(10L, values.get(ChatFilters.ACTIVE).orElseThrow());
        assertEquals(4L, values.get(ChatFilters.HIDDEN).orElseThrow());
        settings.set(ChatFilters.HUD, false);
        assertFalse(harness.hud().widgets().contains(FILTER));
        harness.accept(new Facts.Connection(false));
        assertTrue(values.get(ChatFilters.HIDDEN).isEmpty());
        assertTrue(values.get(Id.of("chat_filter.hidden_warping")).isEmpty());
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    @Test
    void showingOneKindAgainKeepsTheRestOfThePreset(@TempDir Path folder) {
        var harness = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.warp("mini1", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        var settings = harness.kernel().settings();
        var filter = harness.services().chatFilter();
        settings.set(ChatFilters.PRESET, "quiet");
        assertTrue(filter.decide("Warping...").hide());
        var entry = filter.hiddenLines().entries().getFirst();
        assertEquals("Warping...", entry.text());
        var kind = entry.kind().orElseThrow();
        var others = ChatFilters.CATEGORIES.stream().filter(ChatFilters.Category::inPreset).toList();
        kind.showAgain().run();
        assertTrue(filter.decide("Warping...").keeps());
        assertEquals("off", settings.get(ChatFilters.PRESET));
        assertEquals(others.size() - 1, others.stream().filter(other -> settings.get(other.setting())).count());
    }
}
