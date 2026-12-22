package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import java.util.List;
import org.junit.jupiter.api.Test;

class AreaAtlasTest {
    private final AreaAtlas atlas = new AreaAtlas();
    private final Vec3 feet = new Vec3(.5, 60.5, .5);

    private Point door(int x) { return new Point(x, 60, 0, "Old Town", true); }

    @Test
    void spreadAndFallback() {
        Point inside = new Point(0, 60, 0, "", false);
        atlas.add("hub", "Farm", inside);
        assertEquals(inside, atlas.nearest("hub", "Farm", feet));
        assertTrue(atlas.add("hub", "Farm", door(10)));
        assertFalse(atlas.add("hub", "Farm", door(22)));
        for (int x : new int[]{23, 100, 150, 200, 250, 300}) assertTrue(atlas.add("hub", "Farm", door(x)));
        assertEquals(door(23), atlas.nearest("hub", "Farm", feet));
        assertEquals(door(200), atlas.nearest("hub", "Farm", new Vec3(211, 60, 0)));
        assertEquals(6, atlas.encode().split(";").length);
        assertEquals(atlas.encode(), AreaAtlas.decode(atlas.encode()).encode());
    }

    @Test
    void limitsStillAllowNewEntrances() {
        for (int i = 0; i < 400; i++) assertTrue(atlas.add("map" + i / 60, "Area " + i, door(0)));
        assertFalse(atlas.add("map7", "Farm", door(0)));
        atlas.forget("map6", "Area 399");
        assertFalse(atlas.add("map0", "Farm", door(0)));
        assertTrue(atlas.add("map0", "Area 1", door(55)));
        assertTrue(atlas.add("map7", "Farm", door(0)));
    }

    @Test
    void search() {
        for (String name : List.of("West Farm", "Farmhouse", "Farm", "Stillgore Château"))
            atlas.add("hub", name, door(10));
        assertEquals(List.of("Farm"), atlas.find("hub", "FARM"));
        assertEquals(List.of("Farmhouse", "Farm"), atlas.find("hub", "far"));
        assertEquals(List.of("Stillgore Château"), atlas.find("hub", "chateau"));
    }

    @Test
    void damagedRecordsAreLocal() {
        var restored = AreaAtlas.decode("hub|Farm|e 10 60 0 Old Town; e bad|\ninvalid\n"
                + "hub|Hill|e 1 60 0 ;e x 2 3 |\nhub|Farm|e 30001 60 0 ;e 5 320 0 |i 0 -64 0\n"
                + "the_end|Farm|e -30000 319 30000 |\nhub|Camp||i 2 -65 3");
        assertEquals(List.of("Farm"), restored.find("hub", ""));
        assertEquals(-64, restored.nearest("hub", "Farm", feet).y());
        assertEquals(319, restored.nearest("the_end", "Farm", feet).y());
        assertEquals(restored.encode(), AreaAtlas.decode(restored.encode()).encode());
    }
}
