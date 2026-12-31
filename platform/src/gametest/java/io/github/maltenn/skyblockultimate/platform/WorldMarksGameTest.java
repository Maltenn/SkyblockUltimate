package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.EncasedItem;
import io.github.maltenn.skyblockultimate.api.world.GroundItems;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.items.WandPreview;
import io.github.maltenn.skyblockultimate.features.mining.AreaWalls;
import io.github.maltenn.skyblockultimate.features.mining.HollowsMap;
import io.github.maltenn.skyblockultimate.features.mining.TunnelGems;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Treasure in ice, textured block previews, the guide line and the Crystal Hollows borders, in a real world. */
final class WorldMarksGameTest {
    private static final ValueKey<Long> IN_SIGHT = ValueKey.of("frozen_treasure.in_sight", Long.class);
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    WorldMarksGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        WorldShapeRenderer.drawAnywhere = true;
        var back = client(() -> Minecraft.getInstance().player.position());
        run("fill -3 149 -14 40 149 14 smooth_stone");
        run("time set noon");
        int failures = WorldShapeRenderer.failures();
        try {
            choices();
            treasure();
            drops();
            special();
            wand();
            guide();
            borders();
            names();
            check.accept("every shape drew", WorldShapeRenderer.failures() == failures);
        } finally {
            WorldShapeRenderer.drawAnywhere = anywhere;
            WorldShapeRenderer.plainGhosts = false;
            run("kill @e[tag=sbu_marks]");
            run("clear @a");
            run("fill -3 149 -14 40 160 14 air");
            run("tp @a " + back.x + " " + back.y + " " + back.z);
            context.runOnClient(c -> {
                for (Setting<?> setting : List.of(AreaWalls.FILL, AreaWalls.RANGE, HollowsMap.ROTATE, HollowsMap.SHOW)) {
                    mod.kernel().settings().reset(setting);
                }
            });
            island("hub", "Village");
        }
    }

    /** One thing in the open and one behind a wall, in each of the four ways a mark can be drawn. */
    private void choices() {
        run("tp @a 0.5 150 0.5 -90 5");
        island("mining_3", "Glacite Tunnels");
        run("setblock 7 150 -3 purple_stained_glass");
        run("setblock 7 150 3 purple_stained_glass");
        run("fill 5 150 1 5 152 5 stone_bricks");
        context.waitTicks(20);
        Setting<String> mark = TunnelGems.MARK;
        var handle = client(() -> {
            var made = mod.services().worldShapes().add(java.util.stream.Stream.of(-3, 3).<Shape>mapMulti((z, out) -> {
                out.accept(new Shape.Outline(Box.block(7, 150, z).grow(0.02), 0xFFAA55FF, false, true));
                out.accept(new Shape.Label(new Vec3(7.5, 151.6, z + 0.5), "Amethyst", 0xFFAA55FF, true, true));
            }).toList());
            made.style(mark);
            return made;
        });
        try {
            for (String style : mark.choices()) {
                context.runOnClient(c -> mod.kernel().settings().set(mark, style));
                context.waitTicks(3);
                int shapes = client(() -> (int) mod.services().worldShapes().tagged().stream()
                        .filter(t -> t.owner() == handle).mapToLong(t -> t.shapes().size()).sum());
                check.accept("a mark follows the choice " + style, shapes == (MarkStyle.named(style) ? 4 : 2));
                SbuClientGameTest.frameShot(context, "sbu-mark-" + style);
            }
        } finally {
            context.runOnClient(c -> {
                handle.close();
                mod.kernel().settings().reset(mark);
            });
            run("fill 5 150 -3 7 152 5 air");
        }
    }

    private void treasure() {
        run("tp @a 0.5 150 0.5 -90 0");
        island("winter", "Glacial Cave");
        run("fill 6 150 -8 8 153 8 ice");
        run("fill 6 150 4 6 153 8 packed_ice");
        run("fill 5 150 -8 5 153 -5 stone");
        stand(6.5, 0.5, "head:{id:\"minecraft:red_wool\",count:1}");
        stand(7.5, -2.5, "head:{id:\"minecraft:leather_chestplate\",count:1,components:{\"minecraft:custom_name\":\"Einary's Red Hoodie\"}}");
        stand(7.5, 6.5, "head:{id:\"minecraft:gold_block\",count:1}");
        stand(6.5, -6.5, "head:{id:\"minecraft:gold_block\",count:1}");
        stand(6.5, 2.5, "head:{id:\"minecraft:gold_block\",count:1},mainhand:{id:\"minecraft:stick\",count:1}");
        until(() -> service(Mobs.class).encasedItems().size() == 2 && mod.session().values().get(IN_SIGHT).isPresent());
        var seen = client(() -> service(Mobs.class).encasedItems());
        check.accept("only treasure the player can see through the ice is read " + seen,
                seen.size() == 2 && at(seen, new Vec3(6, 151, 0)) && at(seen, new Vec3(7, 151, -3)));
        check.accept("and marked", client(() -> mod.session().values().get(IN_SIGHT)).equals(java.util.Optional.of(2L)));
        SbuClientGameTest.frameShot(context, "sbu-frozen-treasure");
        run("setblock 6 151 0 air");
        until(() -> service(Mobs.class).encasedItems().size() == 1);
        check.accept("broken ice is no longer marked", client(() -> service(Mobs.class).encasedItems()).size() == 1);
        run("kill @e[tag=sbu_marks]");
        run("fill 5 150 -8 8 153 8 air");
    }

    /** Names over dropped items, never over one that hangs in the air. */
    private void drops() {
        run("tp @a 0.5 150 0.5 -90 10");
        island("combat_1", "Spider Mound");
        run("fill 9 149 -1 9 149 1 glowstone");
        drop(5.5, 0.5, "NEW_RELIC", "New Relic", "0b");
        drop(5.7, 0.7, "OLD_RELIC", "Old Relic", "0b");
        drop(7.5, -2.5, "SHOP_RELIC", "Shop Relic", "1b");
        until(() -> service(GroundItems.class).current().size() == 2);
        var seen = client(() -> service(GroundItems.class).current());
        check.accept("dropped items are read, shop items are not " + seen, seen.size() == 2);
        SbuClientGameTest.frameShot(context, "sbu-ground-loot");
        run("kill @e[tag=sbu_marks]");
        until(() -> service(GroundItems.class).current().isEmpty());
        check.accept("picked up items leave", client(() -> service(GroundItems.class).current()).isEmpty());
    }

    private void drop(double x, double z, String id, String name, String still) {
        run("summon item " + x + " 150.2 " + z + " {Tags:[\"sbu_marks\"],PickupDelay:32767,NoGravity:" + still
                + ",Item:{id:\"minecraft:bone\",count:1,components:{\"minecraft:custom_data\":{id:\"" + id
                + "\"},\"minecraft:custom_name\":\"" + name + "\",\"minecraft:lore\":[\"LEGENDARY\"]}}}");
    }

    /** The Enderman that carries an End Portal Frame, in view and behind a wall. */
    private void special() {
        island("combat_3", "Dragon's Nest");
        run("summon enderman 8.5 150 0.5 {Tags:[\"sbu_marks\"],NoAI:1b,Silent:1b,"
                + "carriedBlockState:\"minecraft:end_portal_frame\"}");
        until(() -> service(Mobs.class).carriedBlocks().stream().anyMatch(c -> c.inSight()));
        var seen = client(() -> service(Mobs.class).carriedBlocks());
        check.accept("the special Zealot is known by its block " + seen, seen.size() == 1 && seen.getFirst().inSight());
        SbuClientGameTest.frameShot(context, "sbu-special-zealot");
        run("fill 5 150 -4 5 155 4 stone");
        until(() -> service(Mobs.class).carriedBlocks().stream().noneMatch(c -> c.inSight()));
        check.accept("behind a wall it is not in sight",
                client(() -> service(Mobs.class).carriedBlocks()).stream().noneMatch(c -> c.inSight()));
        run("fill 5 150 -4 5 155 4 air");
        run("kill @e[tag=sbu_marks]");
    }

    private static boolean at(List<EncasedItem> seen, Vec3 corner) {
        return seen.stream().anyMatch(item -> item.corner().equals(corner) && item.block().equals("minecraft:ice"));
    }

    private void stand(double x, double z, String equipment) {
        run("summon armor_stand " + x + " 149.7 " + z
                + " {Tags:[\"sbu_marks\"],Invisible:1b,NoGravity:1b,Marker:1b,equipment:{" + equipment + "}}");
    }

    private void wand() {
        island("dynamic", "Your Island");
        world.getServer().runOnServer(server -> {
            ItemStack wand = SbuClientGameTest.skyblockItem(Items.BLAZE_ROD, "BUILDERS_WAND", "Builder's Wand");
            var inventory = server.getPlayerList().getPlayers().getFirst().getInventory();
            inventory.clearContent();
            inventory.setItem(0, wand);
        });
        context.runOnClient(c -> c.player.getInventory().setSelectedSlot(0));
        run("tp @a 0.5 150 0.5 -90 30");
        ghost("oak_planks", "planks", 25);
        run("tp @a 0.5 150 0.5 -90 35");
        ghost("oak_stairs[facing=east]", "stairs", 25);
        run("tp @a 0.5 150 0.5 -90 30");
        ghost("grass_block", "grass", 25);
        ghost("light_blue_stained_glass", "glass", 25);
        context.runOnClient(c -> WorldShapeRenderer.plainGhosts = true);
        context.waitTicks(3);
        SbuClientGameTest.frameShot(context, "sbu-wand-plain");
        context.runOnClient(c -> WorldShapeRenderer.plainGhosts = false);
        run("fill 2 149 -2 6 149 2 smooth_stone");
        run("clear @a");
        context.waitTicks(10);
        check.accept("no wand, no preview", client(() -> mod.session().values().get(WandPreview.BLOCKS)).isEmpty());
    }

    private void ghost(String block, String name, long count) {
        run("fill 2 149 -2 6 149 2 " + block);
        context.waitTicks(20);
        long blocks = client(() -> mod.session().values().get(WandPreview.BLOCKS)).orElse(0L);
        check.accept("the wand reaches the " + name + " " + blocks, blocks == count);
        SbuClientGameTest.frameShot(context, "sbu-wand-" + name);
    }

    private void guide() {
        run("tp @a 0.5 150 0.5 -90 0");
        context.waitTicks(10);
        Subscription line = client(() -> service(WorldShapes.class).add(List.of(
                new Shape.Guide(new Vec3(30.5, 153.5, 8.5), false, 0xFF7AA2F7, false),
                new Shape.Guide(new Vec3(30.5, 0, -8.5), true, 0xFFFFC857, false))));
        context.waitTicks(3);
        SbuClientGameTest.frameShot(context, "sbu-guide-line");
        context.runOnClient(c -> line.close());
    }

    /** A made-up lobby after a quarter of an hour: walked cells and caves, as the map saves them. */
    private static final String CAVES = "AAAAADAAAAAQAAAA8F8AAPD/AAAAsAAAAPAAAADw/w8AkAAOAPD/AwAQBgAAHh4AwBsCAECMAwDAhwAAAOYAAICmAAD+vwAAgoIAAP6DAADGgQ"
            + "AAwoEAAECDAABAggAAQOIAAEAywB9AHngAwP8PAAAQAAAAGAAAABg|~eNrlmYluBCEIQOX4/2/ueA4qzu6ANmlqmnS7zTwQkMMJ4V7AzOHg+gX"
            + "+UfzFh5MCAp7UHxFO8i88HNYfn/nk5z/iKewSkD9gTyevAMBxFWEXGdOPfwNJBghJKayiBPpkv8/HC8YdcP0QbUNOfnaA0JI5fsRiIUr7cvKH/"
            + "ZS/CbN3wbuD/umWi6prEbwGWkR+5Gf3HDnZOfRjYB3DF/++2vZbAdFCWkZyxy1VAa2+JX/XhJHw5MhQjQ+xvlH5AkmcvmG9FqBBKJ9ovLdURb/"
            + "mNyVbIq38S8KAMwigLCBAUbLom22U/EAd3+CAkjKo9yJSZxKb9SUfmoNvt3u9G+5nogAg2kaW/IkjvL3lALcPEPBABhJ1+jA/5Wl/0pnN0/DeW"
            + "n/FIIlkJvlXhKauwiOC8yIWyU3rkjzwuubIdgqY2SPeVbYSOP4Wx2prOWQx5Z3hA+uRuamcC37Q0ov3ZIHgBzV0vHxYTS1b+E1ANj6d4IOoJOM"
            + "ItWsDAz9+x8pk5pEiBUShgDtaaJL85uI8mIW9/Nu7dfDbUa4yNXUjzTypPQdw6CtCnjr7U+vCbQNGazj6aitanZrvzXySXX1rx5v2Je6Nzp2as"
            + "Kq0MH5uGaz83hU5LQwXDmb+mIJL1on8eb738amz1kSz24f06eflDdTTBrJJOi/PMCMfkQbTpxOm6G9JEGm26k7WZZpFmQV4f0cjL6bS+CaurtT"
            + "KY7lVUq+ZZnODIcHNFXXdYIJFQMDFPdkuvt5AneNnRplT9vMrQ8OHDQIkf/6Pm980VMN/g3Va+y/4vE2A6J4lnwNs4gdF/zjTRPSe+Gx86Gc+W"
            + "KcftvABxplypX0Z2b7cHc/h8vjmrUyEtav/+BaQWZzWLOMTH8Rixu/44VZI50MaBt++teSBjwt+vG19De+egPLORN9w1Px9tE785cwCtvet8aH"
            + "7OUwCYLa8OdNdfJYRVPgiWEtcGc+yvPwpAYQEymITf8YzrJZd/ZY085j9UEZ9VzUh88+8N6o6HuQrdygH8HQYT4fx9LfVD/94/QCVcg9w";

    private void borders() {
        run("tp @a 505.5 100 400.5 -60 8");
        context.waitTicks(20);
        run("fill 490 99 385 526 99 415 smooth_stone");
        run("tp @a 505.5 100 400.5 -60 8");
        context.waitTicks(20);
        context.runOnClient(c -> {
            mod.kernel().settings().set(AreaWalls.FILL, true);
            mod.kernel().settings().set(AreaWalls.RANGE, 16L);
            mod.kernel().settings().set(HollowsMap.ROTATE, true);
            mod.kernel().settings().set(HollowsMap.SHOW, "always");
        });
        // Before the first visit, which is when the saved lobbies are read.
        context.runOnClient(c -> mod.kernel().settings().set(Setting.text("mining.hollows_map.lobbies", ""),
                "m12B|" + (System.currentTimeMillis() - 900_000) + "|" + CAVES));
        island("crystal_hollows", "Jungle");
        context.waitTicks(40);
        SbuClientGameTest.frameShot(context, "sbu-hollows-border");
        run("tp @a 519.5 100 400.5 150 8");
        context.waitTicks(30);
        SbuClientGameTest.frameShot(context, "sbu-hollows-border-back");
        context.runOnClient(c -> mod.kernel().settings().set(HollowsMap.ROTATE, false));
        context.waitTicks(30);
        SbuClientGameTest.frameShot(context, "sbu-hollows-caves");
        run("fill 517 49 398 521 49 402 smooth_stone");
        run("tp @a 519.5 50 400.5 150 8");
        context.waitTicks(30);
        SbuClientGameTest.frameShot(context, "sbu-hollows-caves-magma");
        run("fill 517 49 398 521 49 402 air");
        run("fill 490 99 385 526 99 415 air");
    }

    /** A name at the edge of a wide view is as light as in the middle, and far names are smaller than near ones. */
    private void names() {
        run("tp @a 0.5 150 0.5 -90 0");
        context.waitTicks(20);
        run("fill 8 142 -24 8 160 24 black_concrete");
        int fov = client(() -> Minecraft.getInstance().options.fov().get());
        context.runOnClient(c -> c.options.fov().set(110));
        context.waitTicks(30);
        try {
            int near = light("sbu-name-near", 0, 12), edge = light("sbu-name-edge", -1.9, 12);
            int far = light("sbu-name-far", 0, 120), farEdge = light("sbu-name-far-edge", -2.05, 60);
            check.accept("a name keeps its light letters at the edge of the screen, " + edge + " of " + near,
                    near > 1000 && edge > near * .9);
            check.accept("also behind the fog, " + farEdge + " of " + far, far > 200 && farEdge > far * .9);
            check.accept("a far name is smaller than a near one, " + far + " and " + near, far > 50 && far < near * .8);
        } finally {
            context.runOnClient(c -> c.options.fov().set(fov));
            run("fill 8 142 -24 8 160 24 air");
        }
    }

    /** Light pixels of one name, that many times its depth to the right of the middle. */
    private int light(String picture, double aside, double depth) {
        WorldShapes.Handle name = client(() -> {
            var eye = Minecraft.getInstance().player.getEyePosition();
            return service(WorldShapes.class).add(List.of(new Shape.Label(new Vec3(eye.x + depth, eye.y + depth * .3,
                    eye.z + depth * aside), "Citrine Gemstone Collector 0%", 0xFFFFFFFF, true, true)));
        });
        context.waitTicks(5);
        SbuClientGameTest.frameShot(context, picture);
        context.runOnClient(c -> name.close());
        context.waitTicks(3);
        var file = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("screenshots").resolve(picture + ".png");
        try {
            var image = javax.imageio.ImageIO.read(file.toFile());
            int light = 0;
            // The names stand in the upper half, in the middle or left of it: the wall behind them is black there, and the
            // scoreboard on the right with its holiday snow is not counted.
            for (int y = image.getHeight() / 5; y < image.getHeight() * 9 / 20; y++) {
                for (int x = 0; x < image.getWidth() * 7 / 10; x++) {
                    int rgb = image.getRGB(x, y);
                    if ((rgb >> 16 & 255) > 220 && (rgb >> 8 & 255) > 220 && (rgb & 255) > 220) light++;
                }
            }
            return light;
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private void island(String mode, String area) {
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, mode, null));
            mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                    List.of(GameText.of("12/22/26 m12B"), GameText.of(" \u23E3 " + area))));
            mod.kernel().features().refresh();
        });
        context.waitTicks(20);
    }

    private <T> T service(Class<T> type) { return mod.kernel().services().get(type); }

    /** Up to 30 seconds: on a slow machine the server is many ticks behind after a picture. */
    private void until(BooleanSupplier done) {
        long end = System.nanoTime() + 30_000_000_000L;
        while (!client(done::getAsBoolean) && System.nanoTime() < end) context.waitTicks(2);
    }

    private <T> T client(Supplier<T> read) { return context.computeOnClient(c -> read.get()); }

    private void run(String command) { world.getServer().runCommand(command); }
}
