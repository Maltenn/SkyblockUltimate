package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class AliasCommandTest {
    @Test void editing() {
        var row = AliasCommand.run("", "", "add ZZ /warp garden");
        assertEquals("warp garden", row.target());
        var off = AliasCommand.run(row.custom(), "", "off zz");
        assertEquals("zz", off.off());
        assertTrue(AliasCommand.run(row.custom(), off.off(), "list", "crypt"::equals).message()
                .contains("/crypt runs /warp crypt (not used here: server command)"));
        assertTrue(AliasCommand.run(row.custom(), off.off(), "").message().startsWith("Yours: /zz runs /warp garden (off)"));
        assertEquals("", AliasCommand.run(row.custom(), off.off(), "on zz").off());
        assertEquals("", AliasCommand.run(row.custom(), "", "remove zz").custom());
        assertNull(AliasCommand.run(row.custom(), off.off(), "reset").custom(), "asks first");
        var reset = AliasCommand.run(row.custom(), off.off(), "reset confirm");
        assertEquals("", reset.custom());
        assertEquals("", reset.off());
        assertEquals("v visit {text}", AliasCommand.run("", "", "add v visit {text}").custom());
        assertEquals("{number} enderchest {number}", AliasCommand.run("", "", "add /{number} enderchest {number}").custom());
        assertEquals("{number}", AliasCommand.run("", "", "off {number}").off());
        assertEquals("zz warp home", AliasCommand.run("damaged", "", "add zz warp home").custom());
    }

    @Test void invalidEdits() {
        for (String input : java.util.List.of("add sbu foo", "add X-Y foo", "add 2x foo", "add _x foo",
                "add " + "a".repeat(25) + " foo", "add aa " + "a".repeat(257), "add aa //test",
                "add aa a;b", "add aa {text}", "add aa visit {name}", "add aa x {text} {text}", "add {number} hub",
                "add {number} visit {text}", "add {text} visit {text}", "add aa a&&b", "add aa a\nb", "add aa §", "add aa", "remove crypt",
                "on unknown", "bad", "reset now")) {
            assertThrows(IllegalArgumentException.class, () -> AliasCommand.run("", "", input), input);
        }
    }

    @Test void limitStillAllowsUpdates() {
        String saved = "";
        for (int i = 0; i < 64; i++) saved = AliasCommand.run(saved, "", "add z" + i + " warp garden").custom();
        String full = saved;
        assertThrows(IllegalArgumentException.class, () -> AliasCommand.run(full, "", "add z64 warp home"));
        assertEquals(64, AliasBook.custom(AliasCommand.run(full, "", "add z0 warp home").custom()).size());
    }
}
