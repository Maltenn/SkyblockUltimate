package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.CommandAliases.Use;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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
        assertEquals("/tp 5 runs /tptoplot 5", game.session().values().get(line).orElseThrow());
        var settings = game.kernel().settings();
        settings.set(WarpAlias.OFF, "home");
        assertTrue(registry.replace("home", "").isEmpty());
        settings.set(WarpAlias.CUSTOM, "barn warp barn");
        assertEquals("warp barn", registry.replace("barn", "").orElseThrow(), "your own wins");
        settings.set(WarpAlias.BUILT_IN, false);
        assertTrue(registry.replace("tp", " 5").isEmpty());
        assertEquals(List.of(), game.errors());
    }

    @Test void aLockedWarpSaysWhatItNeeds(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, Instant::now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var registry = game.services().commandAliases();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        var refused = new Facts.Chat(GameText.of("You haven't unlocked this fast travel destination!"), false);
        game.accept(refused);
        assertEquals(List.of(), game.alerts(), "nobody asked");
        registry.used(new Use("crypt", "warp crypt"));
        game.accept(refused);
        assertEquals("chat [SBU] Crypts needs its Travel Scroll: MVP+", game.alerts().getLast());
        int said = game.alerts().size();
        game.accept(refused);
        assertEquals(said, game.alerts().size(), "once for each warp");
        game.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.CHAT, "/warp smold", List.of(), -1));
        game.accept(refused);
        assertEquals("chat [SBU] Smoldering Tomb needs its Travel Scroll: MVP+ \u00b7 Blaze Slayer 4", game.alerts().getLast());
        assertEquals("Crypts needs its Travel Scroll: 1.2M \u00b7 MVP+",
                WarpScrolls.of("warp crypts").orElseThrow().line(java.util.OptionalDouble.of(1_200_000)));
        assertEquals("The Park needs its Travel Scroll: a reward, not for sale",
                WarpScrolls.of("warp park").orElseThrow().line(java.util.OptionalDouble.empty()));
        assertTrue(WarpScrolls.of("warp hub").isEmpty());
        // Where the chat line can be replaced, ours stands in for the server's: one line, not two.
        var filter = game.services().chatFilter();
        String server = "You haven't unlocked this fast travel destination!";
        assertTrue(filter.decide(server).replacement().isEmpty(), "nobody asked");
        registry.used(new Use("crypt", "warp crypt"));
        said = game.alerts().size();
        assertEquals("Crypts needs its Travel Scroll: MVP+", filter.decide(server).replacement().orElseThrow());
        game.accept(refused);
        assertEquals(said, game.alerts().size(), "not said a second time");
        assertTrue(filter.decide(server).replacement().isEmpty(), "once for each warp");
        registry.used(new Use("crypt", "warp crypt"));
        game.kernel().settings().set(WarpAlias.LOCKED, false);
        assertTrue(filter.decide(server).replacement().isEmpty());
        assertEquals(List.of(), game.errors());
    }

    @Test void theRefusalPatternReadsItsExamples() {
        for (var pattern : WarpScrolls.ALL) for (String example : pattern.examples()) {
            assertTrue(pattern.compiled().matcher(example).matches(), example);
        }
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
        assertEquals("/crypt runs /warp crypt", values.get(line).orElseThrow());
        registry.used(new Use("zz", "warp garden"));
        registry.used(new Use("CRYPT", "warp crypt"));
        assertEquals("/zz runs /warp garden", values.get(line).orElseThrow());
        assertEquals("crypt", values.get(last).orElseThrow());
        assertEquals(List.of("crypt:warp crypt", "zz:warp garden", "crypt:warp crypt"), used);
        for (String number : List.of("18", "3")) {
            String sent = registry.replace(number, "").orElseThrow();
            assertEquals("backpack " + number, sent);
            registry.used(new Use(number, sent));
        }
        assertEquals("/18 runs /backpack 18", values.get(line).orElseThrow(), "said once, not for every number");
        registry.used(new Use("b 7", registry.replace("b", " 7").orElseThrow()));
        assertEquals("/b 7 runs /backpack 7", values.get(line).orElseThrow());
        assertEquals("b", values.get(last).orElseThrow());
        assertEquals("b:backpack 7", used.getLast());
        settings.set(WarpAlias.HINT, false);
        registry.used(new Use("museum", "warp museum"));
        assertEquals("/b 7 runs /backpack 7", values.get(line).orElseThrow());
        settings.set(WarpAlias.BUILT_IN, false);
        assertEquals(1L, values.get(count).orElseThrow());
        settings.set(Setting.toggle("everyday.warp_alias.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(registry.names().isEmpty());
        assertTrue(registry.replace("zz", "").isEmpty());
        assertEquals(List.of(), game.errors());
    }
}
