package io.github.maltenn.skyblockultimate.platform;

import com.mojang.authlib.GameProfile;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.dungeons.DungeonRooms;
import io.github.maltenn.skyblockultimate.features.dungeons.RoomFrame;
import io.github.maltenn.skyblockultimate.features.dungeons.RoomInfo;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/** Dungeon people and the Quiz as the client really draws them: wrong Livids, teammates and the answer. */
final class DungeonSightGameTest {
    private static final String STATUE = "[STATUE] Oruo the Omniscient: ";
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final List<Entity> made = new ArrayList<>();
    private final List<UUID> listed = new ArrayList<>();

    DungeonSightGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        float[] look = context.computeOnClient(c -> new float[] {c.player.getXRot(), c.player.getYRot()});
        WorldShapeRenderer.drawAnywhere = true;
        world.getServer().runCommand("time set 4000");
        context.runOnClient(c -> {
            c.player.setXRot(5);
            c.player.setYRot(0);
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
            sidebar("[M] Ash 24,180❤", "[T] Bay 31,000❤");
            tab();
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
        try {
            teammates();
            livid();
            quiz();
        } finally {
            WorldShapeRenderer.drawAnywhere = anywhere;
            clear();
            context.runOnClient(c -> {
                c.player.setXRot(look[0]);
                c.player.setYRot(look[1]);
                mod.session().accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of()));
                mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
                mod.session().accept(previous.orElse(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
                mod.kernel().features().refresh();
            });
            context.waitTicks(10);
        }
    }

    private void sidebar(String... team) {
        mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Stream.concat(
                Stream.of("The Catacombs (F5)", "Time Elapsed: 5m 12s"), Stream.of(team)).map(GameText::of).toList()));
    }

    private void tab() {
        mod.session().accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Stream.of("Dungeon Info", "Party (3)",
                "[312] [MVP+] Ash ♲ (Mage XLII)", "[VIP] Bay (Tank XL)", "Player0 (Healer XXX)", "",
                "Dungeon: Catacombs", "Opened Rooms: 3", "", "Puzzles: (1)", " Quiz: [✦]").map(GameText::of).toList()));
    }

    /** Places someone in front of the player, {@code left} blocks to the side. */
    private int add(int id, UUID uuid, String name, double ahead, double left, boolean online) {
        context.runOnClient(c -> {
            var at = c.player.position();
            var player = new RemotePlayer(c.level, new GameProfile(uuid, name));
            player.setId(id);
            player.snapTo(at.x + left, at.y, at.z + ahead, 180, 0);
            player.setOldPosAndRot();
            c.level.addEntity(player);
            made.add(player);
            if (!online) return;
            entries(c).put(uuid, new PlayerInfo(player.getGameProfile(), false));
            listed.add(uuid);
        });
        return id;
    }

    @SuppressWarnings("unchecked")
    private static Map<UUID, PlayerInfo> entries(Minecraft client) {
        try {
            var field = client.getConnection().getClass().getDeclaredField("playerInfoMap");
            field.setAccessible(true);
            return (Map<UUID, PlayerInfo>) field.get(client.getConnection());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("no player list", e);
        }
    }

    private void clear() {
        context.runOnClient(c -> {
            made.forEach(e -> c.level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED));
            listed.forEach(entries(c)::remove);
            made.clear();
            listed.clear();
        });
        context.waitTicks(5);
    }

    private void teammates() {
        add(1_200_001, new UUID(0x4000L, 11), "Ash", 7, 1.5, true);
        add(1_200_002, new UUID(0x4000L, 12), "Bay", 9, -3, true);
        add(1_200_003, new UUID(0x4000L, 13), "Stranger", 6, 4, true);
        // A wall in front of Bay.
        var base = context.computeOnClient(c -> c.player.blockPosition());
        String wall = "fill " + (base.getX() - 5) + " " + base.getY() + " " + (base.getZ() + 6) + " "
                + (base.getX() - 2) + " " + (base.getY() + 3) + " " + (base.getZ() + 6) + " minecraft:";
        world.getServer().runCommand(wall + "stone_bricks");
        context.waitTicks(30);
        check.accept("only the two teammates are outlined " + shapes(), shapes() == 2);
        String seen = context.computeOnClient(c -> String.valueOf(
                mod.kernel().services().get(Values.class).get(io.github.maltenn.skyblockultimate.api.Id.of("dungeon.team_in_sight"))));
        check.accept("the teammate behind the wall has no distance " + seen, seen.contains("{Ash=7}"));
        context.runOnClient(c -> mod.hud().runtime().wake());
        context.waitTicks(10);
        SbuClientGameTest.frameShot(context, "sbu-dungeon-teammates");
        world.getServer().runCommand(wall + "air");
        context.waitTicks(20);
        SbuClientGameTest.frameShot(context, "sbu-dungeon-teammates-open");
        clear();
    }

    private int shapes() {
        return context.computeOnClient(c -> mod.services().worldShapes().shapes().size());
    }

    private void livid() {
        context.runOnClient(c -> sidebar());
        // Only the ceiling of Livid's own room is believed, so stand below it.
        var home = context.computeOnClient(c -> c.player.position());
        String move = "execute as @a at @s run tp @s ";
        world.getServer().runCommand(move + "5.5 ~ 39.5 0 5");
        context.waitTicks(40);
        chat("[BOSS] Livid: Welcome, you've arrived right on time. I am Livid, the Master of Shadows.");
        add(1_200_011, new UUID(0x2000L, 21), "Hockey Livid", 7, 3, false);
        add(1_200_012, new UUID(0x2000L, 22), "Scream Livid", 7, 1, false);
        add(1_200_013, new UUID(0x2000L, 23), "Arcade Livid", 7, -1, false);
        add(1_200_014, new UUID(0x4000L, 11), "Ash", 7, -3, true);
        context.waitTicks(20);
        SbuClientGameTest.frameShot(context, "sbu-livid-before");
        check.accept("before the ceiling speaks everyone is drawn", drawn().equals(List.of(true, true, true, true)));
        String set = "setblock 6 109 43 minecraft:";
        world.getServer().runCommand(set + "blue_wool");
        context.waitTicks(20);
        check.accept("only the real Livid and the party member stay " + drawn(),
                drawn().equals(List.of(false, true, false, true)));
        SbuClientGameTest.frameShot(context, "sbu-livid-after");
        chat("[BOSS] Scream Livid: Impossible! How did you figure out which one I was?!");
        context.waitTicks(10);
        check.accept("they are back after the kill", !drawn().contains(false));
        world.getServer().runCommand(set + "air");
        clear();
        world.getServer().runCommand(move + home.x + " ~ " + home.z + " 0 5");
        context.waitTicks(40);
    }

    private List<Boolean> drawn() {
        return context.computeOnClient(c -> made.stream().map(RenderLimitHook::mayRender).toList());
    }

    private void chat(String line) {
        send(Component.literal(line));
    }

    private void send(Component line) {
        world.getServer().runOnServer(s -> s.getPlayerList().getPlayers().getFirst().sendSystemMessage(line));
        context.waitTicks(2);
    }

    private void quiz() {
        var rooms = Setting.toggle("dungeons.rooms.enabled", true);
        var info = new AtomicReference<Subscription>();
        var base = context.computeOnClient(c -> {
            mod.kernel().settings().set(rooms, false);
            mod.kernel().features().refresh();
            var publisher = mod.kernel().services().get(Values.class).publish(DungeonRooms.INFO);
            info.set(publisher);
            BlockPos p = c.player.blockPosition();
            // The post with the middle answer stands five blocks ahead.
            publisher.set(new RoomInfo("Quiz", "puzzle", "1x1", Set.of(0),
                    new RoomFrame(p.getX() - 15, p.getY() + 20, p.getZ() - 4, 0)));
            return p;
        });
        // The room's floor height is fixed in the world, so the camera goes up to it.
        world.getServer().runCommand("fill " + (base.getX() - 7) + " 68 " + (base.getZ() - 1) + " " + (base.getX() + 7)
                + " 68 " + (base.getZ() + 8) + " minecraft:stone_bricks");
        for (int[] post : new int[][] {{5, 2}, {0, 5}, {-5, 2}}) {
            String at = (base.getX() + post[0]) + " %d " + (base.getZ() + post[1]);
            world.getServer().runCommand("fill " + at.formatted(69) + " " + at.formatted(70) + " minecraft:polished_andesite");
            world.getServer().runCommand("setblock " + (base.getX() + post[0]) + " 70 " + (base.getZ() + post[1] - 1)
                    + " minecraft:stone_button[facing=north]");
        }
        world.getServer().runCommand("tp @a " + (base.getX() + .5) + " 69 " + (base.getZ() + .5) + " 0 10");
        context.waitTicks(20);
        try {
            chat("       Which brother is on the Spider's Den?");
            for (String option : List.of("ⓐ Pat", "ⓑ Rick", "ⓒ Jamie")) {
                send(Component.literal("     ").append(Component.literal(option.substring(0, 2)).withStyle(s -> s.withColor(0xFFAA00)))
                        .append(Component.literal(option.substring(2)).withStyle(s -> s.withColor(0xFFFFFF)
                                .withClickEvent(new ClickEvent.RunCommand("/sbu status")))));
            }
            context.waitTicks(10);
            var lines = context.computeOnClient(c -> ((ChatStyle.View) c.gui.hud.getChat()).sbu$messages().stream()
                    .limit(6).map(m -> m.content()).toList());
            check.accept("a wrong option is red and can still be clicked", styled(lines, "Pat", 0xFF5555));
            check.accept("the answer is green and can still be clicked", styled(lines, "Rick", 0x55FF55));
            check.accept("the answer's post is marked", shapes() == 3);
            SbuClientGameTest.frameShot(context, "sbu-quiz-answer");
            chat(STATUE + "Ash answered Question #1 correctly!");
            context.waitTicks(5);
            check.accept("the mark goes with the question", shapes() == 0);
        } finally {
            world.getServer().runCommand("fill " + (base.getX() - 7) + " 68 " + (base.getZ() - 1) + " "
                    + (base.getX() + 7) + " 71 " + (base.getZ() + 8) + " minecraft:air");
            world.getServer().runCommand("tp @a " + (base.getX() + .5) + " " + base.getY() + " " + (base.getZ() + .5));
            context.runOnClient(c -> {
                info.get().close();
                mod.kernel().settings().set(rooms, true);
            });
            context.waitTicks(10);
        }
    }

    private static boolean styled(List<Component> lines, String text, int rgb) {
        for (var line : lines) {
            var found = line.<Boolean>visitUnbounded((style, run) -> run.equals(text)
                    ? java.util.Optional.of(style.getClickEvent() != null && style.getColor() != null
                            && style.getColor().getValue() == rgb) : java.util.Optional.empty(), net.minecraft.network.chat.Style.EMPTY);
            if (found.isPresent()) return found.get();
        }
        return false;
    }
}
