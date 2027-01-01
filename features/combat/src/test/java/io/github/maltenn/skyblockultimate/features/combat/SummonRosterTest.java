package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.SummonRoster.Reason.*;
import static io.github.maltenn.skyblockultimate.features.combat.SummonRoster.classify;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class SummonRosterTest {
    private final SummonRoster roster = new SummonRoster();
    private final Vec3 here = new Vec3(0, 64, 0);

    @Test
    void ownersPeaksAndBands() {
        var tags = List.of(new NameTag(1, "[Lv5] _Foo's Tank Zombie 1.2M❤", here),
                new NameTag(2, "3lden's Bat 500k/1M\uE010", here));
        var first = roster.update(tags, "_FOO", here, 0).live();
        assertEquals(1, first.size());
        assertEquals(Tone.SUCCESS, first.getFirst().tone());
        var quarter = List.of(new NameTag(1, "_Foo's Tank Zombie 300,000❤", here));
        assertEquals(Tone.WARNING, roster.update(quarter, "_Foo", here, 10).live().getFirst().tone());
        assertTrue(roster.update(tags, "", here, 20).live().isEmpty());
        var half = roster.update(tags, "3Lden", here, 30).live().getFirst();
        assertEquals(1000000, half.max());
        assertEquals(Tone.WARNING, half.tone());
        roster.update(List.of(), "3lden", here, 50);
        var low = new NameTag(2, "3lden's Bat 200k❤", here);
        var returned = roster.update(List.of(low), "3lden", here, 500);
        assertEquals(Tone.DANGER, returned.live().getFirst().tone());
        assertEquals(20, returned.live().getFirst().percent());
        assertTrue(returned.gone().isEmpty());
    }

    @Test
    void typeIconsBeforeTheOwner() {
        var live = roster.update(List.of(new NameTag(1, "\uE084 Me's Tank Zombie 1.2M❤", here),
                new NameTag(2, "[Lv5] \uE084\uE081 Me's Skeleton Master 500k/1M❤", here)), "Me", here, 0).live();
        assertEquals(List.of("Skeleton Master", "Tank Zombie"), live.stream().map(SummonRoster.Summon::name).toList());
    }

    @Test
    void disappearanceWindow() {
        roster.update(List.of(new NameTag(1, "Me's Bat 1B❤", here.add(16, 0, 0))), "Me", here, 0);
        assertTrue(roster.update(List.of(), "Me", here, 3000).gone().isEmpty());
        assertTrue(roster.update(List.of(), "Me", here, 3999).gone().isEmpty());
        var gone = roster.update(List.of(), "Me", here, 4000).gone().getFirst();
        assertEquals(DIED, classify(gone, 999, -1, 4000, 16));
        assertEquals(LOST, classify(gone, -1, -1, 4000, 15));
        assertEquals(DESPAWNED, classify(gone, 1000, -1, 4000, 16));
        assertEquals(DESPAWNED, classify(gone, 4000, -1, 4000, 16));
        assertEquals(RECALLED, classify(gone, -1, 3000, 4000, 16));
        assertTrue(roster.update(List.of(), "Me", here, 5000).gone().isEmpty());
    }

    @Test
    void aTagAtZeroIsDeadNotWeak() {
        roster.update(List.of(new NameTag(1, "Me's Bat 1M❤", here)), "Me", here, 0);
        var zero = List.of(new NameTag(1, "Me's Bat 0❤", here));
        assertTrue(roster.update(zero, "Me", here, 500).live().isEmpty());
        assertTrue(roster.update(zero, "Me", here, 1200).gone().isEmpty());
        assertEquals(1, roster.update(List.of(), "Me", here, 1500).gone().size());
        assertTrue(roster.update(List.of(), "Me", here, 3000).gone().isEmpty());
    }
}
