package io.github.maltenn.skyblockultimate.platform.net;

import com.mojang.authlib.exceptions.AuthenticationException;
import io.github.maltenn.skyblockultimate.platform.net.BackendException.Kind;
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

    @Override
    public void join(Account account, String nonce) throws BackendException {
        try {
            User now = user.get();
            if (now.getProfileId().equals(account.id())) {
                service.join(now.getProfileId(), now.getAccessToken(), nonce);
                return;
            }
        } catch (AuthenticationException | RuntimeException | LinkageError e) {
            // Falls through without the reason: it could quote the request.
        }
        throw new BackendException(Kind.SIGN_IN);
    }
}
