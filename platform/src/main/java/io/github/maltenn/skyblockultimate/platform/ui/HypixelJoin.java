package io.github.maltenn.skyblockultimate.platform.ui;

import java.net.UnknownHostException;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.server.network.EventLoopGroupHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The title screen's instant join (Marc, round 14): connects to Hypixel exactly as choosing it in
 * the server list does, with the player's own entry when they have one (so their resource pack
 * choice counts), and shows the ping the server list would show.
 */
final class HypixelJoin {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    static final String ADDRESS = "mc.hypixel.net";
    /** One status request a minute at most, however often the title screen opens. */
    private static final long PING_EVERY_NANOS = 60_000_000_000L;

    private static final ServerStatusPinger PINGER = new ServerStatusPinger();
    private static final AtomicBoolean ASKING = new AtomicBoolean();
    private static long askedAt;
    private static boolean asked;
    private static volatile long ping = -1;

    private HypixelJoin() {
    }

    static void join(Screen from) {
        Minecraft client = Minecraft.getInstance();
        ServerData server = server(client);
        ConnectScreen.startConnecting(from, client, ServerAddress.parseString(server.ip), server, false, null);
    }

    /**
     * The entry to join with. Minecraft writes the answer to "use the server's resource pack?" only into an entry
     * that is already saved, so without one it asks at every login: we keep a hidden one, as Direct Connection does.
     */
    static ServerData server(Minecraft client) {
        ServerList saved = new ServerList(client);
        saved.load();
        for (int i = 0; i < saved.size(); i++) {
            if (isHypixel(saved.get(i).ip)) {
                return saved.get(i);
            }
        }
        // size() and get(int) leave the hidden entries out, get(String) finds them.
        ServerData server = saved.get(ADDRESS);
        if (server == null) {
            server = new ServerData("Hypixel", ADDRESS, ServerData.Type.OTHER);
            saved.add(server, true);
            saved.save();
        } else if (server.getResourcePackStatus() == ServerData.ServerPackStatus.DISABLED) {
            // No screen lists a hidden entry, so a No could never be taken back: ask again.
            server.setResourcePackStatus(ServerData.ServerPackStatus.PROMPT);
        }
        return server;
    }

    /** Whether an address is Hypixel's own, not one that only contains its name. */
    static boolean isHypixel(String address) {
        String host = address.strip().toLowerCase(Locale.ROOT);
        int port = host.lastIndexOf(':');
        if (port >= 0) {
            host = host.substring(0, port);
        }
        if (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        return host.equals("hypixel.net") || host.endsWith(".hypixel.net");
    }

    /** The last ping in milliseconds, if Hypixel answered. */
    static OptionalLong ping() {
        return ping < 0 ? OptionalLong.empty() : OptionalLong.of(ping);
    }

    /** Asks for the ping in the background, as the server list does. */
    static void ask() {
        long now = System.nanoTime();
        if (asked && now - askedAt < PING_EVERY_NANOS || !ASKING.compareAndSet(false, true)) {
            return;
        }
        asked = true;
        askedAt = now;
        boolean nativeTransport = Minecraft.getInstance().options.useNativeTransport();
        Thread.ofVirtual().name("sbu-hypixel-ping").start(() -> {
            ServerData data = new ServerData("Hypixel", ADDRESS, ServerData.Type.OTHER);
            try {
                PINGER.pingServer(data, () -> { }, () -> ping = data.ping, EventLoopGroupHolder.remote(nativeTransport));
            } catch (UnknownHostException | RuntimeException e) {
                LOG.debug("Skyblock Ultimate: no ping from Hypixel", e);
            } finally {
                ASKING.set(false);
            }
        });
    }

    static void tick() {
        PINGER.tick();
    }

    static void close() {
        PINGER.removeAll();
    }
}
