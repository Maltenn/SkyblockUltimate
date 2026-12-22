package io.github.maltenn.skyblockultimate.core.track;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import org.junit.jupiter.api.Test;

class ProfilesTest {
    @Test void fallbackAndPublishedKey() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var values = new ValueRegistry(thread);
        assertTrue(Profiles.key(values).isEmpty());
        values.publish(SkyblockValues.PROFILE).set("Apple");
        assertEquals("Apple", Profiles.key(values).orElseThrow());
        values.publish(SkyblockValues.ALPHA).set(true);
        assertEquals("alpha-Apple", Profiles.key(values).orElseThrow());
        values.publish(SkyblockValues.PROFILE_ID).set("alpha-A");
        assertEquals("alpha-A", Profiles.key(values).orElseThrow());
        assertTrue(Profiles.alpha("alpha-A"));
        assertFalse(Profiles.alpha("A"));
        assertEquals("A", Profiles.uuid("alpha-A"));
        assertEquals("A", Profiles.uuid("A"));
    }
}
