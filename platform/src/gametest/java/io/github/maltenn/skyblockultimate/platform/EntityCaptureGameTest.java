package io.github.maltenn.skyblockultimate.platform;

import com.mojang.authlib.GameProfile;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.GroundBlocks;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.world.FishingWatch;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;

/** Frames, stands, displays, giants, the bobber and the ground, all real, as features read them through the API. */
final class EntityCaptureGameTest {
    private static final String HELMET = "DIAMOND_HELMET";
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final List<Subscription> watches = new ArrayList<>();

    EntityCaptureGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        var arrival = client(() -> position().arrival());
        var back = client(() -> Minecraft.getInstance().player.position());
        float[] look = context.computeOnClient(c -> new float[] {c.player.getYRot(), c.player.getXRot()});
        run("fill -12 179 -16 12 179 16 smooth_stone");
        run("tp @a 0.5 180 0.5 0 0");
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            watches.add(mobs().need());
            watches.add(mobs().watchFrames(Set.of("minecraft:arrow")));
            watches.add(mobs().watchWorn(Set.of(HELMET)));
            watches.add(mobs().watchShown(Set.of("minecraft:emerald")));
            watches.add(mobs().watchTexts());
            watches.add(mobs().watchBlocks(Set.of("minecraft:diamond_block", "minecraft:gold_block")));
            watches.add(mobs().watchBodies(Set.of("minecraft:fishing_bobber")));
        });
        context.waitTicks(20);
        try {
            check.accept("Arrival survives an in-world teleport", arrival.isPresent()
                    && client(() -> position().arrival().orElse(null) == arrival.get()
                            && Math.abs(Minecraft.getInstance().player.getY() - 180) < 0.1));
            frames();
            board();
            stands();
            giant();
            displays();
            ground();
            bobber();
        } finally {
            context.runOnClient(c -> watches.forEach(Subscription::close));
            run("kill @e[tag=sbu_capture]");
            run("clear @a");
            run("fill -12 178 -16 12 190 16 air");
            run("tp @a " + back.x + " " + back.y + " " + back.z + " " + look[0] + " " + look[1]);
            context.waitTicks(20);
        }
    }

    private void frames() {
        run("fill -4 180 6 4 184 6 stone");
        frame(-3, 183, new ItemStack(Items.ARROW), 3);
        frame(-3, 181, new ItemStack(Items.STICK), 0);
        check.accept("a watched item in a frame is read with its turn and side", until(() -> mobs().framedItems().stream()
                .anyMatch(f -> f.item().equals("minecraft:arrow") && f.rotation() == 3 && f.facing().equals("north")
                        && f.block().equals(new Vec3(-3, 183, 5)))));
        check.accept("any other item is not " + client(() -> mobs().framedItems()), client(() -> mobs().framedItems().size() == 1
                && mobs().framedItemsAvailable()));
        world.getServer().runOnServer(s -> {
            for (var frame : s.overworld().getEntitiesOfClass(ItemFrame.class, new net.minecraft.world.phys.AABB(-3, 183, 5, -2, 184, 6)))
                frame.setRotation(4);
        });
        check.accept("a turn is seen", until(() -> mobs().framedItems().stream().anyMatch(f -> f.rotation() == 4)));
    }

    /** Pictures on a wall with the buttons beside them, as on the Tic Tac Toe board. */
    private void board() {
        world.getServer().runOnServer(s -> {
            for (int i = 0; i < 2; i++) {
                var map = MapItem.create(s.overworld(), 0, 0, (byte) 0, false, false);
                MapItem.getSavedData(map, s.overworld()).updateColor(3, 3, (byte) (20 + i * 8));
                s.overworld().setBlockAndUpdate(new BlockPos(0, 181, 6), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                hang(s.overworld(), i, 182, map, 0);
            }
        });
        run("setblock 2 182 5 stone_button[face=wall,facing=north]");
        run("setblock 0 181 5 stone_button[face=wall,facing=north]");
        // Too far from both pictures to belong to them.
        run("setblock 4 180 5 stone_button[face=wall,facing=north]");
        check.accept("the pictures are read", until(() -> mobs().mapFrames().size() == 2));
        check.accept("two drawings are told apart " + client(() -> mobs().mapFrames()),
                client(() -> mobs().mapFrames().stream().map(f -> f.picture()).distinct().count() == 2
                        && mobs().mapFrames().stream().anyMatch(f -> f.block().equals(new Vec3(0, 182, 5)))));
        check.accept("each button near them is read once " + client(() -> mobs().buttons()), until(() ->
                mobs().buttons().size() == 2 && mobs().buttons().containsAll(List.of(new Vec3(2, 182, 5), new Vec3(0, 181, 5)))));
        context.takeScreenshot("sbu-capture-board");
        run("setblock 2 182 5 air");
        check.accept("a pressed one that is gone is gone", until(() -> mobs().buttons().equals(List.of(new Vec3(0, 181, 5)))));
        run("kill @e[type=item_frame,tag=sbu_capture]");
        check.accept("without pictures no button is read", until(() -> mobs().mapFrames().isEmpty() && mobs().buttons().isEmpty()));
    }

    private void frame(int x, int y, ItemStack item, int turn) {
        world.getServer().runOnServer(s -> hang(s.overworld(), x, y, item, turn));
    }

    private static void hang(net.minecraft.server.level.ServerLevel level, int x, int y, ItemStack item, int turn) {
        var frame = new ItemFrame(level, new BlockPos(x, y, 5), Direction.NORTH);
        frame.setItem(item);
        frame.setRotation(turn);
        frame.addTag("sbu_capture");
        level.addFreshEntity(frame);
    }

    private void stands() {
        String worn = "equipment:{head:{id:\"minecraft:%s\",count:1,components:{\"minecraft:custom_data\":{id:\"%s\"}}}}";
        summon("armor_stand -2.5 180 3.5", worn.formatted("diamond_helmet", HELMET));
        summon("armor_stand -1.5 180 9.5", worn.formatted("diamond_helmet", HELMET));
        summon("armor_stand 1.5 180 3.5", worn.formatted("diamond_helmet", HELMET) + ",Invisible:1b");
        summon("armor_stand 2.5 180 3.5", worn.formatted("iron_helmet", "IRON_HELMET"));
        summon("armor_stand 3.5 180 3.5", worn.formatted("gold_block", "GOLD_BLOCK"));
        check.accept("visible stands with the watched helmet are read", until(() -> mobs().wornItems().size() == 2));
        check.accept("only the one before the wall is in sight " + client(() -> mobs().wornItems()), client(() ->
                mobs().wornItems().stream().allMatch(w -> w.item().equals(HELMET) && w.inSight() == w.position().z() < 6)));
        // A frozen corpse: sunk one block into the floor, with ice around it.
        run("fill -1 180 4 1 182 4 ice");
        run("setblock 0 179 5 air");
        summon("armor_stand 0.5 179 5.5", worn.formatted("diamond_helmet", HELMET));
        check.accept("a stand sunk into the floor behind ice is in sight " + client(() -> mobs().wornItems()), until(() ->
                mobs().wornItems().stream().anyMatch(w -> w.position().y() < 180 && w.inSight())));
        check.accept("a look says the same of an empty place", client(() -> sees(0.5, 179, 5.5) && sees(-2.5, 180, 3.5)
                && !sees(-1.5, 180, 9.5)));
        run("fill -1 180 4 1 182 4 stone");
        check.accept("behind stone it is not", until(() -> mobs().wornItems().stream()
                .anyMatch(w -> w.position().y() < 180 && !w.inSight()) && !sees(0.5, 179, 5.5)));
        run("fill -1 180 4 1 182 4 air");
        check.accept("a block on a stand's head is read", until(() -> held(BlockSeen.Holder.WORN).equals(List.of("minecraft:gold_block"))));
        run("kill @e[type=armor_stand,tag=sbu_capture]");
        check.accept("stands that left are forgotten", until(() -> mobs().wornItems().isEmpty() && held(BlockSeen.Holder.WORN).isEmpty()));
    }

    private static boolean sees(double x, double y, double z) {
        return new ClientVisibleBlocks().figureInSight(new Vec3(x, y, z));
    }

    /** A giant shows its block from farther away than any other mob is read. */
    private void giant() {
        summon("giant 0.5 180 -12.5", "NoAI:1b,Silent:1b,equipment:{mainhand:{id:\"minecraft:diamond_block\",count:1}}");
        check.accept("the block in a giant's hand is read", until(() -> held(BlockSeen.Holder.CARRIED).equals(List.of("minecraft:diamond_block"))));
        run("data merge entity @e[type=giant,tag=sbu_capture,limit=1] {equipment:{mainhand:{id:\"minecraft:iron_sword\",count:1},"
                + "offhand:{id:\"minecraft:gold_block\",count:1}}}");
        check.accept("or in its other hand", until(() -> held(BlockSeen.Holder.CARRIED).equals(List.of("minecraft:gold_block"))));
        run("kill @e[type=giant,tag=sbu_capture]");
        check.accept("and gone with it", until(() -> held(BlockSeen.Holder.CARRIED).isEmpty()));
    }

    private List<String> held(BlockSeen.Holder how) {
        return mobs().blocks().stream().filter(b -> b.holder() == how).map(BlockSeen::block).toList();
    }

    private void displays() {
        summon("item_display 2.5 181 3.5", "item:{id:\"minecraft:emerald\",count:1}");
        summon("item_display -2.5 181 3.5", "item:{id:\"minecraft:stick\",count:1}");
        check.accept("a watched item display is read", until(() -> mobs().shownItems().size() == 1
                && mobs().shownItems().getFirst().position().equals(new Vec3(2.5, 181, 3.5))));
        run("data merge entity @e[type=item_display,tag=sbu_capture,x=2.5,y=181,z=3.5,distance=..1,limit=1] {item:{id:\"minecraft:stick\",count:1}}");
        check.accept("and no more once it shows something else", until(() -> mobs().shownItems().isEmpty()));
        summon("text_display 1.5 181 3.5", "text:\"Tree Protection Order\"");
        check.accept("the words of a text display are read", until(() -> mobs().texts().stream()
                .anyMatch(t -> t.text().equals("Tree Protection Order") && t.position().equals(new Vec3(1.5, 181, 3.5)))));
        run("kill @e[type=text_display,tag=sbu_capture]");
        check.accept("and gone with it", until(() -> mobs().texts().isEmpty()));
    }

    private void ground() {
        run("setblock -8 180 0 smooth_stone_slab[type=bottom]");
        run("setblock -8 180 1 oak_door[half=lower,open=false]");
        run("setblock -8 180 2 water");
        run("setblock -7 180 2 smooth_stone");
        run("setblock -9 180 3 smooth_stone");
        run("setblock -8 180 3 ladder[facing=east]");
        run("fill -12 178 5 -12 178 6 smooth_stone");
        run("setblock -10 180 6 lava");
        var ground = client(() -> service(GroundBlocks.class).read(new Vec3(-12, 176, -2), new Vec3(-6, 184, 8)));
        try {
            check.accept("the ground is read", until(ground::ready));
            check.accept("each block as high as it can be stood on " + client(() -> heights(ground)), client(() ->
                    heights(ground).equals(List.of(16, 8, 16, GroundBlocks.WATER, GroundBlocks.LADDER, GroundBlocks.LAVA, GroundBlocks.FREE))));
            check.accept("outside the box nothing is known", client(() -> ground.at(500, 180, 0) == GroundBlocks.UNKNOWN));
            int version = client(ground::version);
            run("setblock -8 180 0 smooth_stone_slab[type=double]");
            check.accept("a changed block is heard", until(() -> ground.version() != version && ground.at(-8, 180, 0) == 16));
        } finally {
            context.runOnClient(c -> ground.close());
        }
    }

    private static List<Integer> heights(GroundBlocks.Ground ground) {
        return List.of(ground.at(-8, 179, 0), ground.at(-8, 180, 0), ground.at(-8, 180, 1), ground.at(-8, 180, 2),
                ground.at(-8, 180, 3), ground.at(-10, 180, 6), ground.at(-8, 182, 0));
    }

    private void bobber() {
        check.accept("without a cast there is no bobber", client(() -> position().bobber().isEmpty()
                && mod.session().values().get(SkyblockValues.BOBBER_TENTHS).isEmpty()));
        run("fill -6 178 -15 6 178 -2 smooth_stone");
        run("fill -5 179 -14 5 179 -3 water");
        run("tp @a 0.5 180 0.5 180 20");
        world.getServer().runOnServer(s -> player(s).getInventory().setItem(player(s).getInventory().getSelectedSlot(), new ItemStack(Items.FISHING_ROD)));
        context.waitFor(c -> c.player.getMainHandItem().is(Items.FISHING_ROD), 100);
        context.waitTicks(5);
        context.getInput().pressKey(options -> options.keyUse);
        check.accept("a cast shows where the bobber is", until(() -> position().bobber().isPresent()));
        check.accept("in the water its time runs", until(() -> mod.session().values().get(SkyblockValues.BOBBER_LIQUID).orElse("").equals("water")
                && mod.session().values().get(SkyblockValues.BOBBER_TENTHS).orElse(0L) > 0));
        check.accept("the bobber is the player's own", until(() -> mobs().bodies().stream()
                .anyMatch(b -> b.type().equals("minecraft:fishing_bobber") && "own".equals(b.variant()))));
        Vec3 at = client(() -> position().bobber().orElseThrow());
        check.accept("nothing over it, no countdown " + at, client(() -> value(SkyblockValues.BITE_COUNTDOWN_TENTHS) == null
                && FishingWatch.markerId() == -1));
        marker(at, "1.2");
        check.accept("the marker over it counts down", until(() -> Long.valueOf(12).equals(value(SkyblockValues.BITE_COUNTDOWN_TENTHS))));
        check.accept("the marker is known by its stand", client(() -> Minecraft.getInstance().level.getEntity(FishingWatch.markerId())
                instanceof net.minecraft.world.entity.decoration.ArmorStand));
        context.takeScreenshot("sbu-capture-bobber");
        // Somebody else's bobber right under the marker: then it is theirs.
        var other = context.computeOnClient(c -> {
            var player = new RemotePlayer(c.level, new GameProfile(new UUID(0x2000L, 91), "Angler"));
            add(player, at.x(), 180, at.z() - 3);
            var hook = new FishingHook(player, c.level, 0, 0);
            add(hook, at.x(), at.y() + .7, at.z());
            return List.of(player, hook);
        });
        check.accept("a marker nearer to another bobber is not ours", until(() -> {
            // It falls and drifts like any bobber: put it back under the marker.
            other.getLast().snapTo(at.x(), at.y() + .7, at.z(), 0, 0);
            other.getLast().setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            return value(SkyblockValues.BITE_COUNTDOWN_TENTHS) == null;
        }));
        context.runOnClient(c -> other.forEach(e -> c.level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED)));
        check.accept("ours again once that one is gone", until(() -> value(SkyblockValues.BITE_COUNTDOWN_TENTHS) != null));
        run("data merge entity @e[type=armor_stand,tag=sbu_capture,limit=1] {CustomName:\"!!!\"}");
        check.accept("the bite is told", until(() -> Boolean.TRUE.equals(value(SkyblockValues.BITE))
                && value(SkyblockValues.BITE_COUNTDOWN_TENTHS) == null));
        run("kill @e[type=armor_stand,tag=sbu_capture]");
        check.accept("and over with the marker", until(() -> !Boolean.TRUE.equals(value(SkyblockValues.BITE)) && FishingWatch.markerId() == -1));
        context.getInput().pressKey(options -> options.keyUse);
        check.accept("reeled in, every value is gone", until(() -> position().bobber().isEmpty()
                && value(SkyblockValues.BOBBER_TENTHS) == null && value(SkyblockValues.BOBBER_LIQUID) == null));
    }

    private int nextId = 1_700_000;

    private void add(Entity entity, double x, double y, double z) {
        entity.setId(nextId++);
        entity.snapTo(x, y, z, 0, 0);
        entity.setOldPosAndRot();
        entity.setNoGravity(true);
        Minecraft.getInstance().level.addEntity(entity);
    }

    private void marker(Vec3 at, String text) {
        summon(String.format(java.util.Locale.ROOT, "armor_stand %.2f %.2f %.2f", at.x(), at.y() + .8, at.z()),
                "Invisible:1b,Marker:1b,CustomNameVisible:1b,CustomName:\"" + text + "\"");
    }

    private <T> T value(io.github.maltenn.skyblockultimate.api.value.ValueKey<T> key) {
        return mod.session().values().get(key).orElse(null);
    }

    private void summon(String what, String data) {
        run("summon " + what + " {Tags:[\"sbu_capture\"],NoGravity:1b," + data + "}");
    }

    private void run(String command) {
        world.getServer().runCommand(command);
    }

    private static ServerPlayer player(net.minecraft.server.MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private Mobs mobs() {
        return service(Mobs.class);
    }

    private PlayerPosition position() {
        return service(PlayerPosition.class);
    }

    private <T> T service(Class<T> type) {
        return mod.kernel().services().get(type);
    }

    private boolean until(BooleanSupplier state) {
        for (int i = 0; i < 200; i++) {
            if (client(state::getAsBoolean)) return true;
            context.waitTick();
        }
        return false;
    }

    private <T> T client(Supplier<T> read) {
        return context.computeOnClient(c -> read.get());
    }
}
