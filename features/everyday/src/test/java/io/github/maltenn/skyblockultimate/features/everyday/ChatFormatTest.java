package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.ChatFormat.*;
import static org.junit.jupiter.api.Assertions.*;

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
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChatFormatTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.chat_format.enabled", false);
    private ReplayHarness game;
    private Settings settings;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        assertTrue(values.get(CHANGED).isEmpty());
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        assertEquals(0L, values.get(CHANGED).orElseThrow());
    }

    @AfterEach
    void clean() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private Decision decide(String line) {
        return game.services().chatFilter().decide(line);
    }

    private String shown(String line) {
        return ChatLayoutPlanTest.shown(line, decide(line).layout());
    }

    @Test
    void defaultsAndUnrelatedLinesPassThrough() {
        for (var key : ChatFormatPatterns.ALL) {
            for (String line : key.examples()) assertEquals(Decision.KEEP, decide(line), line);
        }
        settings.set(NAME_COLOUR, "white");
        for (String line : ChatFormatPatternsTest.NEGATIVE) assertEquals(Decision.KEEP, decide(line), line);
    }

    @Test
    void hidesRankWithoutChangingNameColourOrHidingStaff() {
        settings.set(ORDER, "level, emblem, name");
        String line = "[266] ♫ [MVP+] lrg89: a";
        assertEquals("[266] ♫ lrg89: a", shown(line));
        assertEquals(-1, decide(line).layout().get(2).colourOf());
        for (String rank : List.of("ADMIN", "MOD", "GM", "YOUTUBE")) {
            assertEquals(Decision.KEEP, decide(line.replace("MVP+", rank)));
        }
        settings.set(KEEP_YOUTUBE, false);
        assertEquals("[266] ♫ lrg89: a", shown(line.replace("MVP+", "YOUTUBE")));
        settings.set(ORDER, "name, level, rank");
        settings.set(LEVEL_BRACKETS, false);
        assertEquals("xatarna 323 [MVP+]: ...", shown("[323] [MVP+] xatarna: ..."));
    }

    @Test
    void channelsAndLiveIslandMode() {
        settings.set(ORDER, "level, emblem, rank, name, badge");
        settings.set(PREFIX, "short");
        assertEquals("G > [MVP+] infave: ...", shown("Guild > [MVP+] infave [Em]: ..."));
        assertEquals("O > Name: hi", shown("Officer > Name [purr]: hi"));
        settings.set(GUILD, false);
        assertEquals(Decision.KEEP, decide("Officer > Name [purr]: hi"));
        String line = "[12] ♫ [Buddy ツ] [MVP+] Name: hi";
        assertEquals(Decision.KEEP, decide(line));
        game.accept(new Facts.Location("mini1B", "SKYBLOCK", null, "dynamic", null));
        assertEquals("[12] ♫ [MVP+] Name: hi", shown(line));
        assertEquals("[12] ♫ [MVP+] Name: hi", shown("[12] ♫ [✌] [Gamer] [MVP+] Name: hi"));
    }

    @Test
    void iconFollowsMovedName() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Players (1)"), GameText.of("[290] Skirtwearer ♲")))).ticks(20);
        settings.set(ORDER, "name, level, rank");
        String line = "[290] [VIP] Skirtwearer: hi";
        var decision = decide(line);
        assertEquals(line.indexOf(':'), decision.inserts().getFirst().at());
        assertEquals(decision.layout().getFirst().end(), decision.inserts().getFirst().at());
    }

    @Test
    void unchangedSampleHasNoValueAndPreviewCanBeMuted() {
        settings.set(PREFIX, "short");
        game.ticks(20);
        assertTrue(values.get(FORMAT_PREVIEW).isEmpty());
        assertEquals(List.of("chat [SBU] Chat format: [302] ♫ [MVP+] Name: hello"), game.alerts());
        settings.set(PREVIEW, false);
        settings.set(ORDER, "name");
        game.ticks(21);
        assertEquals("Name: hello", values.get(FORMAT_PREVIEW).orElseThrow());
        assertEquals(1, game.alerts().size());
    }

    @Test
    void previewDebouncesAndStopsWithFeature() {
        game.ticks(25);
        assertTrue(values.get(FORMAT_PREVIEW).isEmpty());
        settings.set(ORDER, "name, level");
        game.ticks(15);
        settings.set(LEVEL_BRACKETS, false);
        game.ticks(19);
        assertEquals("Name 302: hello", values.get(FORMAT_PREVIEW).orElseThrow());
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
        game.ticks(21);
        assertEquals(List.of("chat [SBU] Chat format: Name 302: hello"), game.alerts());
        String line = "[266] ♫ [MVP+] lrg89: a";
        assertEquals("lrg89 266: a", shown(line));
        assertEquals(1L, values.get(CHANGED).orElseThrow());
        settings.set(NAME_COLOUR, "level");
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        game.ticks(22);
        assertTrue(values.get(CHANGED).isEmpty());
        assertTrue(values.get(FORMAT_PREVIEW).isEmpty());
        assertEquals(Decision.KEEP, decide(line));
        assertEquals(1, game.alerts().size());
    }
}
