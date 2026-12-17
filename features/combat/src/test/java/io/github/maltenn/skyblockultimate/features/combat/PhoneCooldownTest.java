package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class PhoneCooldownTest {
    @Test
    void restartsOnAnotherCall() {
        var phone = new PhoneCooldown();
        var now = Instant.EPOCH;
        assertTrue(phone.secondsLeft(now).isEmpty());
        phone.called(now);
        assertEquals(20L, phone.secondsLeft(now).orElseThrow());
        assertEquals(1L, phone.secondsLeft(now.plusMillis(19999)).orElseThrow());
        assertEquals(0L, phone.secondsLeft(now.plusSeconds(20)).orElseThrow());
        phone.called(now.plusSeconds(22));
        assertEquals(12L, phone.secondsLeft(now.plusSeconds(30)).orElseThrow());
    }
}
