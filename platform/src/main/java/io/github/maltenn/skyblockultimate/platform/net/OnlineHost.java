package io.github.maltenn.skyblockultimate.platform.net;

import java.nio.file.Path;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

/** Connects {@link BackendClient} to the game: the account, the players in view and the client tick. */
public final class OnlineHost {
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private final BackendClient backend;

    public OnlineHost(String version, Consumer<String> log) {
        backend = new BackendClient(BackendAddress.current(),
                address -> new BackendHttp(address, "SkyblockUltimate/" + version, TIMEOUT),
                new SessionServiceJoin(() -> Minecraft.getInstance().getUser(), (profile, accessToken, serverId) ->
                        Minecraft.getInstance().services().sessionService().joinServer(profile, accessToken, serverId)),
                InstantSource.system(), log);
    }

    public BackendClient backend() {
        return backend;
    }

    public PrivacyDesk privacy(Path folder, Consumer<String> say, Runnable switchOff) {
        return new PrivacyDesk(backend, folder, InstantSource.system(), say, switchOff);
    }

    public void tick(Minecraft client, boolean onSkyblock) {
        backend.tick(onSkyblock, () -> inView(client));
    }

    public void shutdown() {
        backend.shutdown();
    }

    public String status() {
        return backend.status();
    }

    /** Real accounts the player can see: no invisible players, and no NPCs, which carry version 2 ids. */
    private static List<UUID> inView(Minecraft client) {
        var out = new ArrayList<UUID>();
        if (client.level != null) {
            for (var player : client.level.players()) {
                if (player.getUUID().version() == 4 && !player.isInvisible()) {
                    out.add(player.getUUID());
                }
            }
        }
        return out;
    }
}
