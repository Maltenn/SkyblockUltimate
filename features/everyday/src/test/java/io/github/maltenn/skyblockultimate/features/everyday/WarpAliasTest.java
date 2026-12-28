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
        assertEquals("chat [SBU] Crypts needs its Travel Scroll: recipe at Zombie Slayer 4 \u00b7 MVP+", game.alerts().getLast());
        int said = game.alerts().size();
        game.accept(refused);
        assertEquals(said, game.alerts().size(), "once for each warp");
        game.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.CHAT, "/warp smold", List.of(), -1));
        game.accept(refused);
        assertEquals("chat [SBU] Smoldering Tomb needs its Travel Scroll: recipe at Blaze Slayer 4 \u00b7 MVP+",
                game.alerts().getLast());
        assertTrue(WarpScrolls.of("warp hub").isEmpty());
        // Where the chat line can be replaced, ours stands in for the server's: one line, not two.
        var filter = game.services().chatFilter();
        String server = "You haven't unlocked this fast travel destination!";
        assertTrue(filter.decide(server).replacement().isEmpty(), "nobody asked");
        registry.used(new Use("crypt", "warp crypt"));
        said = game.alerts().size();
        assertEquals("Crypts needs its Travel Scroll: recipe at Zombie Slayer 4 \u00b7 MVP+",
                filter.decide(server).replacement().orElseThrow());
        game.accept(refused);
        assertEquals(said, game.alerts().size(), "not said a second time");
        assertTrue(filter.decide(server).replacement().isEmpty(), "once for each warp");
        registry.used(new Use("crypt", "warp crypt"));
        game.kernel().settings().set(WarpAlias.LOCKED, false);
        assertTrue(filter.decide(server).replacement().isEmpty());
        assertEquals(List.of(), game.errors());
    }

    private static String line(String warp, double price) {
        return WarpScrolls.of("warp " + warp).orElseThrow().line(java.util.OptionalDouble.of(price));
    }

    /** Where each scroll comes from: docs/game/guides/islands-and-travel-scrolls.md. */
    @Test void theRealSourceOfEachScroll() {
        assertEquals("Crypts needs its Travel Scroll: 1.2M \u00b7 recipe at Zombie Slayer 4 \u00b7 MVP+", line("crypts", 1_200_000));
        assertEquals("Crimson Isle needs its Travel Scroll: 1.2M \u00b7 recipe at Glowstone Dust 4"
                + " \u00b7 Private Island portal at Glowstone Dust 2", line("isle", 1_200_000));
        // Quests, milestones and NPCs: a price on the Auction House would send the player the wrong way.
        for (String[] row : new String[][] {{"park", "The Park", "Charlie in Birch Park, 64 Birch Logs"},
                {"golem", "Golemforge", "Golemforge Chapter 1"}, {"bayou", "Backwater Bayou", "Bayou Chapter 2"},
                {"lotus", "Lotus Atoll", "Atoll Chapter 2"},
                {"safari", "Critter Safari Entrance", "Torrhus Canyon Chapter 3"},
                {"wizard", "Wizard Tower", "Grumblefoot in the tower, 11,111 coins"},
                {"rift", "The Rift", "Roger in the Rift, 5,000 Motes"},
                {"trapper", "Trapper's Den", "Talbot there, 100 Pelts"},
                {"glowing", "Glowing Mushroom Cave", "Moby there, 64 Full Chum Buckets and 32 Glowing Mushrooms"},
                {"deeper", "Dwarven Mines", "Commission Milestone 4, 250 commissions"}}) {
            assertEquals(row[1] + " needs its Travel Scroll: " + row[2], line(row[0], 1_200_000));
        }
        assertEquals("Crystal Hollows needs no scroll: visit it once, through Gwendolyn in the Dwarven Mines",
                line("ch", 1_200_000));
        assertEquals(WarpScrolls.of("warp crypt"), WarpScrolls.of("travel crypt"));
    }

    /** It is in no chest below Infernal, so a player of the lower tiers must not wait for it there. */
    @Test void theKuudraScrollNamesItsTierAndItsChance() {
        assertEquals("Kuudra needs its Travel Scroll: 30M \u00b7 paid chest of Infernal Kuudra, about 1 in 125 \u00b7 MVP+",
                line("kuudra", 30_000_000));
    }

    @Test void everyRowIsWhole() {
        assertTrue(WarpScrolls.rows().size() > 80, "all rows were read");
        for (var row : WarpScrolls.rows().entrySet()) {
            var scroll = row.getValue();
            assertFalse(scroll.source().isEmpty(), row.getKey());
            assertTrue(!scroll.market() || !scroll.itemId().isEmpty(), row.getKey());
            assertTrue(List.of("", "MVP+").contains(scroll.needs()), row.getKey());
        }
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
