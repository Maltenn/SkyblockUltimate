package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.features.everyday.GriffinJudge.Ritual;
import io.github.maltenn.skyblockultimate.features.everyday.GriffinJudge.Stage;
import io.github.maltenn.skyblockultimate.features.everyday.GriffinJudge.Verdict;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GriffinJudgeTest {
    static SkyblockItem item(String id, String name) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void usesWholeIdsAndRecognizableSpadeNamesOnly() {
        for (String id : List.of("ANCESTRAL_SPADE", "ARCHAIC_SPADE", "DEIFIC_SPADE")) {
            assertTrue(GriffinJudge.spade(item(id, ""), Set.of()));
        }
        assertTrue(GriffinJudge.spade(item("", "§6Archaic Ritual §aSpade"), Set.of()));
        assertTrue(GriffinJudge.spade(item("NEW", ""), Set.of("NEW")));
        assertFalse(GriffinJudge.spade(item("NEW", "Garden Spade"), Set.of("NEWER")));
        assertFalse(GriffinJudge.spade(item("", "Deific Spade Fragment"), Set.of()));
    }

    @Test
    void distinguishesMissingUnknownAndUnderLevelledPets() {
        assertEquals(Verdict.UNKNOWN_PET, GriffinJudge.petVerdict(null, Rarity.COMMON));
        assertEquals(Verdict.NO_PET, GriffinJudge.petVerdict(PetReading.identity("", 0, true), Rarity.COMMON));
        assertEquals(Verdict.WRONG_PET, GriffinJudge.petVerdict(PetReading.identity("Griffin Bee", 1, false), Rarity.COMMON));
        assertEquals(Verdict.UNKNOWN_PET, GriffinJudge.petVerdict(PetReading.identity("Griffin", 1, false), Rarity.COMMON));
        for (Rarity rarity : List.of(Rarity.COMMON, Rarity.RARE, Rarity.LEGENDARY, Rarity.MYTHIC)) {
            var pet = new PetReading("[Lvl 99] gRiFfin ✦", 99, rarity, -1, -1, -1, null, false, false);
            assertEquals(rarity == Rarity.COMMON || rarity == Rarity.RARE ? Verdict.LOW_RARITY : Verdict.OK,
                    GriffinJudge.petVerdict(pet, Rarity.LEGENDARY));
        }
    }

    private Stage stage(Ritual ritual, boolean held, boolean hotbar, Long dig, long now) {
        return GriffinJudge.judge(null, Rarity.RARE, ritual, held, hotbar, dig, now).stage();
    }

    @Test
    void ritualProofOutlivesTheDiggingStage() {
        assertEquals(Stage.READY, stage(Ritual.ACTIVE, false, true, null, 0));
        assertEquals(Stage.IDLE, stage(Ritual.UNKNOWN, false, true, null, 0));
        assertEquals(Stage.DIGGING, stage(Ritual.UNKNOWN, true, false, null, 0));
        assertEquals(Stage.IDLE, stage(Ritual.INACTIVE, true, true, null, 0));
        assertEquals(Stage.DIGGING, stage(Ritual.INACTIVE, false, false, 0L, 59_999));
        assertEquals(Stage.READY, stage(Ritual.INACTIVE, false, true, 0L, 60_000));
        assertEquals(Stage.IDLE, stage(Ritual.INACTIVE, true, true, 0L, 600_000));
        assertEquals(Verdict.IDLE, GriffinJudge.judge(null, Rarity.RARE, Ritual.ACTIVE, false, false, null, 0).verdict());
    }
}
