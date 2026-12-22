package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ProfileCommandTest {
    @Test void acceptsOnlyOneSelection() {
        assertTrue(ProfileCommand.run(" LIST ").list());
        assertEquals("alpha-Apple", ProfileCommand.run(" alpha-Apple ").profile());
        assertEquals("", ProfileCommand.run("").profile());
        assertFalse(ProfileCommand.run("Apple Banana").error().isEmpty());
    }
}
