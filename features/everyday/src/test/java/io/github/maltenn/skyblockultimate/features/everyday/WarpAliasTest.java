package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.CommandAliases.Use;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;

class WarpAliasTest {
    @Test void nearerOnTheGarden(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, Instant::now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var registry = game.services().commandAliases();
        var line = Id.of("sbu.alert.line");
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        assertEquals("warp home", registry.replace("home", "").orElseThrow());
        assertTrue(registry.replace("tp", " 5").isEmpty(), "only on the Garden");
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        assertEquals("warp garden", registry.replace("home", "").orElseThrow());
        assertEquals("tptoplot barn", registry.names().get("barn"));
        assertEquals("tptoplot 5", registry.replace("tp", " 5").orElseThrow());
        assertEquals("tptoplot Melon Patch", registry.replace("TP", " Melon Patch").orElseThrow());
        assertTrue(registry.replace("tp", "").isEmpty());
        assertTrue(registry.replace("tp", " @p ~ ~ ~").isEmpty());
        registry.used(new Use("tp 5", "tptoplot 5"));
        assertEquals("/tp 5 → /tptoplot 5", game.session().values().get(line).orElseThrow());
        var settings = game.kernel().settings();
        settings.set(WarpAlias.OFF, "home");
        assertTrue(registry.replace("home", "").isEmpty());
        settings.set(WarpAlias.CUSTOM, "barn warp barn");
        assertEquals("warp barn", registry.replace("barn", "").orElseThrow(), "your own wins");
        settings.set(WarpAlias.BUILT_IN, false);
        assertTrue(registry.replace("tp", " 5").isEmpty());
        assertEquals(List.of(), game.errors());
    }

    @Test void lifecycle(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, Instant::now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var registry = game.services().commandAliases();
        var settings = game.kernel().settings();
        var values = game.session().values();
        var count = Id.of("everyday.warp_alias_count");
        var last = Id.of("everyday.warp_alias_last");
        var line = Id.of("sbu.alert.line");
        var used = new ArrayList<String>();
        game.services().triggers().listen(Id.of("everyday.warp_alias_used"),
                fields -> used.add(fields.get("alias") + ":" + fields.get("command")));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        assertEquals(100L, values.get(count).orElseThrow());
        assertTrue(values.get(last).isEmpty());
        assertEquals("warp crypt", registry.replace("crypt", "").orElseThrow());
        assertTrue(registry.replace("crypt", "now").isEmpty());
        for (String name : List.of("hub", "warp", "sbu")) assertTrue(registry.replace(name, "").isEmpty());
        assertEquals("warp jerry", registry.replace("jerry", "").orElseThrow());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "dynamic", null));
        assertTrue(registry.replace("jerry", "").isEmpty());
        assertEquals(99L, values.get(count).orElseThrow());
        settings.set(WarpAlias.CUSTOM, AliasCommand.run("", "", "add zz warp garden").custom());
        assertEquals("warp garden", registry.replace("zz", "").orElseThrow());
        settings.set(WarpAlias.OFF, "end");
        assertFalse(registry.names().containsKey("end"));
        registry.used(new Use("crypt", "warp crypt"));
        assertEquals("/crypt → /warp crypt", values.get(line).orElseThrow());
        registry.used(new Use("zz", "warp garden"));
        registry.used(new Use("CRYPT", "warp crypt"));
        assertEquals("/zz → /warp garden", values.get(line).orElseThrow());
        assertEquals("crypt", values.get(last).orElseThrow());
        assertEquals(List.of("crypt:warp crypt", "zz:warp garden", "crypt:warp crypt"), used);
        settings.set(WarpAlias.HINT, false);
        registry.used(new Use("museum", "warp museum"));
        assertEquals("/zz → /warp garden", values.get(line).orElseThrow());
        settings.set(WarpAlias.BUILT_IN, false);
        assertEquals(1L, values.get(count).orElseThrow());
        settings.set(Setting.toggle("everyday.warp_alias.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(registry.names().isEmpty());
        assertTrue(registry.replace("zz", "").isEmpty());
        assertEquals(List.of(), game.errors());
    }
}
