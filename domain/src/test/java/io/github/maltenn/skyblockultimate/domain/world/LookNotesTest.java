package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.domain.fact.FactCodec;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.EntityLook;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LookNotesTest {
    private static final String SKIN = "ab".repeat(32);
    private static final String OTHER = "cd".repeat(32);
    private static final LookNotes.People NOBODY = new LookNotes.People(Set.of(), Set.of());

    private final LookNotes notes = new LookNotes(catalog());

    private static PatternCatalog catalog() {
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        return catalog;
    }

    private static Facts.Entities at(String kind, String... tags) {
        List<SeenEntity> seen = new ArrayList<>();
        seen.add(new SeenEntity(1, kind, null, 0, 64, 0, .6, 1.8));
        for (int i = 0; i < tags.length; i++) {
            seen.add(new SeenEntity(10 + i, SeenEntity.NAME_TAG, tags[i], 0, 66.3 - i * .25, 0, 0, 0));
        }
        return new Facts.Entities("Me", 0, 64, 0, seen);
    }

    private static Optional<LookNotes.Body> npc(String skin) {
        return Optional.of(new LookNotes.Body("minecraft:player", skin, true, null, List.of()));
    }

    private static Optional<LookNotes.Body> zombie(String held) {
        return Optional.of(new LookNotes.Body("minecraft:zombie", null, false, OTHER, List.of(
                new EntityLook.Worn("chest", "minecraft:leather_chestplate", "ff0000"),
                new EntityLook.Worn("mainhand", held, null))));
    }

    @Test
    void notesAnNpcOnceAndAgainInTheNextRecording() {
        var seen = at(SeenEntity.MOB, "Tia the Fairy", "CLICK");
        var look = new EntityLook("Tia the Fairy", "minecraft:player", false, SKIN, true, null, List.of());
        assertEquals(List.of(look), notes.note(seen, id -> npc(SKIN), () -> NOBODY));
        assertTrue(notes.note(seen, id -> npc(SKIN), () -> NOBODY).isEmpty());
        notes.clear();
        assertEquals(List.of(look), notes.note(seen, id -> npc(SKIN), () -> NOBODY));
    }

    @Test
    void notesABossWithItsItemsAndEachNewLook() {
        var seen = at(SeenEntity.MOB, "☠ Revenant Horror IV 1.5M❤", "Spawned by: Me");
        var look = notes.note(seen, id -> zombie("minecraft:diamond_hoe"), () -> NOBODY).getFirst();
        assertEquals("Revenant Horror", look.name());
        assertTrue(look.boss());
        assertEquals(OTHER, look.head());
        assertEquals(1, notes.note(seen, id -> zombie("minecraft:golden_hoe"), () -> NOBODY).size());
        for (int i = 0; i < 20; i++) {
            int n = i;
            notes.note(seen, id -> zombie("minecraft:item_" + n), () -> NOBODY);
        }
        assertTrue(notes.note(seen, id -> zombie("minecraft:late"), () -> NOBODY).isEmpty());
    }

    @Test
    void aBossLabelWithoutLevelFindsItsPlayerShapedBody() {
        assertEquals("Livid", notes.note(at(SeenEntity.MOB, "﴾ Livid ﴿"), id -> npc(SKIN), () -> NOBODY)
                .getFirst().name());
    }

    @Test
    void neverARealPlayer() {
        // Their own body, a skin one of them wears, and names with a player's name in them.
        assertTrue(notes.note(at(SeenEntity.PLAYER, "Some Title"), id -> Optional.empty(), () -> NOBODY).isEmpty());
        var people = new LookNotes.People(Set.of("Some_Name12"), Set.of(SKIN));
        assertTrue(notes.note(at(SeenEntity.MOB, "Statue"), id -> npc(SKIN), () -> people).isEmpty());
        for (String tag : List.of("[Lv100] Stranger's Ender Dragon", "Throwpos' Green Jerry 3 Hits",
                "some_name12", "Hero Some_Name12", "Me", "[Lv1] Friend’s Zombie 100/100❤")) {
            assertTrue(notes.note(at(SeenEntity.MOB, tag), id -> npc(OTHER), () -> people).isEmpty(), tag);
        }
        for (String tag : List.of("Mercenary", "[Lv100] Arachne's Keeper 3,000/3,000❤")) {
            assertEquals(1, notes.note(at(SeenEntity.MOB, tag), id -> npc(OTHER), () -> people).size(), tag);
        }
    }

    @Test
    void waitsForASkinThatIsStillLoading() {
        var seen = at(SeenEntity.MOB, "Banker");
        assertTrue(notes.note(seen, id -> Optional.empty(), () -> NOBODY).isEmpty());
        assertEquals(1, notes.note(seen, id -> npc(SKIN), () -> NOBODY).size());
    }

    @Test
    void theRecordingLineIsWhatTheSkinsToolReads() {
        var look = new EntityLook("Tia the Fairy", "minecraft:player", false, SKIN, true, null,
                List.of(new EntityLook.Worn("mainhand", "minecraft:stick", null)));
        String line = FactCodec.encode(new TimedFact(5, look));
        assertEquals("{\"tick\":5,\"type\":\"entity_look\",\"fact\":{\"name\":\"Tia the Fairy\","
                + "\"type\":\"minecraft:player\",\"boss\":false,\"skin\":\"" + SKIN + "\",\"slim\":true,"
                + "\"worn\":[{\"slot\":\"mainhand\",\"item\":\"minecraft:stick\"}]}}", line);
        assertEquals(look, FactCodec.decode(line).fact());
    }
}
