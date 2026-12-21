package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class CapsuleSightTest {
    private final CapsuleSight sight = new CapsuleSight();
    private final Vec3 eye = new Vec3(0, 0, 0);
    private final Optional<Vec3> player = Optional.of(eye);

    @Test void selectionAndExpiry() {
        var near = new Vec3(1, 1, 0);
        var aligned = new Vec3(8, .1, 0);
        assertTrue(sight.find("Bug", Optional.empty(), player, 0).isEmpty());
        sight.see(List.of(new NameTag(1, "\uE087 Bug", near),
                new NameTag(2, "\uE099 SPARKLING BUG", aligned),
                new NameTag(3, "\uE087 Bug", new Vec3(-3, 0, 0)),
                new NameTag(4, "\uE087 Honeybug", eye)), 3000);
        var ray = Optional.of(new CapsuleSight.Throw(eye, new Vec3(2, 0, 0), 0));
        assertEquals(Optional.of(aligned), sight.find("Bug", ray, player, 5000));
        assertEquals(Optional.of(near), sight.find("Bug", ray, player, 5001));
        assertEquals(Optional.of(near), sight.find("Bug", Optional.empty(), player, 6000));
        assertTrue(sight.find("Other", ray, player, 6000).isEmpty());
        assertTrue(sight.find("Bug", Optional.empty(), player, 6001).isEmpty());
    }

    @Test void bodyMustMatchAtTheSeenSpot() {
        Box box = Box.around(eye, 1, 1);
        var body = new Mob(2, "Bug", OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                false, Optional.empty(), false, List.of(), eye, Optional.of(box));
        Vec3 point = eye.add(0, 1.5, 0);
        sight.see(List.of(new NameTag(1, "\uE123 SPARKLING Bug", point)), List.of(body), 0);
        sight.see(List.of(), List.of(), 100);
        assertEquals(box, sight.box("Bug", point));
        assertEquals(Box.around(point.add(0, -1, 0), .6, .6), sight.box("Other", point));
    }

    @Test void capAndReplacement() {
        for (int i = 0; i < 65; i++) sight.see(List.of(new NameTag(i, "\uE123 Bug" + i, eye)), i);
        assertTrue(sight.find("Bug0", Optional.empty(), player, 65).isEmpty());
        assertEquals(player, sight.find("Bug1", Optional.empty(), player, 65));
        sight.see(List.of(new NameTag(1, "\uE123 Other", eye)), 66);
        assertTrue(sight.find("Bug1", Optional.empty(), player, 66).isEmpty());
    }
}
