package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.data.GameData;
import io.github.maltenn.skyblockultimate.core.data.ModRelease;
import io.github.maltenn.skyblockultimate.core.update.SemVer;
import io.github.maltenn.skyblockultimate.core.update.UpdateNotifier;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.nio.file.Path;
import java.time.InstantSource;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UpdateNotifierTest {
    private static final Facts.Location HUB = new Facts.Location("mini1", "SKYBLOCK", null, "hub", "Hub");
    private static final String PREFIX = "sbu.update_check.";
    private static final Setting<String> CHANNEL = Setting.choice(PREFIX + "channel", "auto", "auto", "stable", "beta");
    private static final Setting<Boolean> ENABLED = Setting.toggle(PREFIX + "enabled", true);
    private final List<Map<String, Object>> events = new ArrayList<>();
    private GameData data = GameData.EMPTY;
    private ReplayHarness game;
    private UpdateNotifier notifier;
    @TempDir Path folder;

    private void start(String version, boolean dev) {
        var env = new UpdateNotifier.Environment(version, "26.4", dev);
        notifier = UpdateNotifier.create(() -> data, env);
        game = ReplayHarness.withServices(folder, InstantSource.system(), notifier.module()).showNotices();
        game.services().triggers().listen(Id.of("sbu.update_found"), events::add);
    }

    private void publish(String version, String minecraft, boolean important) {
        SemVer v = SemVer.parse(version);
        var channel = v.isPrerelease() ? ModRelease.Channel.BETA : ModRelease.Channel.STABLE;
        var release = new ModRelease(v, channel, List.of(minecraft), LocalDate.of(2026, 12, 20),
                Optional.of("Garden fixes"), important);
        data = new GameData(1, GameData.Origin.DOWNLOAD, List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(release), Map.of());
    }

    private Object value(String name) {
        return game.session().values().get(Id.of("sbu.update_" + name)).orElse(null);
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
        assertTrue(game.links().confirmations().isEmpty());
    }

    @Test
    void waitsForContinuousSkyBlockTimeAndDeduplicatesByVersion() {
        start("0.2.1", false);
        publish("0.3.0", "26.4", false);
        game.ticks(400).accept(HUB).ticks(200)
                .accept(new Facts.Location("lobby", "LOBBY", "lobby", null, null)).ticks(400)
                .accept(HUB).ticks(299);
        assertTrue(game.links().offers().isEmpty());
        game.ticks(1);
        assertEquals(1, game.links().offers().size());
        var offer = game.links().offers().getFirst();
        assertEquals("Skyblock Ultimate 0.3.0 is out (you have 0.2.1): Garden fixes", offer.text());
        assertEquals(1, offer.links().size());
        assertEquals("Release page", offer.links().getFirst().label());
        assertEquals("https://github.com/Maltenn/SkyblockUltimate/releases", offer.links().getFirst().uri().toString());
        assertEquals("0.2.1, stable: 0.3.0 available (released 2026-12-20)", notifier.status());
        publish("0.3.0", "26.4", false);
        game.ticks(400);
        assertEquals(1, game.links().offers().size());
        assertEquals(1, events.size());
        publish("0.3.1", "26.4", true);
        game.ticks(100);
        assertEquals(2, game.links().offers().size());
        assertEquals(2, events.size());
        assertTrue(game.links().offers().getLast().text().startsWith("Important update:"));
        assertEquals("Important Skyblock Ultimate update: 0.3.1",
                game.session().values().get(Id.of("sbu.alert.line")).orElseThrow());
        assertEquals(1L, game.session().values().get(Id.of("sbu.alert.line_count")).orElseThrow());
    }

    @Test
    void silentRulesAndFeatureLifecycle() {
        start("0.2.1", false);
        game.kernel().settings().set(Setting.toggle(PREFIX + "chat", true), false);
        publish("0.3.0", "26.4", true);
        game.accept(HUB).ticks(400);
        assertEquals("available", value("state"));
        assertEquals("0.3.0", value("latest"));
        assertEquals("0.2.1", value("running"));
        assertEquals("stable", value("channel"));
        assertEquals(true, value("important"));
        assertEquals(List.of(Map.of("version", "0.3.0", "running", "0.2.1", "important", true,
                "channel", "stable", "minecraft", "26.4", "same_minecraft", true)), events);
        assertTrue(game.links().offers().isEmpty());
        notifier.offer(game.links());
        assertEquals(1, game.links().offers().size());
        game.kernel().settings().set(ENABLED, false);
        game.kernel().features().refresh();
        for (String name : List.of("state", "latest", "running", "channel", "important")) {
            assertEquals(null, value(name));
        }
        assertEquals("the update check is off. Turn it on in /sbu settings check for updates", notifier.status());
        notifier.offer(game.links());
        assertEquals(1, game.links().offers().size());
        game.kernel().settings().set(ENABLED, true);
        game.kernel().features().refresh();
        assertEquals(1, events.size());
        assertEquals("available", value("state"));
    }

    @Test
    void emptyDataAndKilledFeatureDoNotAnnounce() {
        start("0.2.1", false);
        game.accept(HUB).ticks(400);
        assertEquals("no_info", value("state"));
        assertTrue(game.links().offers().isEmpty());
        game.kernel().settings().override(ENABLED, false);
        game.kernel().features().refresh();
        publish("0.3.0", "26.4", false);
        game.ticks(400);
        assertEquals("the update check is off. Turn it on in /sbu settings check for updates", notifier.status());
        assertEquals(null, value("state"));
        assertTrue(events.isEmpty());
        assertTrue(game.links().offers().isEmpty());
        game.kernel().settings().clearOverride(ENABLED);
        game.kernel().features().refresh();
        var initial = notifier.result();
        assertEquals("available", value("state"));
        game.ticks(400);
        assertSame(initial, notifier.result());
        assertEquals(1, events.size());
        assertEquals(1, game.links().offers().size());
    }

    @Test
    void developmentAndEmptyDataStayQuiet() {
        start("0.2.1-SNAPSHOT", true);
        game.accept(HUB).ticks(400);
        assertEquals("no_info", value("state"));
        assertEquals("0.2.1-SNAPSHOT: no word about new versions yet", notifier.status());
        publish("0.3.0", "26.4", false);
        game.ticks(400);
        assertEquals("available", value("state"));
        assertEquals("beta", value("channel"));
        assertTrue(events.isEmpty());
        assertTrue(game.links().offers().isEmpty());
    }

    @Test
    void invalidBuildIsQuietEvenWithDataAtStartup() {
        publish("0.3.0", "26.4", false);
        start("local", false);
        game.accept(HUB).ticks(400);
        assertEquals("no_info", value("state"));
        assertEquals("local: not a released version", notifier.status());
        assertTrue(game.links().offers().isEmpty());
    }

    @Test
    void channelChangesApplyImmediately() {
        start("0.2.1", false);
        game.kernel().settings().set(CHANNEL, "stable");
        publish("0.3.0-beta.2", "26.4", false);
        game.accept(HUB).ticks(400);
        assertEquals("up_to_date", value("state"));
        assertTrue(game.links().offers().isEmpty());
        game.kernel().settings().set(CHANNEL, "beta");
        assertEquals("available", value("state"));
        assertEquals(1, game.links().offers().size());
        game.kernel().settings().set(CHANNEL, "stable");
        assertEquals(null, value("latest"));
        assertEquals(null, value("important"));
        game.kernel().settings().set(CHANNEL, "beta");
        assertEquals(1, events.size());
        assertEquals(1, game.links().offers().size());
    }

    @Test
    void otherMinecraftPreferenceOnlyControlsAnnouncement() {
        start("0.3.0", false);
        var other = Setting.toggle(PREFIX + "other_minecraft", true);
        game.kernel().settings().set(other, false);
        publish("0.4.0", "26.5", false);
        game.accept(HUB).ticks(400);
        assertEquals("other_minecraft", value("state"));
        assertEquals(null, value("important"));
        assertEquals("0.3.0, stable: 0.4.0 needs Minecraft 26.5", notifier.status());
        assertEquals(false, events.getFirst().get("same_minecraft"));
        assertTrue(game.links().offers().isEmpty());
        game.kernel().settings().set(other, true);
        assertEquals("Skyblock Ultimate 0.4.0 is out for Minecraft 26.5 (you have 0.3.0 on 26.4): Garden fixes",
                game.links().offers().getFirst().text());
    }

    private static ModRelease noted(String version, String... changes) {
        SemVer v = SemVer.parse(version);
        return new ModRelease(v, v.isPrerelease() ? ModRelease.Channel.BETA : ModRelease.Channel.STABLE, List.of("26.4"),
                LocalDate.of(2026, 12, 20), Optional.empty(), false, List.of(changes));
    }

    private void list(ModRelease... releases) {
        data = new GameData(1, GameData.Origin.DOWNLOAD, List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(releases), Map.of());
    }

    private List<String> offers() {
        return game.links().offers().stream().map(o -> o.text()).toList();
    }

    @Test
    void oneLineAfterAnUpdateAndNoneOnAFirstRun() {
        list(noted("0.3.0", "Garden: visitors"), noted("0.2.1", "Old"));
        start("0.3.0", false);
        game.accept(HUB).ticks(400);
        assertEquals(List.of(), offers(), "a first run has nothing new");
        game.kernel().settings().set(Setting.text(PREFIX + "last_run", ""), "0.2.0");
        game.kernel().settings().set(ENABLED, false);
        game.kernel().features().refresh();
        game.kernel().settings().set(ENABLED, true);
        game.kernel().features().refresh();
        game.ticks(400);
        assertEquals(List.of("Skyblock Ultimate is now 0.3.0: Garden: visitors · /sbu update notes"), offers());
        game.ticks(400);
        assertEquals(1, offers().size());
        assertEquals("0.3.0", game.kernel().settings().get(Setting.text(PREFIX + "last_run", "")));
        assertEquals(List.of("0.3.0", "0.2.1"), notifier.notes().stream().map(r -> r.version().toString()).toList());
    }

    @Test
    void anUpdateOverASkippedVersionWaitsForItsOwnNotes() {
        list(noted("0.2.1", "Old"));
        start("0.3.0", false);
        game.kernel().settings().set(Setting.text(PREFIX + "last_run", ""), "0.2.0");
        game.accept(HUB).ticks(400);
        assertEquals(List.of(), offers(), "0.2.1's change is not what 0.3.0 brought");
        list(noted("0.3.0", "Garden: visitors"), noted("0.2.1", "Old"));
        game.ticks(200);
        assertEquals(List.of("Skyblock Ultimate is now 0.3.0: Garden: visitors · /sbu update notes"), offers());
    }

    @Test
    void newsWaitsForItsNotesAndBetasAreForThoseWhoFollowThem() {
        list(noted("0.4.0-beta.1", "Soon"));
        start("0.3.0", false);
        game.kernel().settings().set(Setting.text(PREFIX + "last_run", ""), "0.2.0");
        game.accept(HUB).ticks(400);
        assertEquals(List.of(), offers());
        assertEquals(List.of(), notifier.notes());
        list(noted("0.4.0-beta.1", "Soon"), noted("0.3.0", "Late notes"));
        game.ticks(200);
        assertEquals(1, offers().size());
        assertTrue(offers().getFirst().contains("Late notes"));
        game.kernel().settings().set(CHANNEL, "beta");
        assertEquals(2, notifier.notes().size());
    }
}
