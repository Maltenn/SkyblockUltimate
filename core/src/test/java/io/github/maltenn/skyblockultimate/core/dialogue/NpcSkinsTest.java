package io.github.maltenn.skyblockultimate.core.dialogue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.dialogue.NpcSkins.Skin;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NpcSkinsTest {
    private static final String A = "a".repeat(64);
    private static final String B = "b".repeat(64);
    private static final String C = "c".repeat(59);

    private static NpcSkins table(String rows) {
        return NpcSkins.parse(JsonParser.parseString("{\"version\":1,\"npcs\":{" + rows + "}}").getAsJsonObject());
    }

    @Test
    void theBundledTableKnowsTheNpcsEveryoneMeets() {
        NpcSkins skins = NpcSkins.bundled();
        assertTrue(skins.size() >= 550, "rows: " + skins.size());
        for (String name : List.of("Elizabeth", "Jacob", "Maddox the Slayer", "Tia the Fairy", "Kat", "Hoppity", "Mort",
                "Fetchur", "Oringo", "Queen Mismyla", "Clerk Seraphine", "Jerry", "Sirius", "Agatha", "Puzzler",
                "Aatrox", "Marina", "Diana", "Hungry Hiker", "Master Tao", "Feast Chef Ted", "Scorpius' Ex-Lawyer")) {
            assertTrue(skins.find(name, false).isPresent(), name);
        }
        assertTrue(skins.find("Marina", false).orElseThrow().slim(), "slim arms");
        assertFalse(skins.find("Jacob", false).orElseThrow().slim(), "wide arms");
        assertTrue(skins.find("Nobody We Know", false).isEmpty());
    }

    @Test
    void aNameMatchesHoweverTheChatWritesIt() {
        NpcSkins skins = table("\"Jacob's Aide\":\"" + A + "\",\"Marina\":\"" + B + ":slim\",\"Dr. Stone\":\"" + C + "\"");
        for (String name : List.of("Jacob's Aide", "\u00a7bJacob\u2019s  Aide\u00a7f", "JACOB'S AIDE", "Jacob's\u202fAide", "Jacob's\u00a0Aide", "\u2706 Jacob's Aide",
                "Jacob's Aide (Rift)")) {
            assertEquals(Optional.of(new Skin(A, false)), skins.find(name, false), name);
        }
        for (String name : List.of("Mayor Marina", "Minister Marina", "[Lv100] Marina")) {
            assertEquals(Optional.of(new Skin(B, true)), skins.find(name, false), name);
        }
        assertTrue(skins.find("Dr. Stone", false).isPresent());
        assertTrue(skins.find("Marin", false).isEmpty(), "no guessing");
        assertTrue(skins.find("", false).isEmpty());
        assertTrue(skins.find("\u2706", false).isEmpty());
    }

    @Test
    void theRiftHasItsOwnVersionOfSomePeople() {
        NpcSkins skins = table("\"Kat\":\"" + A + "\",\"Kat@rift\":\"" + B + "\",\"Roger\":\"" + C + "\"");
        assertEquals(A, skins.find("Kat", false).orElseThrow().texture());
        assertEquals(B, skins.find("Kat", true).orElseThrow().texture());
        assertEquals(C, skins.find("Roger", true).orElseThrow().texture(), "the only one there is");
        NpcSkins bundled = NpcSkins.bundled();
        assertNotEquals(bundled.find("Maddox the Slayer", true), bundled.find("Maddox the Slayer", false));
    }

    @Test
    void onlyMinecraftsOwnSkinHostCounts() {
        assertEquals(Optional.of(new Skin(A, true)), Skin.ofUrl("http://textures.minecraft.net/texture/" + A, true));
        assertEquals("https://textures.minecraft.net/texture/" + A, new Skin(A, false).url());
        assertTrue(Skin.ofUrl("https://example.org/texture/" + A, false).isEmpty());
        assertTrue(Skin.ofUrl("https://textures.minecraft.net/texture/../" + A, false).isEmpty());
        assertTrue(Skin.ofUrl(null, false).isEmpty());
    }

    @Test
    void aSeenSkinIsKeptOnDiskAndWrittenOnlyWhenItIsNews(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("npc-skins.json");
        List<Runnable> writes = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        NpcSkinMemory memory = new NpcSkinMemory(file, writes::add, problems::add);
        memory.remember("\u00a7aBanker", false, new Skin(A, true));
        memory.remember("Banker", false, new Skin(A, true));
        assertEquals(1, writes.size(), "the same skin again is no news");
        memory.remember("Banker", true, new Skin(B, false));
        writes.forEach(Runnable::run);
        NpcSkinMemory again = new NpcSkinMemory(file, writes::add, problems::add);
        assertEquals(Optional.of(new Skin(A, true)), again.find("Banker", false));
        assertEquals(Optional.of(new Skin(B, false)), again.find("Banker", true));
        Files.writeString(file, "not json");
        Files.deleteIfExists(io.github.maltenn.skyblockultimate.core.storage.AtomicFiles.backupOf(file));
        assertEquals(0, new NpcSkinMemory(file, writes::add, problems::add).size(), "a broken file starts afresh");
        assertTrue(problems.isEmpty(), problems.toString());
    }
}
