package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.ChatFormatPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatFormatPatternsTest {
    static final List<String> NEGATIVE = List.of("[NPC] Name: hi", "[BOSS] Name: hi", "[12] [NPC] Name: hi",
            "From stash: Wheat", "From stash: Pufferfish", "Bits: 1,234", "Purse: 1,234", "Piggy: 1,234",
            "Brass: 123", "Copper: 123", "Motes: 123", "Finding player...", "Profile ID: abc",
            "SB Level: [302] 45/100 XP", "Wiki: Aspect of the Void [Page]", "WARNING: Your inventory is full!",
            "SALT: Your Lushlilac has expired!", "[SBU] Say: hi", "[Sacks] Name: hi",
            "[209] [MVP+] lrg89 is holding [Heroic Aspect of the Void]",
            "[179] [MVP+] Frogthink ♲ is holding [Blessed Melon Dicer 3.0]",
            "[164] ᛝ Vinc1x is holding [Stellar Titanium Drill DR-X655]",
            "[290] ⚡ [MVP+] Player is holding [Withered Dark Claymore ✪✪✪✪✪➎]");

    @Test
    void observedExamplesAndExclusions() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni PlayerChatManager.kt; Skyblocker AdFilterTest.java, Constants.java", PUBLIC);
        catalog.observed("SkyHanni PlayerChatManager.kt, VanquisherWaypointShare.kt", CHANNEL);
        catalog.observed("SkyHanni PlayerChatManager.kt", PRIVATE, HYPIXEL_RANK, STAFF_RANK, GUEST);
        catalog.observed(io.github.maltenn.skyblockultimate.api.text.ChatFormatPatterns.SOURCE, PREFIX);
        for (var key : ALL) {
            for (String line : NEGATIVE) {
                if (key == PREFIX && line.startsWith("[NPC] ")) continue;
                assertFalse(catalog.compiled(key).matcher(line).matches(), line);
            }
            for (String line : key.examples()) {
                var m = catalog.compiled(key).matcher(line);
                assertTrue(m.matches(), line);
                if (key == PUBLIC || key == CHANNEL || key == PRIVATE) {
                    assertEquals(line.substring(line.indexOf(": ") + 2), m.group("message"));
                    String author = line.substring(0, line.indexOf(": "));
                    if (key == PUBLIC && line.matches("\\[\\d.*")) assertEquals(author.substring(1, author.indexOf(']')), m.group("level"));
                    if (key == PRIVATE) assertEquals(author.split(" ")[0], m.group("direction"));
                    if (key == CHANNEL) assertEquals(author.split(" ")[0], m.group("channel"));
                    assertTrue(author.endsWith(m.group("name")) || author.contains(m.group("name") + " "));
                }
            }
        }
    }

    @Test
    void prefixIsOnlyAtTheStartAndNpcNeedsDialogue() {
        for (String line : List.of("[302] ♫ [MVP+] Name: Party > hi",
                "Party Finder > Name joined the dungeon group! (Healer Level 12)", "From stash: Party > x",
                "[BOSS] Maxor: hi", "[NPC]", "[NPC] Jacob", "[NPC] > hi", "Party Members (3)")) {
            assertFalse(PREFIX.compiled().matcher(line).matches(), line);
        }
        var npc = PREFIX.compiled().matcher("[NPC] Mr. O'Brien: Welcome!");
        assertTrue(npc.matches());
        assertEquals("[NPC] ", npc.group("prefix"));
        assertEquals("[NPC]", npc.group("channel"));
    }

    @Test
    void groupsPreserveExactTags() {
        var m = PUBLIC.compiled().matcher("[12] ♫ [✌] [Buddy ツ] [MVP+] lrg89: hi");
        assertTrue(m.matches());
        assertEquals("♫", m.group("emblem"));
        assertEquals("[✌] [Buddy ツ]", m.group("island"));
        assertEquals("[MVP+]", m.group("rank"));
        assertEquals("lrg89", m.group("name"));
        var guild = CHANNEL.compiled().matcher("Guild > [MVP+] Name [purr]: choco");
        assertTrue(guild.matches());
        assertEquals("[purr]", guild.group("guildRank"));
        var party = CHANNEL.compiled().matcher("Party > [MVP++] Name ✦: text");
        assertTrue(party.matches());
        assertEquals("✦", party.group("badge"));
    }
}
