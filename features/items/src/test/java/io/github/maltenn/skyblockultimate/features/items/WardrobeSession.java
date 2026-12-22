package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBook.Kind.*;
import static io.github.maltenn.skyblockultimate.features.items.WardrobeFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.*;

abstract class WardrobeSession {
    @TempDir Path folder;
    ReplayHarness game;
    Values values;
    Wardrobe feature;

    @BeforeEach void start() {
        var module = new GeneratedModule().modules().iterator().next();
        var f = module.features().stream().filter(row -> row.id().value().equals("items.wardrobe")).findFirst().orElseThrow();
        var descriptor = new FeatureDescriptor(f.id(), f.scope(), f.rating(), f.enabledByDefault(), () -> feature = new Wardrobe());
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), List.of(descriptor)));
        values = game.session().values();
        location("hub");
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
    }

    void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    void open(Menu menu) {
        game.accept(new Facts.MenuOpened(1, GameText.of(menu.title()), 54));
        game.accept(fact(menu));
    }

    Facts.MenuContents fact(Menu menu) {
        return new Facts.MenuContents(1, menu.items().stream().map(i -> new SlotItem(i.slot(), i.itemId(),
                i.skyblockId().orElse(null), 1, GameText.of(i.name()), i.lore().stream().map(GameText::of).toList())).toList());
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
