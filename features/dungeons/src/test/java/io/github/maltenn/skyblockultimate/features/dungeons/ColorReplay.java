package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

abstract class ColorReplay {
    ReplayHarness game;
    Values values;
    Settings settings;
    Instant now = Instant.EPOCH;
    final List<Map<String, Object>> opened = new ArrayList<>();
    final List<Map<String, Object>> cleared = new ArrayList<>();
    final List<Map<String, Object>> resets = new ArrayList<>();
    static final Optional<SlotDecoration> DARK = Optional.of(SlotDecoration.highlight(0x90000000));

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("dungeon.terminal_opened"), opened::add);
        game.services().triggers().listen(Id.of("dungeon.terminal_cleared"), cleared::add);
        game.services().triggers().listen(Id.of("dungeon.terminal_reset"), resets::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
    }

    void open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
    }

    void close() {
        game.accept(new Facts.MenuClosed(1));
    }

    void floor(String floor) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("The Catacombs (" + floor + ")"))));
    }

    SlotItem item(int slot, String path, boolean done) {
        return new SlotItem(slot, "minecraft:" + path, null, 1, GameText.of("Item"), List.of(), done);
    }

    Optional<SlotDecoration> overlay(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    void disable(String feature) {
        settings.set(Setting.toggle("dungeons." + feature + ".enabled", true), false);
        game.kernel().features().refresh();
    }

    void inactive() {
        for (var key : List.of(TerminalColor.TARGET, TerminalColor.LEFT, TerminalColor.TOTAL, TerminalColor.UNKNOWN,
                TerminalSameColor.TARGET, TerminalSameColor.LEFT, TerminalSameColor.TOTAL, TerminalSameColor.CLICKS)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
    }
}
