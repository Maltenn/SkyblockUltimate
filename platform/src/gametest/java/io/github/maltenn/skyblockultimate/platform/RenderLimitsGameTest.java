package io.github.maltenn.skyblockultimate.platform;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Clutter;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.FishingFocus;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.NightVision;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stale;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.StatusIcons;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.TreeDebris;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Items;

/** Render limits on real entities, effects and sounds: what a rule names is not drawn, the rest is, and a broken rule draws all. */
final class RenderLimitsGameTest {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private int nextId = 1_300_000;

    RenderLimitsGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    /** One limit with a rule in it; everything else draws. */
    private static final class Rule {
        FishingFocus focus = FishingFocus.NONE;
        Clutter clutter = Clutter.NONE;
        StatusIcons icons = StatusIcons.NONE;
        TreeDebris trees = TreeDebris.NONE;
        NightVision vision = NightVision.NONE;
        Stale stale = Stale.NONE;
        Local local = Local.NONE;

        Limits limits() {
            var n = Limits.NONE;
            return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false, focus, n.otherHooks(),
                    n.distances(), n.particles(), n.dying(), clutter, n.fire(), icons, n.lava(), trees, n.props(), n.endScene(),
                    n.armor(), vision, stale, n.sky(), local);
        }
    }

    void run() {
        float[] look = context.computeOnClient(c -> new float[] {c.player.getYRot(), c.player.getXRot()});
        context.runOnClient(c -> {
            c.player.setYRot(0);
            c.player.setXRot(10);
        });
        try {
            check.accept("the hooks are in place", client(() -> !RenderLimitHook.failed() && RenderLimitHook.entityHookApplied()
                    && RenderLimitHook.soundHookApplied() && RenderLimitHook.nightVisionHookApplied()
                    && RenderLimitHook.statusIconListHookApplied() && RenderLimitHook.treeDebrisAvailable()));
            trees();
            axeGhosts();
            clutter();
            staleTags();
            flashStands();
            nightVision();
            fullBright();
            icons();
            fishingSounds();
            broken();
        } finally {
            world.getServer().runCommand("kill @e[tag=sbu_limits]");
            world.getServer().runCommand("effect clear @a");
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                c.player.setYRot(look[0]);
                c.player.setXRot(look[1]);
            });
            context.waitTicks(5);
        }
    }

    private void with(Consumer<Rule> rule, Runnable steps) {
        var set = new Rule();
        rule.accept(set);
        var handle = context.computeOnClient(c -> limits().apply(set.limits()));
        try {
            context.waitTicks(6); // the plan is made every five ticks
            steps.run();
        } finally {
            context.runOnClient(c -> handle.close());
            context.waitTicks(6);
        }
    }

    private RenderLimits limits() {
        return mod.services().renderLimits();
    }

    /** Two scaled logs (one flat, one turned), a full turned stone and a log lying in front of the player. */
    private void trees() {
        world.getServer().runCommand("execute at @p run fill ~-3 ~ ~2 ~3 ~3 ~6 air");
        display("oak_log", -1.5, 0, .5f);
        display("oak_log", -.5, 30, .5f);
        display("stone", .5, 0, .5f);
        waitForDisplays(3);
        var logs = Set.of("oak_log");
        long before = client(() -> limits().treeDebrisHidden());
        check.accept("without a rule all are drawn", displays().equals(List.of(true, true, true)));
        with(r -> r.trees = new TreeDebris(true, false, logs), () -> {
            check.accept("breaking blocks of trees go, others stay " + displays(), displays().equals(List.of(false, true, true)));
            check.accept("the game itself skipped it", client(() -> limits().treeDebrisHidden()) == before + 1);
            context.takeScreenshot("sbu-limits-trees");
        });
        with(r -> r.trees = new TreeDebris(false, true, logs), () -> {
            check.accept("turned ones go by the other rule " + displays(), displays().equals(List.of(true, false, true)));
            check.accept("each is counted once", client(() -> limits().treeDebrisHidden()) == before + 2);
        });
        check.accept("afterwards all are drawn", displays().equals(List.of(true, true, true)));
        world.getServer().runCommand("kill @e[tag=sbu_limits]");
        waitForDisplays(0);
    }

    /** With only the axe's ghosts hidden, a turned log near a throw goes and one without a throw stays. */
    private void axeGhosts() {
        display("oak_log", -.5, 30, .5f);
        waitForDisplays(1);
        with(r -> r.trees = new TreeDebris(false, false, Set.of("oak_log"), true, false, Set.of("TREECAPITATOR_AXE")), () -> {
            check.accept("a turned log without a throw stays", displays().equals(List.of(true)));
            context.runOnClient(c -> {
                var hand = c.player.getMainHandItem();
                c.player.setItemInHand(InteractionHand.MAIN_HAND, SbuClientGameTest.skyblockItem(Items.DIAMOND_AXE, "TREECAPITATOR_AXE", "Treecapitator"));
                c.player.connection.handleParticleEvent(new ClientboundLevelParticlesPacket(ParticleTypes.WAX_ON, false, false,
                        c.player.getX(), c.player.getY(), c.player.getZ(), 0f, 0f, 0f, 1f, 2));
                c.player.setItemInHand(InteractionHand.MAIN_HAND, hand);
            });
            display("oak_log", .5, 30, .5f);
            waitForDisplays(2);
            check.accept("one that comes after a throw goes " + displays(), displays().equals(List.of(true, false)));
        });
        world.getServer().runCommand("kill @e[tag=sbu_limits]");
        waitForDisplays(0);
    }

    private void display(String block, double x, float pitch, float scale) {
        world.getServer().runCommand("execute at @p run summon block_display ~" + x + " ~1 ~4 {Tags:[\"sbu_limits\"],Rotation:[0f," + pitch
                + "f],block_state:{id:\"minecraft:" + block + "\"},transformation:{translation:[0f,0f,0f],scale:[" + scale + "f,"
                + scale + "f," + scale + "f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}");
    }

    private List<Display.BlockDisplay> found() {
        var out = new ArrayList<Display.BlockDisplay>();
        for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
            if (entity instanceof Display.BlockDisplay display && display.distanceTo(Minecraft.getInstance().player) < 12) out.add(display);
        }
        out.sort(java.util.Comparator.comparingDouble(Entity::getX));
        return out;
    }

    private void waitForDisplays(int count) {
        check.accept(count + " displays are there", until(() -> found().size() == count
                && found().stream().allMatch(d -> d.renderState() != null && !d.getBlockState().isAir())));
    }

    private List<Boolean> displays() {
        return client(() -> found().stream().map(RenderLimitHook::mayRender).toList());
    }

    private void clutter() {
        var at = client(() -> Minecraft.getInstance().player.position().add(0, 0, 4));
        var made = context.computeOnClient(c -> {
            var list = new ArrayList<Entity>();
            for (var type : List.of(EntityTypes.LIGHTNING_BOLT, EntityTypes.EXPERIENCE_ORB, EntityTypes.FALLING_BLOCK, EntityTypes.PIG)) {
                list.add(add(type.create(c.level, EntitySpawnReason.COMMAND), at.x, at.y, at.z));
            }
            return list;
        });
        // Bolts and sparks last a few ticks: only the question is asked of them.
        for (int i = 0; i < 3; i++) {
            int only = i;
            with(r -> r.clutter = new Clutter(only == 2, only == 0, false, only == 1), () -> {
                var drawn = client(() -> made.stream().map(RenderLimitHook::mayRender).toList());
                var want = new ArrayList<>(List.of(true, true, true, true));
                want.set(only, false);
                check.accept("only the kind the rule names goes " + drawn, drawn.equals(want));
            });
        }
        long hidden = client(() -> limits().stats().clutterHidden());
        check.accept("they are counted", hidden >= 3);
        check.accept("and drawn again afterwards", client(() -> made.stream().allMatch(RenderLimitHook::mayRender)));
        remove(made);
    }

    /** A label whose mob is gone, and an NPC model whose label is gone. */
    private void staleTags() {
        var at = client(() -> Minecraft.getInstance().player.position().add(0, 0, 4));
        var made = context.computeOnClient(c -> {
            var list = new ArrayList<Entity>();
            list.add(add(EntityTypes.PIG.create(c.level, EntitySpawnReason.COMMAND), at.x - 2, at.y, at.z));
            list.add(add(label("Lost"), at.x - 2, at.y + 1, at.z));
            nextId += 10;
            list.add(add(EntityTypes.PIG.create(c.level, EntitySpawnReason.COMMAND), at.x, at.y, at.z));
            list.add(add(label("Kept"), at.x, at.y + 1, at.z));
            nextId += 10;
            var npc = new RemotePlayer(c.level, new GameProfile(new UUID(0x2000L, 77), "Boss"));
            list.add(add(npc, at.x + 2, at.y, at.z));
            list.add(add(label("Boss"), at.x + 2, at.y + 2, at.z));
            nextId += 10;
            list.add(add(label("Hologram"), at.x + 4, at.y + 2, at.z));
            for (var entity : list) entity.setNoGravity(true);
            return list;
        });
        Supplier<List<Boolean>> drawn = () -> client(() -> List.of(made.get(1), made.get(3), made.get(4), made.get(6)).stream()
                .map(RenderLimitHook::mayRender).toList());
        with(r -> r.stale = new Stale(true, true, false, 20), () -> {
            context.waitTicks(30);
            check.accept("whole pairs are drawn " + drawn.get(), drawn.get().equals(List.of(true, true, true, true)));
            long before = client(() -> limits().staleHidden());
            remove(List.of(made.get(0), made.get(5)));
            check.accept("a moment after its mob a label is still drawn", drawn.get().equals(List.of(true, true, true, true)));
            check.accept("then what was left behind goes and the rest stays",
                    until(() -> limits().staleNow() == 2) && drawn.get().equals(List.of(false, true, false, true)));
            check.accept("two are counted", client(() -> limits().staleHidden()) == before + 2);
            context.takeScreenshot("sbu-limits-stale");
        });
        check.accept("without the rule they are back", drawn.get().equals(List.of(true, true, true, true))
                && client(() -> limits().staleNow()) == 0);
        remove(made);
    }

    /** Bare stands Hypixel dresses a moment later, seen for half a second. */
    private void flashStands() {
        with(r -> r.stale = new Stale(false, false, true, 20), () -> {
            var at = client(() -> Minecraft.getInstance().player.position().add(0, 0, 4));
            var made = context.computeOnClient(c -> {
                var list = new ArrayList<Entity>();
                list.add(add(new ArmorStand(c.level, at.x, at.y, at.z), at.x, at.y, at.z));
                var dressed = new ArmorStand(c.level, at.x, at.y, at.z);
                dressed.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(Items.STONE));
                list.add(add(dressed, at.x + 1, at.y, at.z));
                var named = new ArmorStand(c.level, at.x, at.y, at.z);
                named.setCustomName(Component.literal("Named"));
                list.add(add(named, at.x - 1, at.y, at.z));
                check.accept("a bare stand that just came is not drawn", !RenderLimitHook.mayRender(list.get(0)));
                check.accept("a dressed and a named one are", RenderLimitHook.mayRender(list.get(1)) && RenderLimitHook.mayRender(list.get(2)));
                return list;
            });
            check.accept("one that stays bare is drawn after a moment", until(() -> RenderLimitHook.mayRender(made.getFirst())));
            check.accept("not before", client(() -> made.getFirst().tickCount) >= 10);
            remove(made);
        });
    }

    private ArmorStand label(String text) {
        var stand = new ArmorStand(Minecraft.getInstance().level, 0, 0, 0);
        stand.setInvisible(true);
        stand.setCustomName(Component.literal(text));
        stand.setCustomNameVisible(true);
        return stand;
    }

    private Entity add(Entity entity, double x, double y, double z) {
        entity.setId(nextId++);
        entity.snapTo(x, y, z, 0, 0);
        entity.setOldPosAndRot();
        Minecraft.getInstance().level.addEntity(entity);
        return entity;
    }

    private void remove(List<Entity> made) {
        context.runOnClient(c -> made.forEach(e -> c.level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED)));
        context.waitTick();
    }

    private void nightVision() {
        check.accept("without the effect nothing is shown", client(() -> limits().nightVisionShown()) == -1);
        with(r -> r.vision = new NightVision(40, "smooth", 5), () -> {
            context.waitTicks(3);
            check.accept("a rule alone gives no light", client(() -> limits().nightVisionShown()) == -1);
            world.getServer().runCommand("effect give @a night_vision 60 0 true");
            check.accept("the effect shines at the chosen strength", until(() -> limits().nightVisionShown() == 40));
            context.takeScreenshot("sbu-limits-night-vision");
            world.getServer().runCommand("effect clear @a");
            check.accept("without the effect it is dark at once", until(() -> limits().nightVisionShown() == -1));
            world.getServer().runCommand("effect give @a night_vision 3 0 true");
            check.accept("near its end it fades", until(() -> limits().nightVisionShown() > 0 && limits().nightVisionShown() < 24));
            check.accept("nobody else's effect counts", client(() -> RenderLimitHook.nightVision(null, 0, .7f)) == .7f);
        });
        world.getServer().runCommand("effect clear @a");
        world.getServer().runCommand("effect give @a night_vision 60 0 true");
        context.waitFor(c -> !c.player.getActiveEffects().isEmpty(), 100);
        check.accept("without a rule vanilla decides", client(() -> RenderLimitHook.nightVision(Minecraft.getInstance().player, 0, .7f)) == .7f
                && client(() -> limits().nightVisionShown()) == -1);
        world.getServer().runCommand("effect clear @a");
    }

    /** Presses the real key at night and measures the picture; the player's own brightness option must not move. */
    private void fullBright() {
        var enabled = Setting.toggle("performance.full_bright.enabled", false);
        double own = client(() -> Minecraft.getInstance().options.gamma().get());
        check.accept("the light hook applied", client(RenderLimitHook::fullBrightHookApplied));
        world.getServer().runCommand("time set midnight");
        context.waitTicks(10);
        double night = brightness("off");
        var key = client(() -> java.util.Arrays.stream(Minecraft.getInstance().options.keyMappings)
                .filter(k -> k.getName().equals("key.skyblockultimate.full_bright")).findFirst().orElseThrow());
        check.accept("the key starts without a button", client(key::isUnbound));
        context.runOnClient(c -> {
            key.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_F9));
            net.minecraft.client.KeyMapping.resetMapping();
        });
        try {
            context.getInput().pressKey(InputConstants.KEY_F9);
            check.accept("the key turns it on", until(() -> RenderLimitHook.bright() == 1)
                    && client(() -> mod.kernel().settings().get(enabled)));
            context.waitTicks(3);
            double bright = brightness("on");
            check.accept("the night is lit: " + night + " to " + bright, bright > night * 1.5);
            context.getInput().pressKey(InputConstants.KEY_F9);
            check.accept("the key turns it off", until(() -> RenderLimitHook.bright() == 0)
                    && !client(() -> mod.kernel().settings().get(enabled)));
            context.waitTicks(3);
            double after = brightness("after");
            check.accept("then it is as dark as before: " + night + " and " + after, Math.abs(after - night) < night * .1);
            check.accept("the player's own brightness is untouched",
                    client(() -> Minecraft.getInstance().options.gamma().get()) == own);
        } finally {
            context.runOnClient(c -> {
                key.setKey(InputConstants.UNKNOWN);
                net.minecraft.client.KeyMapping.resetMapping();
                mod.kernel().settings().set(enabled, false);
            });
            world.getServer().runCommand("time set noon");
        }
    }

    /** Average light of the lower half of the picture, 0 to 255: ground, not sky. */
    private double brightness(String name) {
        try {
            var image = javax.imageio.ImageIO.read(context.takeScreenshot("sbu-full-bright-" + name).toFile());
            long sum = 0;
            int count = 0;
            for (int y = image.getHeight() / 2; y < image.getHeight() * 4 / 5; y += 4) {
                for (int x = 0; x < image.getWidth(); x += 4, count++) {
                    int rgb = image.getRGB(x, y);
                    sum += (rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255);
                }
            }
            return sum / 3.0 / count;
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private void icons() {
        for (String effect : List.of("speed 600", "haste 5", "slowness 600", "jump_boost 600")) {
            String[] parts = effect.split(" ");
            world.getServer().runCommand("effect give @a " + parts[0] + " " + parts[1] + " 0 true");
        }
        context.waitFor(c -> c.player.getActiveEffects().size() == 4, 100);
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(3);
        check.accept("without a rule the inventory lists every effect", listed().equals(List.of("haste", "jump_boost", "slowness", "speed")));
        with(r -> r.icons = new StatusIcons(30, true, Set.of(), Set.of("jump_boost"), true), () -> {
            check.accept("long ones go, harmful, kept and ending ones stay " + listed(),
                    listed().equals(List.of("haste", "jump_boost", "slowness")));
            context.takeScreenshot("sbu-limits-effects");
        });
        with(r -> r.icons = new StatusIcons(0, false, Set.of("minecraft:slowness"), Set.of(), true), () ->
                check.accept("a named one goes " + listed(), listed().equals(List.of("haste", "jump_boost", "speed"))));
        with(r -> r.icons = new StatusIcons(0, false, Set.of("minecraft:slowness"), Set.of(), false), () ->
                check.accept("a rule for the HUD alone leaves the inventory", listed().size() == 4));
        check.accept("the player keeps every effect", client(() -> Minecraft.getInstance().player.getActiveEffects().size()) == 4);
        context.setScreen(() -> null);
        world.getServer().runCommand("effect clear @a");
    }

    private List<String> listed() {
        return client(() -> RenderLimitHook.listed(Minecraft.getInstance().player.getActiveEffects()).stream()
                .map(MobEffectInstance::getEffect).map(e -> BuiltInRegistries.MOB_EFFECT.getKey(e.value()).getPath()).sorted().toList());
    }

    private void fishingSounds() {
        var played = new ArrayList<String>();
        SoundEventListener engine = (sound, events, range, _) -> played.add(sound.getIdentifier().getPath());
        String splash = "minecraft:entity.fishing_bobber.splash";
        context.runOnClient(c -> c.getSoundManager().addListener(engine));
        try {
            with(r -> r.focus = new FishingFocus(Set.of(), 6, Set.of(splash), 0), () -> {
                long before = client(() -> limits().stats().soundsThinned());
                check.accept("somebody else's splash is silent, one's own and any other sound is heard " + played, client(() -> {
                    splash(40);
                    boolean silent = !played.contains("entity.fishing_bobber.splash");
                    splash(3);
                    return silent && played.contains("entity.fishing_bobber.splash");
                }));
                check.accept("it is counted", until(() -> limits().stats().soundsThinned() == before + 1));
            });
            with(r -> r.focus = new FishingFocus(Set.of(), 6, Set.of(splash), 60_000), () ->
                    check.accept("with a gap distant ones are heard now and then", client(() -> {
                        played.clear();
                        for (int i = 0; i < 3; i++) splash(40);
                        return played.stream().filter("entity.fishing_bobber.splash"::equals).count() == 1;
                    })));
            check.accept("without the rule all are heard", client(() -> {
                played.clear();
                for (int i = 0; i < 3; i++) splash(40);
                return played.stream().filter("entity.fishing_bobber.splash"::equals).count() == 3;
            }));
        } finally {
            context.runOnClient(c -> c.getSoundManager().removeListener(engine));
        }
    }

    private static void splash(double away) {
        var c = Minecraft.getInstance();
        c.getSoundManager().play(new SimpleSoundInstance(SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 1, 1,
                c.player.getRandom(), c.player.getX() + away, c.player.getY(), c.player.getZ()));
    }

    /** A rule that throws: every limit goes off for the session, and the picture stays whole. */
    private void broken() {
        display("oak_log", -.5, 0, .5f);
        waitForDisplays(1);
        world.getServer().runCommand("effect give @a night_vision 60 0 true");
        try {
            with(r -> {
                r.trees = new TreeDebris(true, true, Set.of("oak_log"));
                r.vision = new NightVision(40, "hold", 5);
                r.focus = new FishingFocus(Set.of(), 6, Set.of("minecraft:entity.fishing_bobber.splash"), 0);
                r.icons = new StatusIcons(0, false, Set.of("minecraft:night_vision"), Set.of(), true);
            }, () -> {
                check.accept("first the limits work", until(() -> limits().nightVisionShown() == 40)
                        && displays().equals(List.of(false)) && listed().isEmpty() && client(RenderLimitHook::filteringSounds));
                // No title is matched by this, it cannot even be read.
                with(r -> r.local = Local.titles(Set.of("(")), () -> {
                    check.accept("a rule that throws switches the limits off", client(RenderLimitHook::failed));
                    check.accept("everything is drawn again", displays().equals(List.of(true)) && client(() -> limits().nightVisionShown()) == -1
                            && listed().equals(List.of("night_vision")));
                    check.accept("every sound is heard", client(() -> !RenderLimitHook.filteringSounds()
                            && RenderLimitHook.mayPlay("minecraft:entity.fishing_bobber.splash", 9000, 0, 0)));
                    check.accept("features are told", until(() -> !limits().stats().available() && !limits().treeDebrisAvailable()
                            && !limits().nightVisionAvailable() && !limits().staleAvailable()));
                    long frame = client(() -> Minecraft.getInstance().level.getGameTime());
                    context.waitTicks(20);
                    check.accept("and the game goes on", client(() -> Minecraft.getInstance().level != null
                            && Minecraft.getInstance().level.getGameTime() > frame));
                    context.takeScreenshot("sbu-limits-failed");
                });
            });
        } finally {
            context.runOnClient(c -> repair());
            context.waitTicks(6);
        }
        check.accept("the next session has them again", client(() -> !RenderLimitHook.failed() && limits().stats().available()));
        world.getServer().runCommand("effect clear @a");
    }

    /** A failure lasts until the game restarts. The other sections still need the limits. */
    private static void repair() {
        try {
            var failed = RenderLimitHook.class.getDeclaredField("failed");
            failed.setAccessible(true);
            failed.setBoolean(null, false);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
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
