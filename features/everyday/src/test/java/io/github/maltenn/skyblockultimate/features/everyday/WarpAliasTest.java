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
        // The other feature with short commands stays out, so an empty list is really empty.
        settings.set(Setting.toggle("everyday.party_commands.enabled", true), false);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        assertEquals(110L, values.get(count).orElseThrow());
        assertTrue(values.get(last).isEmpty());
        assertEquals("warp crypt", registry.replace("crypt", "").orElseThrow());
        assertTrue(registry.replace("crypt", "now").isEmpty());
        for (String name : List.of("hub", "warp", "sbu")) assertTrue(registry.replace(name, "").isEmpty());
        assertEquals("warp jerry", registry.replace("jerry", "").orElseThrow());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "dynamic", null));
        assertTrue(registry.replace("jerry", "").isEmpty());
        assertEquals(109L, values.get(count).orElseThrow());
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
        for (String number : List.of("18", "3")) {
            String sent = registry.replace(number, "").orElseThrow();
            assertEquals("backpack " + number, sent);
            registry.used(new Use(number, sent));
        }
        assertEquals("/18 → /backpack 18", values.get(line).orElseThrow(), "said once, not for every number");
        registry.used(new Use("b 7", registry.replace("b", " 7").orElseThrow()));
        assertEquals("/b 7 → /backpack 7", values.get(line).orElseThrow());
        assertEquals("b", values.get(last).orElseThrow());
        assertEquals("b:backpack 7", used.getLast());
        settings.set(WarpAlias.HINT, false);
        registry.used(new Use("museum", "warp museum"));
        assertEquals("/b 7 → /backpack 7", values.get(line).orElseThrow());
        settings.set(WarpAlias.BUILT_IN, false);
        assertEquals(1L, values.get(count).orElseThrow());
        settings.set(Setting.toggle("everyday.warp_alias.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(registry.names().isEmpty());
        assertTrue(registry.replace("zz", "").isEmpty());
        assertEquals(List.of(), game.errors());
    }
}
