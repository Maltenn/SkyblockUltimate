package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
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

class ProfileIconsTest {
    private ReplayHarness harness;
    private Instant now = Instant.EPOCH;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        settings = harness.kernel().services().get(Settings.class);
    }

    @AfterEach
    void checkErrors() {
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    private void tab(String... rows) {
        var entries = new ArrayList<GameText>();
        entries.add(GameText.of("Players (" + rows.length + ")"));
        for (String row : rows) entries.add(GameText.of(row));
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries)).ticks(20);
    }

    @Test
    void decoratesTheAuthorAndPublishesOncePerName() {
        var events = new ArrayList<Map<String, Object>>();
        harness.services().triggers().listen(ProfileIcons.SEEN, events::add);
        tab("[290] Skirtwearer ꀾ♲", "[14] ColombianoGood Ⓑ", "[218] nightdives", "[10] Sunny ☀");
        var values = harness.kernel().services().get(Values.class);
        for (var key : List.of(ProfileIcons.IRONMAN_COUNT, ProfileIcons.BINGO_COUNT, ProfileIcons.STRANDED_COUNT)) {
            assertEquals(1L, values.get(key).orElseThrow());
        }
        var filter = harness.services().chatFilter();
        String line = "Party > [MVP+] Skirtwearer: hi";
        var inserts = filter.decide(line).inserts();
        assertEquals(1, inserts.size());
        var insert = inserts.getFirst();
        assertEquals(line.indexOf(':'), insert.at());
        assertEquals(" ♲", insert.spans().getFirst().text());
        assertEquals(0xAAAAAA, insert.spans().getFirst().rgb());
        assertEquals("Ironman profile · seen in tab", insert.hover().orElseThrow());
        assertEquals(1L, values.get(ProfileIcons.DECORATED).orElseThrow());
        harness.accept(new Facts.Chat(GameText.of(line), false));
        for (String other : List.of("[290] ♫ [VIP] Skirtwearer: hi", "Guild > Skirtwearer [Em]: hi",
                "Officer > Skirtwearer: hey", "Co-op > Skirtwearer: hi", "From Skirtwearer: hi",
                "To [MVP++] Skirtwearer: hi")) {
            assertTrue(filter.decide(other).decorates(), other);
        }
        assertEquals(0x5555FF, filter.decide("ColombianoGood: hi").inserts().getFirst().spans().getFirst().rgb());
        assertEquals(0x55FF55, filter.decide("Sunny: hi").inserts().getFirst().spans().getFirst().rgb());
        for (var other : List.of("nightdives: hi", "Unknown: hi", "[NPC] Skirtwearer: hello",
                "Skirtwearer ♲: hi", "Guild > Skirtwearer [Ⓑ]: hi", "[290] Skirtwearer ♲ is holding [Bow]")) {
            assertTrue(filter.decide(other).keeps(), other);
        }
        tab("[290] Skirtwearer ♲");
        assertEquals(3, events.size());
        assertTrue(events.contains(Map.of("name", "Skirtwearer", "mode", "ironman")));
        filter.add(Id.of("test"), ignored -> Decision.HIDE);
        assertTrue(filter.decide(line).hide());
    }

    @Test
    void modeAndChannelSwitchesApplyIndependentlyAcrossLobbies() {
        tab("[14] ColombianoGood Ⓑ", "[10] Sunny ☀");
        var filter = harness.services().chatFilter();
        harness.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "hub", null));
        tab("[218] nightdives");
        var cases = Map.of(ProfileIcons.PUBLIC, "Sunny: hi", ProfileIcons.GUILD, "Officer > Sunny: hi",
                ProfileIcons.COOP, "Co-op > Sunny: hi", ProfileIcons.PRIVATE, "From Sunny: hi",
                ProfileIcons.BINGO, "Guild > ColombianoGood: hi", ProfileIcons.STRANDED, "To Sunny: hi");
        cases.forEach((setting, line) -> {
            assertTrue(filter.decide(line).decorates(), line);
            settings.set(setting, false);
            assertTrue(filter.decide(line).keeps(), line);
            settings.set(setting, true);
        });
        settings.set(ProfileIcons.REMEMBER, 0L);
        assertTrue(filter.decide("Sunny: hi").keeps());
    }

    @Test
    void switchesAndExpiry() {
        tab("[290] Skirtwearer ♲");
        var filter = harness.services().chatFilter();
        String line = "Party > Skirtwearer: hi";
        for (var setting : List.of(ProfileIcons.IRONMAN, ProfileIcons.PARTY)) {
            settings.set(setting, false);
            assertTrue(filter.decide(line).keeps());
            settings.set(setting, true);
        }
        settings.set(ProfileIcons.HOVER, false);
        tab("[218] nightdives");
        assertTrue(filter.decide(line).inserts().getFirst().hover().isEmpty());
        now = now.plusSeconds(3601);
        assertTrue(filter.decide(line).keeps());
        tab("[290] Skirtwearer ♲");
        settings.set(Setting.toggle("everyday.profile_icons.enabled", true), false);
        harness.kernel().features().refresh();
        assertTrue(filter.decide(line).keeps());
    }

    @Test
    void aWarpKeepsRememberedNamesButNotTheLobby() {
        var events = new ArrayList<Map<String, Object>>();
        harness.services().triggers().listen(ProfileIcons.SEEN, events::add);
        tab("[290] Skirtwearer ♲");
        var filter = harness.services().chatFilter();
        String line = "Party > Skirtwearer: hi";
        assertTrue(filter.decide(line).decorates());
        harness.warp("mini2B", "garden", "Lime", "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
        assertTrue(filter.decide(line).decorates());
        var values = harness.kernel().services().get(Values.class);
        assertEquals(2L, values.get(ProfileIcons.DECORATED).orElseThrow());
        settings.set(ProfileIcons.REMEMBER, 0L);
        assertTrue(filter.decide(line).keeps());
        tab("[290] Skirtwearer ♲");
        assertEquals(1, events.size());
        settings.set(ProfileIcons.REMEMBER, 60L);
        now = now.plusSeconds(3600);
        harness.warp("mini3B", "hub", "Lime", "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
        assertTrue(filter.decide(line).keeps());
    }
}
