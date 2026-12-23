package io.github.maltenn.skyblockultimate.platform.net;

import com.mojang.authlib.exceptions.AuthenticationException;
import io.github.maltenn.skyblockultimate.platform.net.BackendException.Kind;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.User;

/**
 * The only code of ours that touches the player's Minecraft access token: read from the game and handed to
 * the game's own session service in one call, never kept. What that service reports is dropped, since its
 * messages are not ours to trust with the token.
 */
final class SessionServiceJoin implements MojangJoin {
    /** The game's {@code sessionService().joinServer}. */
    @FunctionalInterface
    interface JoinServer {
        void join(UUID profile, String accessToken, String serverId) throws AuthenticationException;
    }

    /** Also in {@code tools/backend/src/auth.js}: change both together. */
    private static final String PREFIX = "skyblockultimate-auth:";

    private final Supplier<User> user;
    private final JoinServer service;

    SessionServiceJoin(Supplier<User> user, JoinServer service) {
        this.user = user;
        this.service = service;
    }

    @Override
    public Account account() {
        User now = user.get();
        return new Account(now.getName(), now.getProfileId());
    }

    /**
     * What Mojang gets to see: a hash only our sign-in produces. A Minecraft login uses the same 40 hex characters, so
     * passing the nonce on as it is would let a hijacked backend hand out the id of a login elsewhere and use the join.
     */
    static String serverId(String nonce) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-1").digest((PREFIX + nonce).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // Every Java has SHA-1.
        }
    }

    @Override
    public void join(Account account, String nonce) throws BackendException {
        try {
            User now = user.get();
            if (now.getProfileId().equals(account.id())) {
                service.join(now.getProfileId(), now.getAccessToken(), serverId(nonce));
                return;
            }
        } catch (AuthenticationException | RuntimeException | LinkageError e) {
            // Falls through without the reason: it could quote the request.
        }
        throw new BackendException(Kind.SIGN_IN);
    }
}
