package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.GroundBlocks;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GroundReaderTest {
    private final GroundReader reader = new GroundReader();
    private final Set<Integer> unloaded = new HashSet<>();
    private boolean available = true;
    private int reads, raised;

    /** Every block is as high as its x within the section, sections above 64 are empty. */
    private void connect() {
        reader.setSource(new GroundReader.Source() {
            @Override public boolean available() { return available; }
            @Override public GroundReader.Section read(int x, int y, int z, byte[] into) {
                if (unloaded.contains(x)) return GroundReader.Section.UNLOADED;
                if (y >= 4) return GroundReader.Section.EMPTY;
                reads++;
                for (int i = 0; i < 4096; i++) into[i] = (byte) ((i & 15) + raised);
                return GroundReader.Section.READ;
            }
        });
    }

    private void ticks(int ticks) { for (int i = 0; i < ticks; i++) reader.tick(); }

    @Test void readsALittleEveryTickAndKeepsUp() {
        assertFalse(reader.available());
        assertSame(GroundBlocks.Ground.NONE, reader.read(new Vec3(0, 0, 0), new Vec3(1, 1, 1)));
        connect();
        var ground = reader.read(new Vec3(-20, 50, -3), new Vec3(-2, 70, 5));
        assertTrue(reader.reading());
        reader.tick();
        assertEquals(GroundReader.PER_TICK, reads);
        assertFalse(ground.ready());
        ticks(1);
        assertTrue(ground.ready());
        assertEquals(4, reads);
        assertEquals(12, ground.at(-20, 50, -3));
        assertEquals(14, ground.at(-2, 63, 5));
        assertEquals(GroundBlocks.FREE, ground.at(-2, 64, 5));
        assertEquals(GroundBlocks.UNKNOWN, ground.at(-1, 63, 5));
        int version = ground.version();
        reader.changed(-1, 63, 5, 3);
        reader.changed(-2, 63, 5, 14);
        assertEquals(version, ground.version(), "outside, or the same as before");
        reader.changed(-2, 63, 5, GroundBlocks.FREE);
        assertNotEquals(version, ground.version());
        assertEquals(GroundBlocks.FREE, ground.at(-2, 63, 5));
        ticks(50);
        assertEquals(4, reads, "nothing to do");
        ground.close();
        assertFalse(reader.reading());
    }

    @Test void looksAgainForWhatWasNotLoaded() {
        connect();
        unloaded.addAll(Set.of(0, 1));
        var ground = reader.read(new Vec3(0, 60, 0), new Vec3(31, 66, 3));
        ticks(3);
        assertFalse(ground.ready());
        unloaded.remove(0);
        ticks(GroundReader.RETRY + 1);
        assertTrue(ground.ready(), "a part of the box is enough to begin");
        assertEquals(5, ground.at(5, 60, 0));
        assertEquals(GroundBlocks.UNKNOWN, ground.at(20, 60, 0));
        reader.changed(20, 60, 0, 16);
        assertEquals(GroundBlocks.UNKNOWN, ground.at(20, 60, 0), "comes with its section");
        int version = ground.version();
        unloaded.clear();
        ticks(GroundReader.RETRY + 1);
        assertEquals(4, ground.at(20, 60, 0));
        assertNotEquals(version, ground.version());
        reader.reset();
        assertFalse(ground.ready(), "another world");
        assertEquals(GroundBlocks.UNKNOWN, ground.at(5, 60, 0));
        available = false;
        ticks(5);
        assertFalse(ground.ready());
    }

    @Test void aWorldThatTellsNoChangesIsReadAgain() {
        connect();
        var ground = reader.read(new Vec3(0, 60, 0), new Vec3(31, 66, 3));
        ticks(3);
        assertTrue(ground.ready());
        int version = ground.version();
        reader.again();
        ticks(3);
        assertEquals(version, ground.version(), "nothing is different: no way is worked out anew");
        raised = 1;
        reader.again();
        assertEquals(5, ground.at(5, 60, 0), "what was read stays until it is read again");
        ticks(3);
        assertTrue(ground.ready());
        assertEquals(6, ground.at(5, 60, 0));
        assertNotEquals(version, ground.version());
        unloaded.add(1);
        reader.again();
        ticks(3);
        assertEquals(5, ground.at(20, 60, 0), "a part that went away keeps what was known");
    }

    @Test void boxesHaveALimit() {
        connect();
        assertSame(GroundBlocks.Ground.NONE, reader.read(new Vec3(0, 0, 0), new Vec3(GroundBlocks.SIDE, 1, 1)));
        assertSame(GroundBlocks.Ground.NONE, reader.read(new Vec3(0, 0, 0), new Vec3(127, 99, 127)));
        assertSame(GroundBlocks.Ground.NONE, reader.read(new Vec3(5, 0, 0), new Vec3(4, 1, 1)));
        assertFalse(reader.reading());
    }
}
