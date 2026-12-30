package io.github.maltenn.skyblockultimate.platform.net;

import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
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
    private final PartyLink parties;
    private PrivacyDesk desk;
    private Runnable agree = () -> { };

    public OnlineHost(String version, Consumer<String> log) {
        backend = new BackendClient(BackendAddress.current(),
                address -> new BackendHttp(address, "SkyblockUltimate/" + version, TIMEOUT),
                new SessionServiceJoin(() -> Minecraft.getInstance().getUser(), (profile, accessToken, serverId) ->
                        Minecraft.getInstance().services().sessionService().joinServer(profile, accessToken, serverId)),
                InstantSource.system(), log);
        parties = new PartyLink(backend, InstantSource.system(), () -> agree.run());
    }

    public PartyLink parties() {
        return parties;
    }

    public BackendClient backend() {
        return backend;
    }

    public PrivacyDesk privacy(Path folder, Consumer<String> say, SettingsStore settings, Runnable switchOff,
            Runnable refresh) {
        agree = () -> backend.place().ifPresent(place -> {
            OnlineFeatures.agree(settings, place);
            refresh.run();
        });
        OnlineFeatures.endHoldWhenOff(settings);
        desk = new PrivacyDesk(backend, folder, InstantSource.system(), say,
                place -> settings.set(OnlineFeatures.AGREED, place), switchOff);
        return desk;
    }

    public void tick(Minecraft client, boolean onSkyblock) {
        if (desk != null && onSkyblock && client.player != null) {
            desk.remind();
        }
        backend.tick(onSkyblock, () -> inView(client));
        parties.tick();
    }

    public void shutdown() {
        backend.shutdown();
    }

    public String status() {
        return backend.status();
    }

    /** Real accounts the player can see: no invisible players, and no NPCs, which carry version 2 ids. */
    static List<UUID> inView(Minecraft client) {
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
