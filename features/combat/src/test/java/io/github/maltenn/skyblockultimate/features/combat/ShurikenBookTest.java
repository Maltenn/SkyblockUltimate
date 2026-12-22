package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ShurikenBookTest {
    private final ShurikenBook book = new ShurikenBook();
    private final ShurikenBook.Options options = new ShurikenBook.Options(
            ShurikenBook.Options.parse(Shurikens.NAMES.defaultValue()), true, true, 24, 1, 2);
    private final Vec3 player = new Vec3(0, 64, 0);

    private Mob mob(int id, String name, String suffix) {
        return new Mob(id, name, OptionalInt.empty(), suffix.contains("❤") ? OptionalLong.of(10) : OptionalLong.empty(),
                OptionalLong.empty(), false, Optional.empty(), false, List.of(name + suffix),
                player.add(id, 0, 0), Optional.empty());
    }

    private ShurikenBook.Result read(long now, Mob... mobs) {
        return book.read(List.of(mobs), player, 2, false, options, now);
    }

    @Test
    void exactOrOnePrefixAndRealTargetsOnly() {
        assertTrue(options.listed("yETi"));
        assertTrue(options.listed("Empyrean Minos Champion"));
        assertTrue(options.listed("Corrupted Yeti"));
        assertFalse(options.listed("Small Baby Yeti"));
        assertFalse(options.listed("Yeti Follower"));
        assertFalse(options.listed("MiniYeti"));
        assertFalse(options.listed("Empyrean King Minos"));
        assertTrue(ShurikenBook.Options.parse(" King Minos, Yeti ").contains("king minos"));
        Mob[] group = {mob(1, "Baby Yeti", ""), mob(2, "aCorrupted Yetia", " 10❤"),
                mob(3, "Voidgloom Seraph", " IV 94 Hits"), mob(4, "Yeti Follower", " 10❤")};
        assertTrue(read(0, group).labels().isEmpty());
        assertTrue(read(999, group).labels().isEmpty());
        var labels = read(1000, group).labels();
        assertEquals(2, labels.size());
        assertEquals(new Vec3(2, 63.5, 0), labels.getFirst().position());
        assertEquals("No shuriken", labels.getLast().text());
    }

    private Mob boss(int id, boolean own, long health) {
        var feet = player.add(0, 0, id);
        return new Mob(id, "Bloodfiend", OptionalInt.empty(), OptionalLong.of(health), OptionalLong.empty(),
                true, Optional.of(own ? "Me" : "Other"), own, List.of("Bloodfiend III " + health + "❤"),
                feet, Optional.of(Box.around(feet, 4, 3)));
    }

    @Test
    void onlyLivingOwnBossGetsReminderOnNearSide() {
        Mob[] bosses = {boss(2, false, 10), boss(3, true, 0), boss(8, true, 10)};
        read(0, bosses);
        var labels = read(1000, bosses).labels();
        assertEquals(1, labels.size());
        assertEquals(new Vec3(0, 64.3, 5.6), labels.getFirst().position());
        assertFalse(labels.getFirst().throughWalls());
        assertFalse(labels.getFirst().showDistance());
    }

    @Test
    void stickyUntilTwoSecondsUnseenEvenAfterLastThrow() {
        var plain = mob(3, "Yeti", " 10❤");
        var star = mob(3, "Yeti", " 10❤ ✯");
        assertFalse(read(0, plain).nearest().orElseThrow());
        assertEquals(List.of("Yeti"), read(200, star).applied());
        assertEquals("✯", read(400, plain).labels().getFirst().text());
        assertTrue(read(600, star).applied().isEmpty());
        var last = book.read(List.of(plain, mob(4, "Thunder", " 10❤ ✯")), player, 0, false, options, 800);
        assertEquals(1, last.labels().size());
        assertTrue(last.nearest().orElseThrow());
        read(2799);
        assertTrue(book.hasTagged());
        read(2800);
        assertFalse(book.hasTagged());
        assertFalse(read(3000, plain).nearest().orElseThrow());
    }

    @Test
    void holdingExpandsTagsAndLastThrowKeepsExistingOnesOnly() {
        var zombie = mob(2, "Zombie", " 10❤ ✯");
        assertTrue(read(0, zombie).labels().isEmpty());
        var held = book.read(List.of(zombie), player, 1, true, options, 200);
        assertEquals(1, held.labels().size());
        assertTrue(held.nearest().isEmpty());
        assertTrue(held.applied().isEmpty());
        assertTrue(read(400, zombie).labels().isEmpty());
        assertEquals(1, book.read(List.of(zombie), player, 0, false, options, 600).labels().size());
    }

    @Test
    void rangeLimitAndNoDistantRuleData() {
        var crowd = IntStream.rangeClosed(1, 25).mapToObj(i -> mob(i, "Thunder", " 10❤ ✯")).toArray(Mob[]::new);
        var labels = read(0, crowd).labels();
        assertEquals(12, labels.size());
        assertEquals(12, labels.getLast().position().x());
        assertTrue(labels.stream().noneMatch(label -> label.throughWalls() || label.showDistance()));
        var far = read(200, crowd[23], crowd[24]);
        assertEquals(1, far.labels().size());
        assertTrue(far.nearest().isEmpty());
        read(400, mob(15, "Yeti", " 10❤"));
        assertTrue(read(600, mob(15, "Yeti", " 10❤ ✯")).applied().isEmpty());
    }
}
