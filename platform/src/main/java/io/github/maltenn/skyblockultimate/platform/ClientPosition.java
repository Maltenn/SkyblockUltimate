package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Digging;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.PlayerVitals;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.lang.ref.WeakReference;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.slf4j.LoggerFactory;

final class ClientPosition implements PlayerPosition {
    private static final Identifier SPRINT = Identifier.withDefaultNamespace("sprinting");
    private boolean failed;
    private boolean vitalsFailed;
    private WeakReference<Object> lastPlayer = new WeakReference<>(null);
    private long life;
    private boolean targetFailed;

    private boolean aimFailed;

    @Override
    public boolean aimAvailable() {
        return !aimFailed;
    }

    @Override
    public Optional<Vec3> aim(double reach) {
        if (aimFailed || !Double.isFinite(reach)) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            var camera = client.getCameraEntity();
            if (client.player == null || camera == null || client.level == null) return Optional.empty();
            var hit = camera.pick(Math.clamp(reach, 1, 48), 1.0f, false);
            if (hit.getType() != HitResult.Type.BLOCK) return Optional.empty();
            var point = hit.getLocation();
            return Optional.of(new Vec3(point.x(), point.y(), point.z()));
        } catch (RuntimeException | LinkageError e) {
            aimFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Block aim disabled", e);
            return Optional.empty();
        }
    }

    @Override
    public boolean targetAvailable() {
        return !targetFailed;
    }

    @Override
    public Optional<TargetBlock> target() {
        if (targetFailed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            if (client.level == null || !(client.hitResult instanceof BlockHitResult hit)
                    || hit.getType() != HitResult.Type.BLOCK) return Optional.empty();
            var pos = hit.getBlockPos();
            var state = client.level.getBlockState(pos);
            if (state.isAir()) return Optional.empty();
            String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            return Optional.of(new TargetBlock(id, new Vec3(pos.getX(), pos.getY(), pos.getZ())));
        } catch (RuntimeException | LinkageError e) {
            targetFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Crosshair block read disabled", e);
            return Optional.empty();
        }
    }

    @Override
    public Optional<Digging> digging() {
        return DigTimer.read();
    }

    @Override
    public Optional<Arrival> arrival() {
        return ArrivalHook.read();
    }

    @Override
    public Optional<Look> look() {
        if (failed) return Optional.empty();
        try {
            var player = Minecraft.getInstance().player;
            return player == null ? Optional.empty() : Optional.of(new Look(player.getYRot(), player.getXRot()));
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Player look disabled", e);
            return Optional.empty();
        }
    }

    @Override
    public Optional<PlayerVitals> vitals() {
        if (vitalsFailed) return Optional.empty();
        try {
            var player = Minecraft.getInstance().player;
            if (player == null) return Optional.empty();
            if (!lastPlayer.refersTo(player)) {
                lastPlayer = new WeakReference<>(player);
                life++;
            }
            boolean underwater = player.isUnderWater();
            boolean protectedAir = underwater && (player.isCreative() || player.isSpectator()
                    || player.hasEffect(MobEffects.WATER_BREATHING) || player.hasEffect(MobEffects.CONDUIT_POWER));
            return Optional.of(new PlayerVitals(player.getHealth(), player.getMaxHealth(), player.getAbsorptionAmount(),
                    player.getAirSupply(), player.getMaxAirSupply(), underwater, protectedAir, life));
        } catch (RuntimeException | LinkageError e) {
            vitalsFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Player vitals disabled", e);
            return Optional.empty();
        }
    }

    private boolean levelFailed;

    @Override
    public OptionalInt experienceLevel() {
        if (levelFailed) return OptionalInt.empty();
        try {
            var player = Minecraft.getInstance().player;
            return player == null ? OptionalInt.empty() : OptionalInt.of(player.experienceLevel);
        } catch (RuntimeException | LinkageError e) {
            levelFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Experience level read disabled", e);
            return OptionalInt.empty();
        }
    }

    private boolean blindFailed;
    private boolean sneakFailed;
    private boolean groundFailed;

    @Override
    public boolean onGround() {
        if (groundFailed) return false;
        try {
            var player = Minecraft.getInstance().player;
            return player != null && player.onGround();
        } catch (RuntimeException | LinkageError e) {
            groundFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Ground read disabled", e);
            return false;
        }
    }

    @Override
    public boolean sneaking() {
        if (sneakFailed) return false;
        try {
            var player = Minecraft.getInstance().player;
            return player != null && player.isShiftKeyDown();
        } catch (RuntimeException | LinkageError e) {
            sneakFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Sneak read disabled", e);
            return false;
        }
    }

    @Override
    public boolean blinded() {
        if (blindFailed) return false;
        try {
            var player = Minecraft.getInstance().player;
            return player != null && (player.hasEffect(MobEffects.BLINDNESS) || player.hasEffect(MobEffects.DARKNESS));
        } catch (RuntimeException | LinkageError e) {
            blindFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Blindness read disabled", e);
            return false;
        }
    }

    private boolean biomeFailed;

    @Override
    public Optional<String> biome() {
        if (biomeFailed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            if (client.player == null || client.level == null) return Optional.empty();
            return client.level.getBiome(client.player.blockPosition()).unwrapKey().map(key -> key.identifier().toString());
        } catch (RuntimeException | LinkageError e) {
            biomeFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Biome read disabled", e);
            return Optional.empty();
        }
    }

    private boolean waterFailed;
    private boolean bobberFailed;

    @Override
    public Optional<Vec3> bobber() {
        if (bobberFailed) return Optional.empty();
        try {
            var player = Minecraft.getInstance().player;
            var hook = player == null ? null : player.fishing;
            return hook == null || hook.isRemoved() ? Optional.empty()
                    : Optional.of(new Vec3(hook.getX(), hook.getY(), hook.getZ()));
        } catch (RuntimeException | LinkageError e) {
            bobberFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Bobber position read disabled", e);
            return Optional.empty();
        }
    }

    @Override
    public boolean inWater() {
        if (waterFailed) return false;
        try {
            var player = Minecraft.getInstance().player;
            return player != null && player.isInWater();
        } catch (RuntimeException | LinkageError e) {
            waterFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Water read disabled", e);
            return false;
        }
    }

    @Override
    public OptionalDouble walkSpeed() {
        if (failed) return OptionalDouble.empty();
        try {
            var player = Minecraft.getInstance().player;
            if (player == null) return OptionalDouble.empty();
            var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed == null) return OptionalDouble.empty();
            var sprint = speed.getModifier(SPRINT);
            // Vanilla sprint multiplies the total, so undo it without changing the attribute.
            double walk = speed.getValue() / (sprint == null ? 1 : 1 + sprint.amount());
            return OptionalDouble.of(Math.round(walk * 1000));
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Player speed disabled", e);
            return OptionalDouble.empty();
        }
    }

    @Override
    public boolean available() {
        return !failed;
    }

    @Override
    public Optional<Vec3> feet() {
        if (failed) return Optional.empty();
        try {
            var player = Minecraft.getInstance().player;
            if (player == null) return Optional.empty();
            var p = player.position();
            return Optional.of(new Vec3(p.x(), p.y(), p.z()));
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Player position disabled", e);
            return Optional.empty();
        }
    }
}
