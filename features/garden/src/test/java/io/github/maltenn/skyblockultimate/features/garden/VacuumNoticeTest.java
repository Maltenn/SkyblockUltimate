package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.Optional;
import java.util.OptionalLong;

class VacuumNoticeTest {
    private final VacuumNotice notice = new VacuumNotice(100);
    private final OptionalLong count = OptionalLong.of(40);

    @Test
    void waitsOnArrivalAndDoesNotRepeatAcrossUnknowns() {
        assertFalse(notice.check(count, PestBonus.INACTIVE, 40, 5099));
        assertTrue(notice.pending());
        assertTrue(notice.check(count, PestBonus.INACTIVE, 40, 5100));
        assertFalse(notice.pending());
        assertFalse(notice.check(count, PestBonus.UNKNOWN, 40, 6000));
        assertFalse(notice.check(OptionalLong.empty(), PestBonus.INACTIVE, 40, 7000));
        assertFalse(notice.check(count, PestBonus.INACTIVE, 40, 8000));
    }

    @Test
    void rearmedByActiveBonusOrCountBelowGoal() {
        assertFalse(notice.check(count, PestBonus.UNKNOWN, 40, 6000));
        assertTrue(notice.check(count, PestBonus.INACTIVE, 40, 7000));
        assertFalse(notice.check(count, PestBonus.read(Optional.of("+200 8s")), 40, 8000));
        assertTrue(notice.check(count, PestBonus.INACTIVE, 40, 16000));
        assertFalse(notice.check(OptionalLong.of(27), PestBonus.INACTIVE, 40, 17000));
        assertTrue(notice.check(OptionalLong.of(27), PestBonus.INACTIVE, 27, 17001));
    }
}
