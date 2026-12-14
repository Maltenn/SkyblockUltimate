package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.domain.fact.FactQueue;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import net.hypixel.data.type.ServerType;
import net.hypixel.modapi.HypixelModAPI;
import net.hypixel.modapi.packet.impl.clientbound.ClientboundHelloPacket;
import net.hypixel.modapi.packet.impl.clientbound.event.ClientboundLocationPacket;

/**
 * The one place that talks to the official Hypixel Mod API (docs/architecture.md section 10.6).
 * We use the official Fabric implementation that the player installs, never our own, and ask only
 * for the location event.
 *
 * <p>Handlers may run on the network thread, so they only copy the packet into a fact and queue it.
 */
public final class HypixelModApiCapture {
    private HypixelModApiCapture() {
    }

    public static void register(FactQueue queue) {
        HypixelModAPI api = HypixelModAPI.getInstance();
        api.subscribeToEventPacket(ClientboundLocationPacket.class);
        api.createHandler(ClientboundHelloPacket.class,
                packet -> queue.offer(new Facts.HypixelHello(packet.getEnvironment().name())));
        api.createHandler(ClientboundLocationPacket.class, packet -> queue.offer(new Facts.Location(
                packet.getServerName(),
                packet.getServerType().map(ServerType::name).orElse(null),
                packet.getLobbyName().orElse(null),
                packet.getMode().orElse(null),
                packet.getMap().orElse(null))));
    }
}
