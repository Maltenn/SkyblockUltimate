package io.github.maltenn.skyblockultimate.core.diagnostics;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.FeatureManager.FeatureHealth;
import io.github.maltenn.skyblockultimate.core.FeatureManager.LastError;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.core.data.KillSwitchEntry;
import io.github.maltenn.skyblockultimate.core.data.VersionRange;
import io.github.maltenn.skyblockultimate.core.diagnostics.DiagnosticsInput.*;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;

class DiagnosticsReportTest {
    private final List<HookLine> hooks = new ArrayList<>();
    private final List<ModInfo> mods = new ArrayList<>();
    private final List<FeatureHealth> features = new ArrayList<>();
    private final List<KillSwitchEntry> kills = new ArrayList<>();
    private final List<SettingLine> settings = new ArrayList<>();
    private final RecentProblems history = new RecentProblems(() -> 10);
    private final List<String> hints = new ArrayList<>();
    private Session session = new Session(5, 0, false, false, 90000, 60000);
    private GameContext context = GameContext.skyblock("hub");
    private DataLine data = new DataLine(7, "cache", true, "up to date", Map.of(), kills, List.of(), List.of());

    private DiagnosticsReport report() {
        return new DiagnosticsReport(new DiagnosticsInput(
                new Versions("0.9.0", "26.4", "0.19", "0.169.4+26.4", "25", "OpenJDK", "Windows 11", "amd64", false),
                mods, hooks, data, features, settings, new Location(context, "hub", "SKYBLOCK", "", "mini123A"),
                new Patterns(List.of(), List.of(), Map.of()), session, history.snapshot(), hints, 0), ScrubberTest.SCRUB);
    }

    @Test
    void healthyAndDeterministic() {
        mods.add(new ModInfo("zoom", "1"));
        mods.add(new ModInfo("alpha", "2"));
        var report = report();
        assertTrue(report.shortText().contains("No problems found"));
        assertEquals(2, report.shortText().lines().filter(s -> s.startsWith("==")).count());
        String full = report.fullText();
        assertTrue(full.contains("Generated 1970-01-01T00:00:00Z"));
        for (String title : List.of("Summary", "Versions", "Other mods", "Hooks", "Data", "Features",
                "Settings", "Location", "Patterns", "Session", "Recent problems")) {
            assertTrue(full.contains("== " + title + " =="));
        }
        assertTrue(full.indexOf("alpha") < full.indexOf("zoom"));
        Collections.reverse(mods);
        assertEquals(full, report().fullText());
    }

    @Test
    void gameSettingsShowInChatWithoutCountingAsAProblem() {
        assertFalse(report().fullText().contains("Game settings"));
        hints.add(NarratorHint.of(true, 0, 1, true, false).orElseThrow());
        var report = report();
        assertTrue(report.shortText().contains("No problems found"));
        assertTrue(report.chatLines().stream().anyMatch(s -> s.startsWith("[game] Minecraft's narrator is on")));
        assertEquals(1, report.search("narrator").size());
    }

    @Test
    void theNarratorHintNamesTheSliderAndTheKey() {
        assertTrue(NarratorHint.of(false, 0, 0, true, false).isEmpty());
        assertTrue(NarratorHint.of(true, 0.01f, 0.01f, true, false).isEmpty());
        String voice = NarratorHint.of(true, 0, 1, true, false).orElseThrow();
        assertTrue(voice.contains("Narrator/Voice") && voice.contains("Ctrl + B"), voice);
        String master = NarratorHint.of(true, 0, 0, true, true).orElseThrow();
        assertTrue(master.contains("Master Volume") && master.contains("Cmd + B"), master);
        assertFalse(NarratorHint.of(true, 0, 1, false, false).orElseThrow().contains(" + B"));
    }

