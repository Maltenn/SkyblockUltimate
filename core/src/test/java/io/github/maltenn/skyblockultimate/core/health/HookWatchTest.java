package io.github.maltenn.skyblockultimate.core.health;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HookWatchTest {
    @Test
    void pollsFastUntilTheHookProvesItselfThenOnlyAsASafetyCheck() {
        HookWatch hook = new HookWatch("sidebar");
        assertEquals(HookWatch.Status.UNPROVEN, hook.status());
        assertTrue(hook.pollDue(10));
        assertFalse(hook.pollDue(11));

        hook.fired();
        assertEquals(HookWatch.Status.WORKING, hook.status());
        assertFalse(hook.pollDue(10));
        assertTrue(hook.pollDue(100));
    }

    @Test
    void aMissingHookKeepsPollingEvenIfSomethingClaimsItFired() {
        HookWatch hook = new HookWatch("tab list");
        hook.applied(false);
        hook.fired();
        assertEquals(HookWatch.Status.MISSING, hook.status());
        assertTrue(hook.pollDue(20));
        assertEquals("tab list MISSING (polling)", hook.toString());
    }
}
