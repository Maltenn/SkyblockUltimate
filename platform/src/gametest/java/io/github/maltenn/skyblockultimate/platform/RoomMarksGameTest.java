package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.dungeons.DungeonRooms;
import io.github.maltenn.skyblockultimate.features.dungeons.RoomFrame;
import io.github.maltenn.skyblockultimate.features.dungeons.RoomInfo;
import io.github.maltenn.skyblockultimate.features.dungeons.RoomMarks;
import io.github.maltenn.skyblockultimate.platform.ui.ListScreen;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Room marks as drawn in a room, the Etherwarp spots while sneaking, and {@code /sbu room edit}. */
final class RoomMarksGameTest {
    private static final String BOOK = "Andesite|chest|13|-10|18|0|own|Behind the wall|Route|||;"
            + "Andesite|mark|16|-11|18|0|own|Look here|Route|FF5555|box|normal;"
            + "Andesite|mark|18|-11|18|0|own|Small|Mine|FFFF55|edges|small;"
            + "Andesite|mark|12|-11|21|0|own|Flat|Mine|55FF55|flat|large;"
            + "Andesite|etherwarp|19|-9|24|0|own|Ledge|Route|||;Andesite|etherwarp|12|-7|28|0|own|Wall|Route|||;"
            + "Andesite|chest|3|-11|3|4|learned|;Andesite|bat|5|-9|3|2|learned|;pack|Route|use";
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    RoomMarksGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        var back = context.computeOnClient(c -> c.player.position());
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        WorldShapeRenderer.drawAnywhere = true;
        var info = new AtomicReference<Subscription>();
        var rooms = Setting.toggle("dungeons.rooms.enabled", true);
        world.getServer().runCommand("time set 4000");
        world.getServer().runCommand("forceload add -200 -200 -160 -160");
        world.getServer().runCommand("fill -199 149 -199 -170 149 -170 stone_bricks");
        world.getServer().runCommand("fill -190 150 -172 -180 153 -171 stone_bricks");
        world.getServer().runCommand("setblock -187 150 -182 chest");
        world.getServer().runCommand("fill -181 150 -176 -180 151 -175 polished_andesite");
        world.getServer().runCommand("tp @a -184.5 150 -189.5 0 10");
        context.waitTicks(30);
        try {
            context.runOnClient(c -> {
                var settings = mod.kernel().settings();
                settings.set(rooms, false);
                settings.set(RoomMarks.BUILT_IN, false); // only the marks below are counted
                settings.set(RoomMarks.ROUTE, false);
                settings.set(RoomMarks.BUILT_IN, false);
                settings.set(RoomMarks.SAVED, BOOK);
                mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
                mod.session().accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
                mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                        List.of(GameText.of("The Catacombs (F5)"), GameText.of("Time Elapsed: 1m 12s"))));
                mod.kernel().features().refresh();
                var room = mod.kernel().services().get(Values.class).publish(DungeonRooms.INFO);
                info.set(room);
                room.set(new RoomInfo("Andesite", "normal", "1x1", Set.of(0), new RoomFrame(-200, 160, -200, 0)));
            });
            context.waitTicks(15);
            check.accept("room marks draw their own looks "
                    + context.computeOnClient(c -> marks().toString()), outlines() == 8);
            SbuClientGameTest.frameShot(context, "sbu-room-marks");
            way();
            hand(true);
            context.getInput().holdKey(options -> options.keyShift);
            context.waitTicks(15);
            check.accept("sneaking with Etherwarp makes the warp spots stand out", context.computeOnClient(c ->
                    mod.services().worldShapes().shapes().stream().anyMatch(s -> s instanceof Shape.Label l
                            && l.text().equals("Ledge") && l.showDistance())));
            SbuClientGameTest.frameShot(context, "sbu-room-marks-warp");
            context.getInput().releaseKey(options -> options.keyShift);
            hand(false);
            context.runOnClient(c -> c.getConnection().sendCommand("sbu room edit"));
            context.waitTicks(15);
            check.accept("/sbu room edit opens the editor", context.computeOnClient(c -> c.gui.screen() instanceof ListScreen));
            context.runOnClient(c -> ((ListScreen) c.gui.screen()).page().select(3));
            context.waitTicks(5);
            context.takeScreenshot("sbu-room-editor");
        } finally {
            WorldShapeRenderer.drawAnywhere = anywhere;
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                if (info.get() != null) info.get().close();
                mod.kernel().settings().reset(RoomMarks.SAVED);
                mod.kernel().settings().reset(RoomMarks.BUILT_IN);
                mod.kernel().settings().reset(RoomMarks.ROUTE);
                mod.kernel().settings().set(rooms, true);
                mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
                mod.session().accept(previous.orElse(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
                mod.kernel().features().refresh();
            });
            world.getServer().runCommand("fill -199 149 -199 -170 153 -170 air");
            world.getServer().runCommand("tp @a " + back.x + " " + back.y + " " + back.z);
            world.getServer().runCommand("forceload remove -200 -200 -160 -160");
            context.waitTicks(30);
        }
    }

    /** A wall across the room with a chest behind it and a gap at one end: the way has to go through the gap. */
    private void way() {
        world.getServer().runCommand("fill -199 150 -186 -174 153 -186 stone_bricks");
        context.runOnClient(c -> {
            mod.kernel().settings().set(RoomMarks.ROUTE, true);
            mod.kernel().settings().set(RoomMarks.SAVED, "Andesite|chest|13|-10|18|0|own|Behind the wall|Route|||");
        });
        context.waitTicks(80);
        check.accept("the way to a secret goes around a wall " + dashes(), dashes() > 8 && context.computeOnClient(c ->
                mod.services().worldShapes().shapes().stream().anyMatch(s -> s instanceof Shape.Line l && l.to().x() > -174.5)));
        SbuClientGameTest.frameShot(context, "sbu-room-way");
        world.getServer().runCommand("fill -188 150 -186 -183 152 -186 air");
        context.waitTicks(60);
        check.accept("a hole in the wall makes it shorter " + dashes(), dashes() > 1 && dashes() < 8);
        world.getServer().runCommand("fill -199 150 -186 -174 153 -186 air");
        context.runOnClient(c -> {
            mod.kernel().settings().set(RoomMarks.ROUTE, false);
            mod.kernel().settings().set(RoomMarks.SAVED, BOOK);
        });
        context.waitTicks(10);
    }

    /** Lines that blocks in front hide. */
    private long dashes() {
        return context.computeOnClient(c -> mod.services().worldShapes().shapes().stream()
                .filter(s -> s instanceof Shape.Line l && !l.throughWalls()).count());
    }

    private long outlines() {
        return context.computeOnClient(c -> marks().size());
    }

    /** The outlines in the room; other features may mark something elsewhere. */
    private List<Shape> marks() {
        return mod.services().worldShapes().shapes().stream().filter(shape -> shape instanceof Shape.Outline outline
                && outline.box().min().x() > -215 && outline.box().max().x() < -155
                && outline.box().min().z() > -215 && outline.box().max().z() < -155).toList();
    }

    private void hand(boolean warp) {
        world.getServer().runOnServer(s -> {
            var stack = ItemStack.EMPTY;
            if (warp) {
                stack = SbuClientGameTest.skyblockItem(Items.DIAMOND_SHOVEL, "ASPECT_OF_THE_VOID", "Aspect of the Void");
                var data = new CompoundTag();
                data.putString("id", "ASPECT_OF_THE_VOID");
                data.putInt("ethermerge", 1);
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
            }
            s.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND, stack);
        });
    }
}
