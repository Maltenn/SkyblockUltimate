package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;

class BuildSiteTest {
    private static NameTag tag(int x, int y, String text) {
        return new NameTag(x * 10 + y, text, new Vec3(x, y, 0));
    }

    @Test
    void matchingTextDoesNotKeepOldPositionsOrCounts() {
        var site = new BuildSite();
        var first = site.scan(List.of(tag(1, 0, "Progress 45%"), tag(5, 0, "Complete!")));
        assertEquals(2, first.piles().size());
        var moved = site.scan(List.of(tag(10, 0, "Progress 45%")));
        assertEquals(List.of(new BuildSite.Pile(new Vec3(10, 0, 0), OptionalInt.of(45), false)), moved.piles());
        assertEquals(100, site.scan(List.of(tag(10, 0, "Progress 100%"))).percent().orElseThrow());
    }

    @Test
    void stacksAndEstimates() {
        String prompt = "Sneak and punch to build!";
        var site = BuildSite.read(List.of(tag(1, 3, prompt), tag(0, 0, "Progress 45%"),
                tag(5, 0, prompt), tag(10, 0, prompt), tag(10, 1, "Complete!"), tag(20, 0, "Dropship")));
        assertEquals(List.of(new BuildSite.Pile(new Vec3(0, 0, 0), OptionalInt.of(45), false),
                new BuildSite.Pile(new Vec3(5, 0, 0), OptionalInt.empty(), false),
                new BuildSite.Pile(new Vec3(10, 0, 0), OptionalInt.empty(), true)), site.piles());
        assertEquals(72, site.percent().orElseThrow());
        assertTrue(site.total().isEmpty());
        assertTrue(BuildSite.read(List.of(tag(0, 0, prompt))).percent().isEmpty());
    }

    @Test
    void bestTotalAndBoundedPiles() {
        var tags = new ArrayList<NameTag>();
        for (int i = 0; i < 20; i++) tags.add(tag(i * 2, 0, "Progress 100%"));
        tags.add(tag(0, 5, "Building Progress 45% (3 Players Helping)"));
        tags.add(tag(0, 6, "Ballista 20% (9999999999999 Players Helping)"));
        var site = BuildSite.read(tags);
        assertEquals(16, site.piles().size());
        assertTrue(site.piles().stream().allMatch(BuildSite.Pile::done));
        assertEquals(45, site.percent().orElseThrow());
        assertEquals(3, site.helpers().orElseThrow());
    }

    @Test
    void manyOtherTagsNeverHideAPile() {
        var site = new BuildSite();
        for (int i = 0; i < 1200; i++) {
            var reading = site.scan(List.of(tag(0, 0, "Zombie " + i + "/2000"), tag(5, 0, "Progress " + i % 100 + "%"),
                    tag(9, 0, "Building Progress " + i % 100 + "% (" + i % 4 + " Players Helping)")));
            assertEquals(1, reading.piles().size());
            assertEquals(i % 100, reading.piles().getFirst().percent().orElseThrow());
            assertEquals(i % 100, reading.total().orElseThrow());
            assertEquals(i % 4, reading.helpers().orElseThrow());
        }
    }
}
