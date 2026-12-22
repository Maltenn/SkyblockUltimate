package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

abstract class StorageReplay {
    @TempDir Path folder;
    protected ReplayHarness game;
    protected Values values;
    protected long now = 1000;
    protected final List<Map<String, Object>> saved = new ArrayList<>();

    protected void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.prices().npc("DIAMOND", 8);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("items.storage_page_saved")) saved.add(fields);
        });
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    protected void profile(String name, int id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + name), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + id), false));
    }

    protected static SlotItem icon(int slot, String item) {
        return new SlotItem(slot, "minecraft:" + item, null, 1, GameText.of(item), List.of());
    }

    protected static SlotItem named(int slot, String item, String name) {
        return new SlotItem(slot, "minecraft:" + item, null, 1, GameText.of(name), List.of());
    }

    protected static SlotItem diamonds(int count) {
        return new SlotItem(9, "minecraft:diamond", "DIAMOND", count, GameText.of("Diamond"), List.of());
    }

    protected void open(String title, int size, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), size));
        contents(items);
    }

    protected void contents(SlotItem... items) {
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }


    protected long stat(String name) {
        return values.get(ValueKey.of("items.storage_" + name, Long.class)).orElse(0L);
    }

    protected List<MenuButtons.MenuButton> tabs() {
        return game.services().menuButtons().buttons(game.kernel().services().get(SkyblockState.class).menu(), "side");
    }

    protected String panel() {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var panels = game.services().menuPanels();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(100, 80);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }
}
