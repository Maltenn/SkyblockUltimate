package io.github.maltenn.skyblockultimate.platform;

import com.mojang.authlib.GameProfile;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.ClearView;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Spot;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.world.entity.Entity;

/** What a puzzle room leaves undrawn: other players, titles a card shows, particles under a mark; and a sliding mark. */
final class RoomCleanupGameTest {
    private static final Id DANCE = Id.of("world.rift_dance");
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    RoomCleanupGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        float pitch = context.computeOnClient(c -> c.player.getXRot());
        WorldShapeRenderer.drawAnywhere = true;
        context.runOnClient(c -> {
            c.player.setXRot(10);
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "rift", "The Rift"));
            area("Mirrorverse");
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
        try {
            titles();
            players();
            particles();
            eyes();
            slide();
        } finally {
            WorldShapeRenderer.drawAnywhere = anywhere;
            context.runOnClient(c -> {
                c.player.setXRot(pitch);
                area("Wyld Woods");
                mod.session().accept(previous.orElse(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
                mod.kernel().features().refresh();
                c.gui.hud.clearTitles();
            });
            context.waitTicks(10);
        }
    }

    private void area(String name) {
        mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 " + name))));
    }

    private void titles() {
        check.accept("the title hook is in place", RenderLimitHook.titleHookApplied());
        title("Sneak + Jump!");
        context.waitTicks(20);
        check.accept("the Dance card shows", context.computeOnClient(c -> mod.hud().runtime().onScreen(DANCE)));
        check.accept("a move on the card has no title", hides("Sneak + Jump!"));
        context.takeScreenshot("sbu-dance-title-hidden");
        title("The server restarts soon");
        context.waitTicks(10);
        check.accept("any other title stays", !hides("The server restarts soon"));
        context.takeScreenshot("sbu-dance-other-title");
        context.runOnClient(c -> {
            area("Wyld Woods");
            c.gui.hud.clearTitles();
        });
        context.waitTicks(10);
        check.accept("outside the Mirrorverse every title stays", !hides("Sneak + Jump!"));
    }

    private boolean hides(String text) {
        return context.computeOnClient(c -> RenderLimitHook.hidesTitle(Component.literal(text), null));
    }

    private void title(String text) {
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().connection
                .send(new ClientboundSetTitleTextPacket(Component.literal(text))));
    }

    private static RemotePlayer player(ClientLevel level, int id, UUID uuid, String name, net.minecraft.world.phys.Vec3 at) {
        var player = new RemotePlayer(level, new GameProfile(uuid, name));
        player.setId(id);
        player.snapTo(at.x, at.y, at.z, 0, 0);
        player.setOldPosAndRot();
        level.addEntity(player);
        return player;
    }