    @Test
    void failuresKillsOverridesAndSearch() {
        features.add(new FeatureHealth(Id.of("dungeons.boulder"), FeatureState.FAILED, 3,
                Optional.of(new LastError("handler", "IllegalStateException", "board index"))));
        kills.add(new KillSwitchEntry(Id.of("freeze"), KillSwitchEntry.Kind.FEATURE, "garden.timer",
                VersionRange.ALL, "bad data", LocalDate.EPOCH));
        hooks.add(new HookLine("tab", "MISSING", "polling"));
        hooks.add(new HookLine("chat", "WORKING", ""));
        settings.add(SettingLine.from(Setting.toggle("garden.enabled", true), false, true));
        var report = report();
        for (String view : List.of(report.fullText(), report.shortText())) {
            for (String expected : List.of("dungeons.boulder FAILED", "during handler", "IllegalStateException",
                    "bad data", "tab: MISSING", "OVERRIDDEN")) assertTrue(view.contains(expected), view);
        }
        assertFalse(report.shortText().contains("chat: WORKING"));
        assertTrue(report.fullText().contains("chat: WORKING"));
        assertEquals(2, report.search("HOOKS").size());
        assertEquals(1, report.search("Board").size());
        assertTrue(report.search("boulder").stream().anyMatch(s -> s.startsWith("[features]")));
    }

    @Test
    void relevanceThresholds() {
        hooks.add(new HookLine("chat", "UNPROVEN", ""));
        assertFalse(report().shortText().contains("UNPROVEN"));
        session = new Session(5, 2, false, true, 90000, 60001);
        context = GameContext.skyblock(null);
        data = new DataLine(0, "bundled", false, "failed: signature", Map.of(), kills, List.of(), List.of("test"));
        for (String word : List.of("UNPROVEN", "== Location", "failed: signature", "dropped 2", "test")) {
            assertTrue(report().shortText().contains(word));
        }
    }

    @Test
    void allViewsProtectIdentityAndTextSettings() {
        String unsafe = "Steve " + ScrubberTest.UUID + " C:\\Users\\Marc\\log mc.test token=unsafe";
        history.add("core", "load", unsafe);
        hooks.add(new HookLine("test", "MISSING", unsafe));
        mods.add(new ModInfo("example", unsafe));
        settings.add(SettingLine.from(Setting.text("note", "private default"), "private stuff", true));
        var report = report();
        assertTrue(report.fullText().contains("<text, 13 chars>"));
        for (String view : List.of(report.fullText(), report.shortText(), report.chatLines().toString(),
                report.search("").toString())) {
            for (String secret : List.of("Steve", ScrubberTest.UUID, "Marc", "mc.test", "unsafe", "private")) {
                assertFalse(view.contains(secret), view);
            }
        }
    }

    @Test
    void aColorSettingShowsColorsOnly() {
        settings.add(SettingLine.from(Setting.color("ring", "FF55FF55"), "FFAA0000", false));
        settings.add(SettingLine.from(Setting.color("glow", ""), "private stuff", false));
        assertTrue(report().fullText().contains("ring = FFAA0000 (default FF55FF55)"));
        assertTrue(report().fullText().contains("glow = <text, 13 chars>"));
        assertFalse(report().fullText().contains("private"));
    }

    @Test
    void fixedChoicesRemainUsefulAndAddressesCannotBeServerLabels() {
        settings.add(SettingLine.from(Setting.choice("style", "wide", "wide", "small"), "small", false));
        assertTrue(report().fullText().contains("style = small (default wide)"));
        assertFalse(report().shortText().contains("style ="));
        var location = new Location(context, null, null, "lobby1", "unexpected.test:123");
        assertEquals("<server>", location.server());
        assertEquals("lobby1", location.lobby());
    }

    @Test
    void discordAndChatLimits() {
        for (int i = 0; i < 200; i++) mods.add(new ModInfo("mod" + i, "1"));
        for (int i = 0; i < 25; i++) history.add("core", "load", "something went wrong ".repeat(8) + i);
        var report = report();
        assertTrue(report.shortText().length() <= 1900);
        assertTrue(report.shortText().endsWith("more lines, use /sbu diagnostics copy)\n```"));
        assertEquals(12, report.chatLines().size());
    }
}
