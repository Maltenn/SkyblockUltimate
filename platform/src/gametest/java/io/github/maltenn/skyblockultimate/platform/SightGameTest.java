package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.SightedBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.foraging.CapsuleAimer;
import io.github.maltenn.skyblockultimate.features.foraging.CapsuleFilter;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Far blocks in and out of sight, item displays, the capsule flight preview and the capsule filter, in a real world. */
final class SightGameTest {
    private static final String CAPSULE = "{id:\"minecraft:player_head\",count:1,components:{\"minecraft:custom_data\":{id:\"%s\"}}}";
    private static final Setting<Boolean> AIM = Setting.toggle("foraging.capsule_aim.enabled", true);
    private static final Setting<Boolean> FILTER = Setting.toggle("foraging.capsule_filter.enabled", false);
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    SightGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        WorldShapeRenderer.drawAnywhere = true;
        var back = client(() -> net.minecraft.client.Minecraft.getInstance().player.position());
        run("fill -3 149 -14 60 149 14 smooth_stone");
        run("time set noon");
        run("tp @a 0.5 150 0.5 -90 0");
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "safari", "Critter Safari"));
            mod.kernel().settings().override(AIM, true);
            mod.kernel().features().refresh();
        });
        context.waitTicks(20);
        try {
            clickFaces(false);
            clickFaces(true);
            survey();
            inSight();
            displays();
            biomeAndFrost();
            aim();
            filter();
        } finally {
            WorldShapeRenderer.drawAnywhere = anywhere;
            run("kill @e[tag=sbu_sight]");
            run("clear @a");
            run("fill -3 149 -14 60 160 14 air");
            run("tp @a " + back.x + " " + back.y + " " + back.z);
            context.runOnClient(c -> {
                mod.kernel().settings().override(FILTER, false);
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                mod.kernel().features().refresh();
            });
            context.waitTicks(20);
        }
    }

    private void clickFaces(boolean invisible) {
        // From (.5, 151.62, .5) to the floor at x=3 the ray crosses the pig near its feet.
        var corner = new Vec3(3, 149, 0);
        summon("pig 2.9 150 0.85", "NoAI:1b,Silent:1b");
        String pig = "@e[type=pig,tag=sbu_sight,limit=1]";
        if (invisible) run("effect give " + pig + " invisibility 30 0 true");
        context.waitTicks(10);
        run("damage " + pig + " 100 minecraft:generic");
        boolean observed = false;
        for (int i = 0; i < 18 && !observed; i++) {
            context.waitTicks(1);
            observed = client(() -> {
                var level = net.minecraft.client.Minecraft.getInstance().level;
                for (Entity e : level.entitiesForRendering()) {
                    if (!(e instanceof Pig living) || Math.abs(e.getX() - 2.9) > .1
                            || !living.isDeadOrDying() || e.isInvisible() != invisible) continue;
                    var result = service(VisibleBlocks.class).clickFaces(corner);
                    return invisible ? result.isEmpty() : result.filter(f -> f.open() < f.inView()).isPresent();
                }
                return false;
            });
        }
        check.accept(invisible ? "invisible dying pig ignored" : "dying pig covers the floor", observed);
        context.waitTicks(25);
        check.accept("cover clears after the pig is removed", client(() -> {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            for (Entity e : level.entitiesForRendering()) {
                if (e instanceof Pig && Math.abs(e.getX() - 2.9) < .1)
                    return false;
            }
            var sight = service(VisibleBlocks.class);
            return sight.clickFaces(corner).isEmpty() && sight.available();
        }));
    }

    private void survey() {
        run("setblock 40 150 3 sea_pickle[pickles=4,waterlogged=false]");
        run("setblock 25 151 5 bee_nest[honey_level=5]");
        run("fill 28 150 -9 28 154 -3 stone");
        run("setblock 32 150 -6 sea_pickle[pickles=2,waterlogged=false]");
        var survey = client(() -> service(VisibleBlocks.class).survey(Set.of("minecraft:sea_pickle", "minecraft:bee_nest"), 64));
        try {
            context.waitTicks(80);
            var seen = client(survey::sighted);
            check.accept("far blocks in sight are found with their state " + seen,
                    has(seen, new Vec3(40, 150, 3), 4) && has(seen, new Vec3(25, 151, 5), 5));
            check.accept("a block behind a wall is not", seen.size() == 2);
            run("setblock 25 151 5 bee_nest[honey_level=1]");
            run("setblock 40 150 3 air");
            run("fill 28 150 -9 28 154 -3 air");
            context.waitTicks(80);
            var next = client(survey::sighted);
            check.accept("changes in sight arrive and the wall gone shows the rest " + next,
                    next.size() == 2 && has(next, new Vec3(25, 151, 5), 1) && has(next, new Vec3(32, 150, -6), 2));
        } finally {
            context.runOnClient(c -> survey.close());
        }
    }

    /** What tells the mining guides that a vein is nearly gone: ore in view counts, ore behind a wall does not. */
    private void inSight() {
        var place = new Vec3(12.5, 151, -4.5);
        run("fill 12 150 -6 13 151 -4 red_sandstone");
        run("fill 12 153 -6 12 153 -4 black_stained_glass");
        context.waitTicks(10);
        check.accept("ore in view is counted around a place", count("minecraft:red_sandstone", place) >= 6);
        check.accept("glass in view too", count("minecraft:black_stained_glass", place) == 3);
        run("fill 6 150 -14 6 160 6 stone");
        context.waitTicks(10);
        check.accept("ore behind a wall is not", count("minecraft:red_sandstone", place) == 0);
        run("fill 6 150 -14 6 160 6 air");
        run("fill 12 150 -6 13 151 -4 air");
        run("fill 12 153 -6 12 153 -4 air");
        context.waitTicks(10);
        check.accept("a mined vein counts nothing", count("minecraft:red_sandstone", place) == 0);
        check.accept("a place that is not loaded cannot be told", client(() -> service(VisibleBlocks.class)
                .inSight(Set.of("minecraft:stone"), new Vec3(90_000, 150, 0), 10, 4).isEmpty()));
    }

    private int count(String block, Vec3 place) {
        return client(() -> service(VisibleBlocks.class).inSight(Set.of(block), place, 10, 20).orElse(-1));
    }

    private static boolean has(List<SightedBlock> seen, Vec3 at, int count) {
        return seen.stream().anyMatch(b -> b.position().equals(at) && b.count().equals(OptionalInt.of(count))
                && b.above().equals("minecraft:air"));
    }

    private void displays() {
        for (int i = 0; i < 3; i++) summon("item_display 6." + (2 + 2 * i) + " 150.2 0.5", "item:{id:\"minecraft:string\",count:1}");
        summon("item_display 7.5 150.5 2.5", "item:{id:\"minecraft:stone\",count:1}");
        var held = client(() -> {
            var mobs = service(Mobs.class);
            return List.<Subscription>of(mobs.need(), mobs.watchShown(Set.of("minecraft:string")));
        });
        context.waitTicks(15);
        var shown = client(() -> service(Mobs.class).shownItems());
        check.accept("three strings are read from their displays " + shown, shown.size() == 3
                && shown.stream().allMatch(i -> i.item().equals("minecraft:string") && (int) i.position().x() == 6));
        context.runOnClient(c -> held.forEach(Subscription::close));
        run("kill @e[tag=sbu_sight]");
    }

    private void biomeAndFrost() {
        var biome = client(() -> service(PlayerPosition.class).biome());
        check.accept("the biome is read " + biome, biome.filter(id -> id.startsWith("minecraft:")).isPresent());
        check.accept("the frost hook applied", client(RenderLimitHook::frostHookApplied));
    }

    private void aim() {
        summon("armor_stand 14.5 152.2 0.5", "Invisible:1b,NoGravity:1b,Marker:1b,CustomNameVisible:1b,CustomName:\"\uE087 Rockmite\"");
        summon("chicken 14.5 151.2 0.5", "NoAI:1b,NoGravity:1b,Silent:1b");
        world.getServer().runOnServer(server -> {
            ItemStack capsule = SbuClientGameTest.skyblockItem(Items.PLAYER_HEAD, "CRITTER_CAPSULE", "Critter Capsule");
            var inventory = server.getPlayerList().getPlayers().getFirst().getInventory();
            inventory.clearContent();
            inventory.setItem(0, capsule);
        });
        context.runOnClient(c -> c.player.getInventory().setSelectedSlot(0));
        context.waitTicks(20);
        int failures = WorldShapeRenderer.failures();
        String target = "";
        for (int pitch = 0; pitch >= -40 && target.isEmpty(); pitch--) {
            int up = pitch;
            context.runOnClient(c -> c.player.setXRot(up));
            context.waitTicks(4);
            target = client(() -> mod.session().values().get(CapsuleAimer.AIM).orElse(""));
        }
        check.accept("aiming a little above finds the critter: " + target, target.equals("Rockmite"));
        SbuClientGameTest.frameShot(context, "sbu-capsule-target");
        context.runOnClient(c -> {
            c.player.setXRot(4);
            c.player.setYRot(-78);
        });
        context.waitTicks(6);
        check.accept("aiming past it finds none", client(() -> mod.session().values().get(CapsuleAimer.AIM)).isEmpty());
        var line = client(() -> service(WorldShapes.class).add(List.of(new Shape.Lead(new Vec3(14.5, 151.5, .5), 0xFFFFAA00))));
        context.waitTicks(3);
        SbuClientGameTest.frameShot(context, "sbu-capsule-landing");
        context.runOnClient(c -> line.close());
        // The picture above a tick, straight ahead, and an unknown item as its plain text beside it.
        var icons = client(() -> {
            var ahead = net.minecraft.client.Minecraft.getInstance().player.getEyePosition().add(net.minecraft.client.Minecraft.getInstance().player.getViewVector(1).scale(6));
            var at = new Vec3(ahead.x, ahead.y, ahead.z);
            return service(WorldShapes.class).add(List.of(
                    new Shape.Icon("diamond", "✔", new Shape.Label(at, "Diamond", 0xFF55FF55, false, false)),
                    new Shape.Icon("SBU_NO_SUCH_ITEM", "✖",
                            new Shape.Label(at.add(0, 1.5, 0), "No shuriken", 0xFFFF5555, false, false))));
        });
        context.waitTicks(3);
        SbuClientGameTest.frameShot(context, "sbu-item-mark");
        context.runOnClient(c -> icons.close());
        check.accept("the shapes drew without a failure", WorldShapeRenderer.failures() == failures);
        run("kill @e[tag=sbu_sight]");
        run("clear @a");
        context.waitTicks(20);
    }

    private void filter() {
        String plain = CAPSULE.formatted("CRITTER_CAPSULE"), master = CAPSULE.formatted("MASTERFUL_CRITTER_CAPSULE");
        summon("item_display 1.5 151 0.5", "item:" + plain);
        summon("item_display 10.5 151 0.5", "item:" + plain);
        summon("item_display 1.5 151 1.0", "item:" + master);
        summon("item_display 11.5 151 0.5", "item:" + master);
        summon("item 8.5 150.5 3.5", "PickupDelay:32767,Item:" + plain);
        context.waitTicks(20);
        check.accept("capsules show while the filter is off", drawn().equals("near 2 far 2 ground 1"));
        context.runOnClient(c -> {
            mod.kernel().settings().override(FILTER, true);
            mod.kernel().features().refresh();
        });
        context.waitTicks(10);
        check.accept("only capsules close by and on the ground go: " + drawn(), drawn().equals("near 0 far 2 ground 0"));
        context.runOnClient(c -> mod.kernel().settings().override(CapsuleFilter.FLYING, "always"));
        context.waitTicks(10);
        check.accept("always keeps the far Masterful one: " + drawn(), drawn().equals("near 0 far 1 ground 0"));
        context.runOnClient(c -> mod.kernel().settings().override(CapsuleFilter.FLYING, "near"));
    }

    private String drawn() {
        return client(() -> {
            int near = 0, far = 0, ground = 0;
            for (Entity e : net.minecraft.client.Minecraft.getInstance().level.entitiesForRendering()) {
                if (!RenderLimitHook.mayRender(e)) continue;
                if (e instanceof ItemEntity item) {
                    // Broken plants and the critter drop things of their own.
                    if (item.getItem().is(Items.PLAYER_HEAD)) ground++;
                }
                else if (e instanceof Display.ItemDisplay) {
                    if (e.getX() < 5) near++;
                    else far++;
                }
            }
            return "near " + near + " far " + far + " ground " + ground;
        });
    }

    private <T> T service(Class<T> type) { return mod.kernel().services().get(type); }

    private <T> T client(Supplier<T> read) { return context.computeOnClient(c -> read.get()); }

    private void run(String command) { world.getServer().runCommand(command); }

    private void summon(String what, String data) { run("summon " + what + " {Tags:[\"sbu_sight\"]," + data + "}"); }
}