    private void players() {
        var made = context.computeOnClient(c -> {
            var me = c.player;
            var ahead = me.position().add(me.getLookAngle().multiply(1, 0, 1).normalize().scale(4));
            var side = me.getLookAngle().multiply(1, 0, 1).normalize().yRot((float) Math.PI / 2);
            var list = new ArrayList<Entity>();
            list.add(player(c.level, 1_100_001, new UUID(0x4000L, 1), "Stranger", ahead.add(side.scale(1.5))));
            list.add(player(c.level, 1_100_002, new UUID(0x4000L, 2), "Friend", ahead));
            list.add(player(c.level, 1_100_003, new UUID(0x2000L, 3), "Shopkeeper", ahead.add(side.scale(-1.5))));
            list.add(player(c.level, 1_100_004, new UUID(0x4000L, 4), "Outside", ahead.add(side.scale(-12))));
            return list;
        });
        context.waitTicks(10);
        context.takeScreenshot("sbu-room-players-before");
        var handle = context.computeOnClient(c -> {
            var p = c.player.position();
            var room = new Box(new Vec3(p.x - 8, p.y - 2, p.z - 8), new Vec3(p.x + 8, p.y + 4, p.z + 8));
            return mod.services().renderLimits().apply(Limits.of(Local.players(room, Set.of("Friend"))));
        });
        context.waitTicks(10);
        check.accept("the stranger in the room is not drawn, the party member, the NPC and who is outside are "
                + drawn(made), drawn(made).equals(List.of(false, true, true, true)));
        context.takeScreenshot("sbu-room-players-after");
        context.runOnClient(c -> handle.close());
        context.waitTicks(10);
        check.accept("everyone is back afterwards", !drawn(made).contains(false));
        context.runOnClient(c -> made.forEach(e -> c.level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED)));
    }

    private List<Boolean> drawn(List<Entity> made) {
        return context.computeOnClient(c -> made.stream().map(RenderLimitHook::mayRender).toList());
    }

    private void particles() {
        var at = context.computeOnClient(c -> c.player.position());
        var handle = context.computeOnClient(c -> mod.services().renderLimits().apply(Limits.of(Local.particles(
                Set.of(new Spot(new Vec3(at.x, at.y, at.z), 3, Set.of("minecraft:firework")))))));
        context.waitTicks(10);
        check.accept("only the marked particles near the mark go", context.computeOnClient(c ->
                !RenderLimitHook.mayCreate(ParticleTypes.FIREWORK, at.x + 1, at.y, at.z)
                        && RenderLimitHook.mayCreate(ParticleTypes.FIREWORK, at.x + 4, at.y, at.z)
                        && RenderLimitHook.mayCreate(ParticleTypes.FLAME, at.x + 1, at.y, at.z)));
        context.runOnClient(c -> handle.close());
        context.waitTicks(10);
        check.accept("and come back", context.computeOnClient(c ->
                RenderLimitHook.mayCreate(ParticleTypes.FIREWORK, at.x + 1, at.y, at.z)));
    }

    private void eyes() {
        var original = context.computeOnClient(c -> c.options.getCameraType());
        var limits = mod.services().renderLimits();
        var dye = context.computeOnClient(c -> limits.clearView(new ClearView(Set.of("minecraft:bubble"), 2)));
        var close = context.computeOnClient(c -> limits.clearView(ClearView.allExcept(Set.of("minecraft:crit"), 1.5)));
        try {
            context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(10);
            context.runOnClient(c -> {
                var at = c.gameRenderer.mainCamera().position();
                check.accept("first person keeps far flames, exceptions and unknown positions",
                        !RenderLimitHook.mayCreate(ParticleTypes.FLAME, at.x + 1, at.y, at.z)
                        && RenderLimitHook.mayCreate(ParticleTypes.FLAME, at.x + 1.75, at.y, at.z)
                        && RenderLimitHook.mayCreate(ParticleTypes.CRIT, at.x + 1, at.y, at.z)
                        && RenderLimitHook.mayCreate(ParticleTypes.FLAME));
                check.accept("dye reaches farther", !RenderLimitHook.mayCreate(ParticleTypes.BUBBLE,
                        at.x + 1.75, at.y, at.z) && RenderLimitHook.mayCreate(ParticleTypes.BUBBLE,
                        at.x + 4, at.y, at.z));

                // A raw rule deliberately hides a watched type to exercise both observation hooks.
                var particles = mod.kernel().services().get(Particles.class);
                var events = mod.kernel().events();
                var owner = Id.of("test.eyes");
                var ids = Set.of("minecraft:flame");
                var sent = new ArrayList<ParticleSent>();
                var seen = new ArrayList<ParticleSeen>();
                var packets = particles.watchSent(ids);
                var creations = particles.watch(ids);
                var first = events.subscribe(owner, ParticleSent.class, EventPriority.NORMAL, sent::add);
                var second = events.subscribe(owner, ParticleSeen.class, EventPriority.NORMAL, seen::add);
                try {
                    long before = RenderLimitHook.eyeParticles();
                    c.player.connection.handleParticleEvent(new ClientboundLevelParticlesPacket(
                            ParticleTypes.FLAME, true, true, at.x + 1, at.y, at.z, 0f, 0f, 0f, 0f, 0));
                    check.accept("both observers receive a hidden flame", sent.size() == 1 && seen.size() == 1
                            && RenderLimitHook.eyeParticles() == before + 1);
                } finally {
                    second.close();
                    first.close();
                    creations.close();
                    packets.close();
                }
            });
            context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            context.waitTicks(2);
            check.accept("third person keeps both distances and dye", context.computeOnClient(c -> {
                var at = c.gameRenderer.mainCamera().position();
                return RenderLimitHook.mayCreate(ParticleTypes.FLAME, at.x + 1, at.y, at.z)
                        && RenderLimitHook.mayCreate(ParticleTypes.FLAME, at.x + 4, at.y, at.z)
                        && RenderLimitHook.mayCreate(ParticleTypes.BUBBLE, at.x + 1, at.y, at.z);
            }));
            var around = context.computeOnClient(c -> limits.clearView(ClearView.aroundPlayer(Set.of("minecraft:sweep_attack"), 3)));
            context.waitTicks(10);
            check.accept("armor particles go around the body in third person", context.computeOnClient(c -> {
                var at = c.player.getEyePosition();
                around.close();
                return !RenderLimitHook.mayCreate(ParticleTypes.SWEEP_ATTACK, at.x + 2, at.y, at.z)
                        && RenderLimitHook.mayCreate(ParticleTypes.SWEEP_ATTACK, at.x + 4, at.y, at.z)
                        && RenderLimitHook.mayCreate(ParticleTypes.FLAME, at.x + 2, at.y, at.z);
            }));
        } finally {
            context.runOnClient(c -> {
                close.close();
                dye.close();
                c.options.setCameraType(original);
            });
        }
        context.waitTicks(10);
        check.accept("closed rules restore particles", context.computeOnClient(c -> {
            var at = c.gameRenderer.mainCamera().position();
            return RenderLimitHook.mayCreate(ParticleTypes.BUBBLE, at.x + 1, at.y, at.z);
        }));
    }

    private void slide() {
        long failures = WorldShapeRenderer.failures(), frames = WorldShapeRenderer.frames();
        var handle = context.computeOnClient(c -> {
            var me = c.player;
            var ahead = me.position().add(me.getLookAngle().multiply(1, 0, 1).normalize().scale(4));
            var from = Box.block((int) Math.floor(ahead.x), (int) Math.floor(ahead.y), (int) Math.floor(ahead.z));
            var to = new Box(from.min().add(0, 2, 0), from.max().add(0, 2, 0));
            // Slow enough to be caught halfway on any machine: ease-out covers most of it early.
            return mod.services().worldShapes().add(List.of(new Shape.Outline(from, 0x60FFFFFF, false, false),
                    new Shape.Outline(to, 0x60FFFFFF, false, false),
                    new Shape.Slide(from, to, System.currentTimeMillis(), 20_000, 0xC055D8F0, true)));
        });
        context.waitTicks(20);
        SbuClientGameTest.frameShot(context, "sbu-slide-moving");
        check.accept("a sliding mark draws", WorldShapeRenderer.failures() == failures
                && WorldShapeRenderer.frames() > frames);
        context.runOnClient(c -> handle.close());
    }
}
