package io.github.maltenn.skyblockultimate.platform.ui;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerData.ServerPackStatus;
import net.minecraft.client.multiplayer.ServerList;

/**
 * The title screen's Hypixel button keeps the answer about the server's resource pack from one login to the next.
 * Nothing connects: the answer is given the way Minecraft's own question gives it.
 */
public final class HypixelJoinGameTest {
    private HypixelJoinGameTest() {
    }

    public static void run(ClientGameTestContext context, BiConsumer<String, Boolean> check) {
        Path file = context.computeOnClient(client -> client.gameDirectory.toPath().resolve("servers.dat"));
        byte[] before = bytes(file);
        try {
            delete(file);
            check.accept("a first join by the Hypixel button asks about the pack",
                    status(context) == ServerPackStatus.PROMPT);
            check.accept("the Hypixel button adds nothing to the server list", context.computeOnClient(client -> list(client).size() == 0));
            answer(context, ServerPackStatus.ENABLED);
            check.accept("a Yes to the pack holds for the next login", status(context) == ServerPackStatus.ENABLED);
            answer(context, ServerPackStatus.DISABLED);
            check.accept("a No in an entry nobody can see is asked again", status(context) == ServerPackStatus.PROMPT);

            // What Direct Connection leaves behind.
            delete(file);
            context.runOnClient(client -> {
                var direct = new ServerData("Minecraft Server", HypixelJoin.ADDRESS, ServerData.Type.OTHER);
                direct.setResourcePackStatus(ServerPackStatus.ENABLED);
                var list = new ServerList(client);
                list.add(direct, true);
                list.save();
            });
            check.accept("a Yes given through Direct Connection counts too", status(context) == ServerPackStatus.ENABLED);

            context.runOnClient(client -> {
                var own = new ServerData("My Hypixel", "play.hypixel.net", ServerData.Type.OTHER);
                own.setResourcePackStatus(ServerPackStatus.DISABLED);
                var list = list(client);
                list.add(own, false);
                list.save();
            });
            check.accept("the player's own entry wins, with its No", context.computeOnClient(client -> {
                var server = HypixelJoin.server(client);
                return server.name.equals("My Hypixel") && server.getResourcePackStatus() == ServerPackStatus.DISABLED;
            }));
        } finally {
            delete(file);
            if (before != null) {
                write(file, before);
            }
        }
    }

    private static ServerPackStatus status(ClientGameTestContext context) {
        return context.computeOnClient(client -> HypixelJoin.server(client).getResourcePackStatus());
    }

    /** As the question's buttons do: into the entry joined with, then {@code saveSingleServer} in the background. */
    private static void answer(ClientGameTestContext context, ServerPackStatus status) {
        context.runOnClient(client -> {
            var server = HypixelJoin.server(client);
            server.setResourcePackStatus(status);
            ServerList.saveSingleServer(server);
        });
        context.waitFor(client -> {
            var saved = list(client).get(HypixelJoin.ADDRESS);
            return saved != null && saved.getResourcePackStatus() == status;
        });
    }

    private static ServerList list(Minecraft client) {
        var list = new ServerList(client);
        list.load();
        return list;
    }

    private static byte[] bytes(Path file) {
        try {
            return Files.exists(file) ? Files.readAllBytes(file) : null;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void write(Path file, byte[] bytes) {
        try {
            Files.write(file, bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
