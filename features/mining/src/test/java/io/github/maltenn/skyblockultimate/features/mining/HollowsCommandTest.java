package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class HollowsCommandTest {
    private HollowsCommand.Result run(String args) {
        return HollowsCommand.run("", Optional.of(new Vec3(400, 80, 600)), args);
    }

    @Test
    void commands() {
        assertEquals("No Hollows places known in this lobby", run("").message());
        assertEquals("list", HollowsCommand.run("list", Optional.empty(), "").message());
        assertEquals(400, run("add Fairy Grotto").edit().get("x"));
        assertEquals(512, run("add Fairy Grotto 512 70 512").edit().get("x"));
        assertTrue(run("add Divan 199 70 512").edit().isEmpty());
        assertEquals("Mines of Divan", run("remove divan").edit().get("place"));
        assertEquals("reset", run("reset").edit().get("action"));
        assertEquals("", run("share").edit().get("place"));
        assertEquals("King Yolkar", run("share Goblin King").edit().get("place"));
        assertTrue(run("share prince").message().contains("Odawa"));
        assertTrue(run("help").message().startsWith("Use /sbu"));
    }
}
