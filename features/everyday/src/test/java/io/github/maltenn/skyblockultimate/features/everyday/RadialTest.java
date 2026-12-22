package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RadialTest {
    @Test void lifecycle(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var radial = module.features().stream().filter(f -> f.id().equals(Id.of("everyday.radial"))).findFirst().orElseThrow();
        var game = ReplayHarness.withServices(folder, Instant::now,
                new ModuleDescriptor(module.id(), module.dependsOn(), List.of(radial)));
        var registry = game.services().radialMenus();
        var values = game.session().values();
        var settings = game.kernel().settings();
        var used = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("everyday.radial_used"), used::add);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        assertEquals(8, registry.open().size());
        assertEquals(State.CURRENT, registry.open().get(1).state());
        assertEquals(8L, values.get(Radial.COUNT).orElseThrow());
        var counts = new ArrayList<Optional<Long>>();
        values.observe(Radial.COUNT, counts::add);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "dynamic", null));
        assertEquals(List.of(Optional.of(7L)), counts);
        assertTrue(registry.open().stream().noneMatch(s -> s.id().equals("island")));
        long before = registry.revision();
        settings.set(Radial.SLICES, RadialCommand.run("", "only pets hub", ignored -> Optional.empty()).saved());
        assertEquals(before + 1, registry.revision());
        assertEquals(6, registry.open().size());
        registry.used(registry.open().getFirst());
        assertEquals(List.of(Map.of("id", "hub", "command", "hub")), used);
        settings.set(Setting.toggle("everyday.radial.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(registry.open().isEmpty());
        assertTrue(values.get(Radial.COUNT).isEmpty());
        assertTrue(game.errors().isEmpty());
    }
}
