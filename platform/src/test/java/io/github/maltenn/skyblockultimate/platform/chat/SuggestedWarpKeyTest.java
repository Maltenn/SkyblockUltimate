package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class SuggestedWarpKeyTest {
    @Test
    void sendsOneKnownWarpAndNothingElse() {
        assertEquals(Optional.of("warp basecamp"), SuggestedWarpKey.command("basecamp"));
        assertEquals(Optional.empty(), SuggestedWarpKey.command("nowhere at all"));
        assertEquals(Optional.empty(), SuggestedWarpKey.command(""));
    }
}
