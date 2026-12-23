package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.party.PartyRequestGate;
import java.time.InstantSource;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.hypixel.modapi.HypixelModAPI;
import net.hypixel.modapi.packet.impl.serverbound.ServerboundPartyInfoPacket;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;

/** Connection-scoped gate and client-thread player lookups. */
public final class PartyClient implements Party {
    private final PartyRequestGate gate = new PartyRequestGate(InstantSource.system());
    private final BooleanSupplier hypixel;
    private final Logger log;
    private boolean awaiting;

    public PartyClient(BooleanSupplier hypixel, Logger log) {
        this.hypixel = hypixel;
        this.log = log;
    }

    @Override public boolean available() {
        return hypixel.getAsBoolean() && gate.available();
    }

    @Override public boolean refresh() {
        return available() && gate.request();
    }

    public void reset() {
        awaiting = false;
        gate.reset();
    }

    public void answered() {
        awaiting = false;
        gate.answered();
    }

    void error(String reason) {
        // A refusal of some other mod's request must not start our own request cycle.
        if (awaiting || !reason.equals("RATE_LIMITED")) gate.error(reason);
        awaiting = false;
    }

    public void tick() {
        if (!available() || !gate.due()) return;
        try {
            awaiting = true;
            if (HypixelModAPI.getInstance().sendPacket(new ServerboundPartyInfoPacket())) {
                gate.sent();
                return;
            }
            log.warn("Party request refused locally, disabling requests for this connection");
        } catch (RuntimeException e) {
            log.warn("Party request failed, disabling requests for this connection", e);
        }
        error("DISABLED");
    }

    @Override public Optional<String> localId() {
        return Optional.of(Minecraft.getInstance().getUser().getProfileId().toString());
    }

    @Override public Optional<String> localName() {
        var player = Minecraft.getInstance().player;
        return player == null ? Optional.empty() : Optional.of(player.getGameProfile().name());
    }

    @Override public Optional<String> name(String uuid) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return Optional.empty();
        var info = connection.getPlayerInfo(UUID.fromString(uuid));
        return info == null ? Optional.empty() : Optional.of(info.getProfile().name());
    }

    @Override public Optional<String> uuid(String name) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return Optional.empty();
        return connection.getListedOnlinePlayers().stream()
                .filter(info -> info.getProfile().name().equalsIgnoreCase(name))
                .map(info -> info.getProfile().id().toString()).findFirst();
    }

    @Override public Optional<Vec3> position(String uuid) {
        var client = Minecraft.getInstance();
        if (client.level == null) return Optional.empty();
        var player = client.level.getPlayerByUUID(UUID.fromString(uuid));
        if (player == null || player == client.player || player.isInvisible()) return Optional.empty();
        return Optional.of(new Vec3(player.getX(), player.getY(), player.getZ()));
    }
}
