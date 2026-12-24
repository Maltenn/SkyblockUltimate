package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class RescuePlacesTest {
    @Test void wiki() {
        assertEquals(8, RescuePlaces.ALL.size());
        assertEquals(4, RescuePlaces.guards("barbarian").size());
        assertEquals(java.util.List.of(), RescuePlaces.guards("mage"), "none is known");
        assertEquals(2, RescuePlaces.ALL.stream().filter(p -> p.kind().equals("recruiter")).count());
        assertEquals(2, RescuePlaces.ALL.stream().filter(p -> p.kind().equals("agent")).count());
        assertEquals("Cathedral", RescuePlaces.agent("barbarian").place());
        assertEquals("The Bastion", RescuePlaces.agent("mage").place());
        assertEquals(new Vec3(-624.5, 120, -961.5), RescuePlaces.agent("mage").point());
        var town = new Vec3(-581.5, 100, -690.5);
        assertEquals("barbarian", RescuePlaces.nearest(town.add(16, 0, 0)));
        assertEquals("", RescuePlaces.nearest(town.add(17, 0, 0)));
        assertEquals("mage", RescuePlaces.nearest(new Vec3(-120.5, 92, -751.5)));
    }
}
