package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.domain.fact.FactQueue;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import net.hypixel.modapi.error.BuiltinErrorReason;
import net.hypixel.modapi.packet.impl.clientbound.ClientboundPartyInfoPacket;
import net.minecraft.client.Minecraft;
import net.hypixel.data.type.ServerType;
import net.hypixel.modapi.HypixelModAPI;
import net.hypixel.modapi.packet.impl.clientbound.ClientboundHelloPacket;
import net.hypixel.modapi.packet.impl.clientbound.event.ClientboundLocationPacket;

/**
 * Incoming messages from the official Hypixel Mod API (docs/architecture.md section 10.6).
 * We use the official Fabric implementation that the player installs, never our own, and ask only
 * for the location event.
 *
 * <p>Handlers may run on the network thread, so they only copy the packet into a fact and queue it.
 */
public final class HypixelModApiCapture {
    private HypixelModApiCapture() {
    }

    public static void register(FactQueue queue, PartyClient party) {
        HypixelModAPI api = HypixelModAPI.getInstance();
        api.subscribeToEventPacket(ClientboundLocationPacket.class);
        api.createHandler(ClientboundHelloPacket.class,
                packet -> queue.offer(new Facts.HypixelHello(packet.getEnvironment().name())));
        api.createHandler(ClientboundPartyInfoPacket.class, packet -> {
            var self = Minecraft.getInstance().getUser().getProfileId();
            queue.offer(new Facts.PartyInfo(packet.isInParty(), packet.getMemberMap().values().stream()
                    .map(m -> new Facts.PartyInfo.Member(m.getUuid().toString(), switch (m.getRole()) {
                        case LEADER -> "LEADER";
                        case MOD -> "MODERATOR";
                        case MEMBER -> "MEMBER";
                    }, m.getUuid().equals(self))).toList()));
        }).onError(reason -> Minecraft.getInstance().execute(() ->
                party.error(reason instanceof BuiltinErrorReason builtin ? builtin.name() : "UNKNOWN")));
        api.createHandler(ClientboundLocationPacket.class, packet -> queue.offer(new Facts.Location(
                packet.getServerName(),
                packet.getServerType().map(ServerType::name).orElse(null),
                packet.getLobbyName().orElse(null),
                packet.getMode().orElse(null),
                packet.getMap().orElse(null))));
    }
}
