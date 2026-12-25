package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.render.EntityLookHook;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;

/** Flames on a burning mob and your own name in third person: each with its feature off, on and off again. */
final class EntityLooksGameTest {
    private static final Setting<Boolean> FIRE = Setting.toggle("performance.entity_fire.enabled", false);
    private static final Setting<Boolean> NAME = Setting.toggle("performance.own_name.enabled", false);
    private static final int ID = 1_300_101;
    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    EntityLooksGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        this.context = context;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        var view = context.computeOnClient(c -> c.options.getCameraType());
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", null));
                c.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                var cow = EntityTypes.COW.create(c.level, EntitySpawnReason.COMMAND);
                var at = c.player.position().add(c.player.getLookAngle().multiply(1, 0, 1).normalize().scale(4));
                cow.setId(ID);
                cow.setNoGravity(true);
                cow.snapTo(at.x, at.y, at.z, 0, 0);
                cow.setOldPosAndRot();
                cow.setSharedFlagOnFire(true);
                c.level.addEntity(cow);
            });
            set(false);
            check.accept("a burning mob has flames", burns());
            check.accept("vanilla leaves out your own name", !named(true));
            set(true);
            check.accept("no flames on a burning mob", !burns());
            check.accept("your own name shows in third person", named(true));
            check.accept("but not on the character in a menu", !named(false));
            context.waitTicks(3);
            context.takeScreenshot("sbu-entity-looks");
            context.runOnClient(c -> c.options.setCameraType(CameraType.FIRST_PERSON));
            check.accept("nor in first person", !named(true));
            context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            set(false);
            check.accept("both are back to vanilla", burns() && !named(true));
        } finally {
            context.runOnClient(c -> {
                c.options.setCameraType(view);
                c.level.removeEntity(ID, Entity.RemovalReason.DISCARDED);
                mod.kernel().settings().clearOverride(FIRE);
                mod.kernel().settings().clearOverride(NAME);
                mod.session().accept(previous.orElse(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
                mod.kernel().features().refresh();
            });
            context.waitTicks(5);
        }
    }

    private void set(boolean on) {
        context.runOnClient(c -> {
            mod.kernel().settings().override(FIRE, on);
            mod.kernel().settings().override(NAME, on);
            mod.kernel().features().refresh();
        });
        // A few frames, so the camera and the world are up to date.
        context.waitTicks(3);
    }

    private boolean burns() {
        return context.computeOnClient(c -> state(c, c.level.getEntity(ID)).displayFireAnimation);
    }

    private boolean named(boolean world) {
        return context.computeOnClient(c -> {
            EntityLookHook.world(world);
            try {
                return state(c, c.player).nameTag != null;
            } finally {
                EntityLookHook.world(false);
            }
        });
    }

    private static EntityRenderState state(Minecraft client, Entity entity) {
        return client.getEntityRenderDispatcher().extractEntity(entity, 1);
    }
}
