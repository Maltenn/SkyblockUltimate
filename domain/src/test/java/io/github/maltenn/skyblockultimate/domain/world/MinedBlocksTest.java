package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MinedBlocksTest {
    private static final String STONE = "minecraft:stone";
    private static final String AIR = "minecraft:air";
    private static final String BEDROCK = "minecraft:bedrock";
    private static final Vec3 A = new Vec3(1, 2, 3);
    private static final Vec3 B = new Vec3(2, 2, 3);
    private final List<BlockMined> mined = new ArrayList<>();
    private boolean wanted = true;
    private final MinedBlocks blocks = new MinedBlocks(mined::add, () -> wanted);

    @BeforeEach
    void hook() {
        blocks.seesChanges(true);
    }

    @Test
    void theServerTakesTheBlockThePlayerDigs() {
        for (long now = 1_000; now <= 3_000; now += 50) blocks.digging(A, now);
        blocks.changed(STONE, AIR, A, 3_050);
        assertEquals(List.of(new BlockMined(STONE, A, 3_050)), mined);
        blocks.changed(AIR, BEDROCK, A, 3_100);
        assertEquals(1, mined.size());
    }

    @Test
    void theAnswerForABlockComesWhileTheNextOneIsDug() {
        blocks.digging(A, 1_000);
        blocks.digging(B, 1_050);
        blocks.digging(B, 1_300);
        blocks.changed(STONE, AIR, A, 1_350);
        blocks.changed(STONE, AIR, B, 1_400);
        assertEquals(List.of(A, B), mined.stream().map(BlockMined::position).toList());
    }

    @Test
    void anotherPlayersBlocksDoNotCount() {
        blocks.digging(A, 1_000);
        assertFalse(blocks.follows(B));
        blocks.changed(STONE, AIR, B, 1_010);
        // Dug once, left standing, and taken by somebody else later.
        blocks.changed(STONE, AIR, A, 1_000 + MinedBlocks.DIG_MILLIS + 1);
        assertEquals(List.of(), mined);
    }

    @Test
    void aPredictedBreakAndTheServersChangeAreOneBlock() {
        blocks.digging(A, 1_000);
        blocks.predicted(STONE, A, 1_050);
        blocks.changed(STONE, AIR, A, 1_150);
        assertEquals(1, mined.size());
    }

    @Test
    void aRefusedPredictionIsStillOneBlock() {
        blocks.digging(A, 1_000);
        blocks.predicted(STONE, A, 1_000);
        blocks.changed(AIR, STONE, A, 1_100); // the server puts it back
        blocks.predicted(STONE, A, 2_500);
        blocks.digging(A, 4_000);
        blocks.changed(STONE, AIR, A, 4_050);
        assertEquals(1, mined.size());
    }

    @Test
    void aBlockThatGrewBackCountsAgain() {
        blocks.predicted(STONE, A, 1_000);
        blocks.changed(AIR, STONE, A, 4_000);
        blocks.predicted(STONE, A, 5_000);
        assertEquals(2, mined.size());
        blocks.digging(B, 5_000);
        blocks.changed(STONE, BEDROCK, B, 5_000);
        blocks.changed(BEDROCK, STONE, B, 6_500);
        blocks.digging(B, 6_600);
        blocks.changed(STONE, BEDROCK, B, 6_650);
        assertEquals(4, mined.size());
    }

    @Test
    void withoutTheServersChangesPredictionsCountOnTheirOwn() {
        blocks.seesChanges(false);
        blocks.predicted(STONE, A, 1_000);
        blocks.predicted(STONE, A, 1_500);
        assertEquals(1, mined.size());
        blocks.predicted(STONE, A, 3_000);
        assertEquals(2, mined.size());
    }

    @Test
    void whatABlockTurnsInto() {
        blocks.digging(A, 1_000);
        blocks.changed("minecraft:prismarine", "minecraft:light_blue_wool", A, 1_010);
        assertEquals(0, mined.size());
        blocks.changed("minecraft:light_blue_wool", "minecraft:polished_diorite", A, 1_020);
        assertEquals(1, mined.size());
        blocks.digging(B, 1_000);
        blocks.changed(STONE, "minecraft:chest", B, 1_020);
        assertEquals(2, mined.size());
        blocks.digging(B, 3_000);
        blocks.changed("minecraft:chest", AIR, B, 3_010);
        assertEquals(2, mined.size());
    }

    @Test
    void anotherWorldAndNobodyListening() {
        blocks.digging(A, 1_000);
        blocks.predicted(STONE, B, 1_000);
        blocks.clear();
        blocks.changed(STONE, AIR, A, 1_010);
        assertEquals(1, mined.size());
        blocks.predicted(STONE, B, 1_020);
        assertEquals(2, mined.size());
        wanted = false;
        blocks.predicted(STONE, new Vec3(9, 9, 9), 1_030);
        assertEquals(2, mined.size());
    }

    @Test
    void aSnakeBlockShowsTheWallAgain() {
        blocks.digging(A, 1_000);
        blocks.changed("minecraft:lapis_block", "minecraft:blue_stained_glass", A, 1_010);
        assertEquals(0, mined.size());
        blocks.changed("minecraft:blue_stained_glass", STONE, A, 1_020);
        assertEquals(1, mined.size());
        blocks.changed("minecraft:blue_stained_glass", STONE, B, 1_030);
        assertEquals(1, mined.size());
    }
}
