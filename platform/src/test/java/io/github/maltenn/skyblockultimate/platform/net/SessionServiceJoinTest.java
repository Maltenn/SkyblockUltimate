package io.github.maltenn.skyblockultimate.platform.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.User;
import org.junit.jupiter.api.Test;

class SessionServiceJoinTest {
    private static final String NONCE = "0".repeat(40);
    /** The same example as in {@code tools/backend/test/auth.test.js}. */
    private static final String SERVER_ID = "2b7a4ea38fe1b4b9fa6a269b702c1beb7887e38c";

    @Test
    void mojangGetsTheHashTheBackendExpectsAndNeverTheNonce() throws Exception {
        List<String> joined = new ArrayList<>();
        var user = new User("Tester", FakeBackend.PLAYER, "token", Optional.empty(), Optional.empty());
        new SessionServiceJoin(() -> user, (id, token, server) -> joined.add(server))
                .join(new MojangJoin.Account("Tester", FakeBackend.PLAYER), NONCE);
        assertEquals(List.of(SERVER_ID), joined);
    }
}
