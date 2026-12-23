package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.world.IslandNames;
import io.github.maltenn.skyblockultimate.core.world.WaypointCodec;
import java.util.*;
import org.junit.jupiter.api.Test;

class NaturalVeinsTest {
    private final Vec3 p = new Vec3(318, 100, 400);
    private final NaturalVeins book = new NaturalVeins();

    @Test void bridgeAcrossCellsKeepsUniqueBlocksAndLobbyHistory() {
        book.learn(Gem.Type.RUBY, p, "a", 1);
        book.learn(Gem.Type.RUBY, p.add(6, 0, 0), "b", 2);
        assertEquals(2, book.size());
        book.learn(Gem.Type.RUBY, p.add(3, 0, 0), "a", 3);
        book.learn(Gem.Type.RUBY, p, "a", 4);
        book.learn(Gem.Type.JADE, p, "a", 5);
        var read = NaturalVeins.load(book.save());
        assertEquals(2, read.size());
        assertEquals(1, read.known());
        var ruby = read.near(p, 4).getLast();
        assertEquals(p.add(3.5, .5, .5), ruby.center());
        assertEquals(3, ruby.blocks.size());
        assertEquals(Set.of("a", "b"), ruby.servers);
        assertEquals(4, ruby.last);
        assertEquals(0, NaturalVeins.load(book.save() + ";broken").size());
        assertEquals(0, NaturalVeins.load("RUBY|2|a|0").size());
    }

    @Test void importReadsCentresAndGemNames() {
        book.learn(Gem.Type.JADE, p, "a", 1);
        book.learn(Gem.Type.RUBY, p.add(6, 0, 0), "b", 2);
        var read = assertInstanceOf(WaypointCodec.Read.Ok.class,
                WaypointCodec.read(book.share(), Optional.empty(), new IslandNames(List.of())));
        var points = read.groups().getFirst().points();
        assertEquals(2, points.size());
        assertEquals("Jade", points.getFirst().name());
        assertEquals("Ruby", points.getLast().name());
        assertEquals(324, points.getLast().x());
    }

    @Test void oldestSingleGoesBeforeConfirmedSpot() {
        book.learn(Gem.Type.JADE, p, "a", 0);
        book.learn(Gem.Type.JADE, p, "b", 1);
        for (int i = 0; i < NaturalVeins.LIMIT; i++)
            book.learn(Gem.Type.RUBY, new Vec3(210 + i % 50 * 10, 60, 210 + i / 50 * 10), "b", i+2);
        assertEquals(NaturalVeins.LIMIT, book.size());
        assertEquals(1, book.known());
        assertTrue(book.near(new Vec3(210, 60, 210), 3).isEmpty());
        assertEquals(1, book.near(new Vec3(220, 60, 210), 3).size());
    }
}
