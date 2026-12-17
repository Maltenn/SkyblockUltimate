package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.features.mining.SkyMallBuff.Kind;
import org.junit.jupiter.api.Test;

class SkyMallDayTest {
    @Test
    void distinguishesMissingFromUnrecognizedAndKeepsPerkState() {
        var roll = new SkyMallDay(Kind.UNKNOWN, "15% | new effect", 23, false, false);
        assertEquals("unknown", SkyMallDay.EMPTY.state(23));
        assertEquals("unknown", roll.state(22));
        assertEquals("active", roll.state(23));
        assertEquals("stale", roll.state(24));
        var off = new SkyMallDay(Kind.POWDER, "More powder", 22, true, false);
        var locked = new SkyMallDay(Kind.UNKNOWN, "", -1, false, true);
        assertEquals("off", off.state(23));
        assertEquals("locked", locked.state(23));
        for (var reading : new SkyMallDay[]{roll, off, locked, SkyMallDay.EMPTY}) {
            assertEquals(reading, SkyMallDay.restore(reading.save()));
        }
    }

    @Test
    void discardsDamagedRecords() {
        for (String bad : new String[]{null, "", "1|speed", "x|speed|x|true|false",
                "2|junk|x|true|false", "1|speed||false|false", "1|speed|x|bad|false",
                "-2|speed|x|false|false", "4|speed|x|true|true"}) {
            assertEquals(SkyMallDay.EMPTY, SkyMallDay.restore(bad));
        }
    }
}
