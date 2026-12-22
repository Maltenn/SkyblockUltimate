package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class SafariSightTest {
    @Test void nearestAndExpiryPerId() {
        var sight = new SafariSight();
        var player = new Vec3(0, 0, 0);
        var near = new NameTag(2, "\uE087 Hideyho", player);
        sight.update(List.of(new NameTag(1, "\uE087 Strongarm", player.add(8, 0, 0)), near,
                new NameTag(3, "Unrelated", player)), 0);
        assertFalse(sight.update(List.of(near), 2999));
        assertEquals(List.of(2, 1), sight.nearest(player).stream().map(SafariSight.Tag::id).toList());
        assertTrue(sight.expire(3000));
        assertEquals(1, sight.nearest(player).size());
        assertTrue(sight.expire(5999));
    }
}
