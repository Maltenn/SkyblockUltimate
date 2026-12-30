package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.world.WornQuietRegistry;
import io.github.maltenn.skyblockultimate.core.world.WornQuietRegistry.Wearer;
import io.github.maltenn.skyblockultimate.core.world.SoundQuietRegistry;
import io.github.maltenn.skyblockultimate.domain.world.MinedBlocks;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import io.github.maltenn.skyblockultimate.platform.item.ItemBridge;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import io.github.maltenn.skyblockultimate.platform.render.HeldItemHook;
import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.BlockChanges;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.BlockState;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import io.github.maltenn.skyblockultimate.api.world.EntityAttacked;
import io.github.maltenn.skyblockultimate.api.world.EntityUsed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import io.github.maltenn.skyblockultimate.platform.world.GameIds;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.slf4j.LoggerFactory;

/** Optional, read-only client hooks. Each fails independently. */
public final class WorldSignals implements Particles {
    private static WorldSignals current;
    private final Map<String, Integer> watched = new HashMap<>();
    private final Map<String, Integer> sent = new HashMap<>();
    private boolean sentFailed;
    private Consumer<ClientboundLevelParticlesPacket> packets;
    private final Kernel kernel;
    private final ItemBridge items;
    private final BooleanSupplier active;
    private final IntConsumer attacked;
    private final MinedBlocks mined;
    private boolean digFailed;
    private final Map<String, Integer> notes = new HashMap<>();
    private boolean soundFailed;
    private final SoundQuietRegistry quietRules = new SoundQuietRegistry();
    private final WornQuietRegistry worn = new WornQuietRegistry();
    private record Recent(String leggings, long seen) {}
    private final Map<Integer, Recent> recent = new HashMap<>();
    private WeakReference<ClientLevel> wornLevel = new WeakReference<>(null);
    private volatile boolean wornFailed;
    private volatile boolean quietFailed;
    private boolean changesFailed;
    private boolean attackFailed;
    private boolean clickFailed;
    private boolean menuClickFailed;
    private boolean entityFailed;
    private final Map<String, Integer> blocks = new HashMap<>();
    private ClientGround ground;
    private ClientTerrain terrain;
    private SoundHeard playing;
    private boolean suppressed;
    private VarHandle pitch;
    private VarHandle volume;
    private boolean particleFailed;
    private boolean useFailed;
    private boolean breakFailed;
    private int blockTick = -1;
    private InteractionHand blockHand;

    public static void menuClick(Player player, int slot, int button) {
        var hook = current;
        if (hook == null || hook.menuClickFailed || slot < 0) return;
        try {
            if (player == Minecraft.getInstance().player && hook.active.getAsBoolean()
                    && hook.kernel.events().hasSubscribers(MenuClick.class)
                    && player.containerMenu != player.inventoryMenu && slot < player.containerMenu.slots.size()
                    && player.containerMenu.getSlot(slot).container != player.getInventory()) {
                hook.kernel.events().post(new MenuClick(slot, button, System.currentTimeMillis()));
            }
        } catch (RuntimeException | LinkageError error) {
            hook.menuClickFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Menu click observations disabled", error);
        }
    }

    WorldSignals(Kernel kernel, ItemBridge items, BooleanSupplier active, IntConsumer attacked,
                 MinedBlocks mined) {
        this.kernel = kernel;
        this.items = items;
        this.active = active;
        this.attacked = attacked;
        this.mined = mined;
        mined.seesChanges(blockHookApplied());
        current = this;
        try {
            AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
                try {
                    if (!attackFailed && player == Minecraft.getInstance().player && active.getAsBoolean()) {
                        attacked.accept(entity.getId());
                        if (kernel.events().hasSubscribers(EntityAttacked.class)) {
                            var feet = new Vec3(entity.getX(), entity.getY(), entity.getZ());
                            kernel.events().post(new EntityAttacked(entity.getId(), feet, System.currentTimeMillis()));
                        }
                    }
                } catch (RuntimeException | LinkageError error) {
                    attackFailed = true;
                    LoggerFactory.getLogger("skyblockultimate").warn("Attack observations disabled", error);
                }
                return InteractionResult.PASS;
            });
        } catch (RuntimeException | LinkageError error) {
            attackFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Attack callback unavailable", error);
        }
        try {
            UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
                try {
                    if (!entityFailed && player == Minecraft.getInstance().player && active.getAsBoolean()
                            && kernel.events().hasSubscribers(EntityUsed.class)) {
                        var feet = entity.blockPosition();
                        var beside = List.of(blockId(level.getBlockState(feet.north())),
                                blockId(level.getBlockState(feet.east())),
                                blockId(level.getBlockState(feet.south())),
                                blockId(level.getBlockState(feet.west())));
                        kernel.events().post(new EntityUsed(entity.getId(),
                                new Vec3(entity.getX(), entity.getY(), entity.getZ()), beside,
                                System.currentTimeMillis()));
                    }
                } catch (RuntimeException | LinkageError error) {
                    entityFailed = true;
                    LoggerFactory.getLogger("skyblockultimate").warn("Entity clicks disabled", error);
                }
                return InteractionResult.PASS;
            });
        } catch (RuntimeException | LinkageError error) {
            entityFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Entity click callback unavailable", error);
        }
        try {
            // The first tick of digging a block. An instant break may come back before the tick ends.
            AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> {
                if (player == Minecraft.getInstance().player) dig(pos);
                return InteractionResult.PASS;
            });
        } catch (RuntimeException | LinkageError error) {
            LoggerFactory.getLogger("skyblockultimate").warn("Block attack callback unavailable", error);
        }
        try {
            UseItemCallback.EVENT.register((player, level, hand) -> use(player, hand, false));
            UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
                try {
                    if (!clickFailed && player == Minecraft.getInstance().player && active.getAsBoolean()
                            && kernel.events().hasSubscribers(BlockUsed.class)) {
                        boolean second = blockTick == player.tickCount && blockHand == InteractionHand.MAIN_HAND
                                && hand == InteractionHand.OFF_HAND;
                        blockTick = player.tickCount;
                        blockHand = hand;
                        if (!second) {
                            var pos = hit.getBlockPos();
                            var state = level.getBlockState(pos);
                            var other = state.getBlock() instanceof ChestBlock
                                    ? otherHalf(pos, state.getValue(ChestBlock.FACING), state.getValue(ChestBlock.TYPE))
                                    : Optional.<Vec3>empty();
                            kernel.events().post(new BlockUsed(blockId(state), corner(pos), System.currentTimeMillis(), other));
                        }
                    }
                } catch (RuntimeException | LinkageError error) {
                    clickFailed = true;
                    LoggerFactory.getLogger("skyblockultimate").warn("Block clicks disabled", error);
                }
                return use(player, hand, true);
            });
        } catch (RuntimeException | LinkageError e) {
            disableUse(e);
        }
        try {
            ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> {
                try {
                    if (!breakFailed && player == Minecraft.getInstance().player && active.getAsBoolean()
                            && kernel.events().hasSubscribers(BlockBroken.class)) {
                        String id = GameIds.of(state.getBlock());
                        kernel.events().post(new BlockBroken(id, new Vec3(pos.getX(), pos.getY(), pos.getZ()),
                                System.currentTimeMillis()));
                    }
                } catch (RuntimeException | LinkageError e) {
                    disableBreak(e);
                }
            });
        } catch (RuntimeException | LinkageError e) {
            disableBreak(e);
        }
    }

    /** Holding the button on one block, tick after tick, sends no further attack callback. */
    static void digTick(Minecraft client) {
        if (current != null && client.gameMode != null && client.gameMode.isDestroying()
                && client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            current.dig(hit.getBlockPos());
        }
    }

    private void dig(BlockPos pos) {
        if (digFailed || !mined.wanted()) return;
        try {
            if (active.getAsBoolean()) mined.digging(corner(pos), System.currentTimeMillis());
        } catch (RuntimeException | LinkageError error) {
            digFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Mined block observations disabled", error);
        }
    }

    private void disableBreak(Throwable error) {
        breakFailed = true;
        LoggerFactory.getLogger("skyblockultimate").warn("Block break observations disabled", error);
    }

    private InteractionResult use(Player player, InteractionHand hand, boolean block) {
        if (!block && player.level().isClientSide()) HeldItemHook.use(player, hand, items);
        try {
            if (!useFailed && player == Minecraft.getInstance().player && active.getAsBoolean()
                    && kernel.events().hasSubscribers(ItemUsed.class)) {
                // A block that passes through to item use produces two callbacks for one click.
                if (!block && blockTick == player.tickCount && blockHand == hand) return InteractionResult.PASS;
                if (block) {
                    blockTick = player.tickCount;
                    blockHand = hand;
                }
                items.read(player.getItemInHand(hand)).ifPresent(item -> {
                    var eye = player.getEyePosition();
                    var look = player.getLookAngle();
                    kernel.events().post(new ItemUsed(item, new Vec3(eye.x, eye.y, eye.z),
                            new Vec3(look.x, look.y, look.z), System.currentTimeMillis(), player.isShiftKeyDown()));
                });
            }
        } catch (RuntimeException | LinkageError e) {
            disableUse(e);
        }
        return InteractionResult.PASS;
    }

    public static boolean itemUseAvailable() {
        return current != null && !current.useFailed;
    }

    private void disableUse(Throwable error) {
        useFailed = true;
        LoggerFactory.getLogger("skyblockultimate").warn("Item observations disabled", error);
    }

    @Override
    public boolean available() {
        return !particleFailed && RenderLimitHook.particleHookApplied();
    }

    @Override
    public Set<String> watched() {
        return Set.copyOf(watched.keySet());
    }

    @Override
    public Subscription watch(Set<String> types) {
        return watch(watched, types);
    }

    /** Also hears about every change, while it reads. */
    void setGround(ClientGround source) { ground = source; }

    void setTerrain(ClientTerrain source) { terrain = source; }

    public interface BlockHookApplied {}

    static boolean blockHookApplied() {
        return BlockHookApplied.class.isAssignableFrom(ClientLevel.class);
    }

    boolean changesHeard() { return !changesFailed && blockHookApplied(); }

    BlockChanges blockChanges() {
        return new BlockChanges() {
            public boolean available() { return changesHeard(); }

            public Subscription watch(Set<String> ids) {
                return WorldSignals.watch(blocks, ids);
            }
        };
    }

    public static boolean watchingBlocks() {
        return current != null && !current.changesFailed && Minecraft.getInstance().isSameThread()
                && (!current.blocks.isEmpty() || current.mined.wanted() || current.ground != null && current.ground.wanted()
                || current.terrain != null && current.terrain.wanted())
                && current.active.getAsBoolean();
    }

    static Optional<Vec3> otherHalf(BlockPos pos, Direction facing, ChestType type) {
        return switch (type) {
            case SINGLE -> Optional.empty();
            case LEFT -> Optional.of(corner(pos.relative(facing.getClockWise())));
            case RIGHT -> Optional.of(corner(pos.relative(facing.getCounterClockWise())));
        };
    }

    private static Vec3 corner(BlockPos pos) {
        return new Vec3(pos.getX(), pos.getY(), pos.getZ());
    }

    private static String blockId(BlockState state) {
        return GameIds.of(state.getBlock());
    }

    public static void blockChange(BlockState before, BlockState after, BlockPos pos) {
        try {
            if (before == after || !watchingBlocks()) return;
            if (current.ground != null) current.ground.changed(after, pos);
            if (current.terrain != null) current.terrain.changed(before, after, pos);
            if (before.getBlock() == after.getBlock()) return;
            Vec3 at = corner(pos);
            boolean mining = current.mined.wanted() && current.mined.follows(at);
            if (!mining && current.blocks.isEmpty()) return;
            String from = blockId(before);
            String to = blockId(after);
            long now = System.currentTimeMillis();
            // First, so that a listener of both knows its own block before it sees the change.
            if (mining) current.mined.changed(from, to, at, now);
            if (current.blocks.containsKey(from) || current.blocks.containsKey(to)) {
                current.kernel.events().post(new BlockChanged(from, to, at, now));
            }
        } catch (RuntimeException | LinkageError error) {
            disableChanges(error);
        }
    }

    public static void disableChanges(Throwable error) {
        if (current == null || current.changesFailed) return;
        current.changesFailed = true;
        current.mined.seesChanges(false);
        LoggerFactory.getLogger("skyblockultimate").warn("Block changes disabled", error);
    }

    Sounds sounds() {
        return new Sounds() {
            @Override
            public void quietCurrent(SoundHeard play) {
                if (play != null && play == playing && !play.relative()) suppressed = true;
            }

            @Override
            public Subscription quiet(Map<String, Integer> rules) {
                return quietRules.add(rules);
            }

            @Override
            public Subscription quiet(Exact rule) {
                return quietRules.add(rule);
            }

            @Override
            public Subscription quiet(Level level) {
                return quietRules.add(level);
            }

            @Override
            public long quieted(Set<String> ids) {
                return quietRules.stopped(ids);
            }

            @Override
            public Subscription quietWorn(WornSource rule) {
                var handle = worn.add(rule);
                return () -> {
                    handle.close();
                    if (worn.isEmpty()) {
                        recent.clear();
                        wornLevel.clear();
                    }
                };
            }

            @Override
            public long quietedWorn(String leggings) {
                return worn.stopped(leggings);
            }

            @Override
            public boolean quietWornAvailable() {
                return !wornFailed && RenderLimitHook.soundHookApplied();
            }

            @Override
            public boolean quietAvailable() {
                return !quietFailed && RenderLimitHook.soundHookApplied();
            }

            @Override
            public boolean available() {
                return !soundFailed && RenderLimitHook.soundHookApplied();
            }

            @Override
            public Subscription watch(Set<String> ids) {
                return WorldSignals.watch(notes, ids);
            }

            @Override
            public Subscription watchAll() {
                return WorldSignals.watch(notes, Set.of("*"));
            }
        };
    }

    public static boolean quietWorn(SoundInstance sound) {
        WorldSignals hook = current;
        if (hook == null || hook.wornFailed) return false;
        var client = Minecraft.getInstance();
        if (!client.isSameThread() || hook.worn.isEmpty() || !hook.active.getAsBoolean()) return false;
        String id = sound.getIdentifier().toString();
        if (!hook.worn.wants(id)) return false;
        return hook.nearWearer(client, id, sound.getX(), sound.getY(), sound.getZ());
    }

    private boolean nearWearer(Minecraft client, String id, double x, double y, double z) {
        if (!wornLevel.refersTo(client.level)) {
            recent.clear();
            wornLevel = new WeakReference<>(client.level);
        }
        if (client.level == null || !WornQuietRegistry.centered(x, y, z)) return false;
        long now = System.nanoTime();
        recent.values().removeIf(entry -> now - entry.seen() >= 1_000_000_000L);
        var nearby = new ArrayList<Wearer>();
        for (var player : client.level.players()) {
            if (player.isSpectator() || player.distanceToSqr(x, y, z) > 16 * 16) continue;
            String item = items.read(player.getItemBySlot(EquipmentSlot.LEGS)).map(stack -> stack.id()).orElse("");
            if (worn.tracks(item)) {
                recent.put(player.getId(), new Recent(item, now));
            } else {
                // Trailing notes follow this player for a second, never their old position.
                Recent previous = recent.get(player.getId());
                if (previous == null) continue;
                item = previous.leggings();
            }
            nearby.add(new Wearer(item, player.getX(), player.getY(), player.getZ(), player == client.player));
        }
        return worn.blocks(id, x, y, z, nearby);
    }

    public static synchronized void disableWorn(Throwable error) {
        WorldSignals hook = current;
        if (hook == null || hook.wornFailed) return;
        hook.wornFailed = true;
        LoggerFactory.getLogger("skyblockultimate").warn("Worn sound filter disabled", error);
    }

    public static float playbackVolume(SoundInstance instance, float volume) {
        WorldSignals hook = current;
        if (hook == null || hook.quietFailed || !hook.quietRules.adjusting() || instance.isRelative()
                || !(instance instanceof AbstractSoundInstance sound) || !Minecraft.getInstance().isSameThread()
                || !hook.active.getAsBoolean()) return volume;
        try {
            hook.handles();
            return volume * hook.quietRules.gain(instance.getIdentifier().toString(), (float) hook.volume.get(sound),
                    (float) hook.pitch.get(sound));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            disableQuiet(error);
            return volume;
        }
    }

    private void handles() throws ReflectiveOperationException {
        if (pitch != null) return;
        var lookup = MethodHandles.privateLookupIn(AbstractSoundInstance.class, MethodHandles.lookup());
        volume = lookup.findVarHandle(AbstractSoundInstance.class, "volume", float.class);
        pitch = lookup.findVarHandle(AbstractSoundInstance.class, "pitch", float.class);
    }

    public static boolean quietPlay(SoundInstance instance) throws ReflectiveOperationException {
        WorldSignals hook = current;
        if (hook == null || hook.quietFailed || !Minecraft.getInstance().isSameThread()) return false;
        String id = instance.getIdentifier().toString();
        long now = System.nanoTime() / 1_000_000L;
        if (hook.quietRules.wantsExact(id) && instance instanceof AbstractSoundInstance sound) {
            hook.handles();
            if (!hook.quietRules.allowExact(id, (float) hook.volume.get(sound), (float) hook.pitch.get(sound), now)) {
                return true;
            }
        }
        return !hook.quietRules.allow(id, now);
    }

    public static synchronized void disableQuiet(Throwable error) {
        WorldSignals hook = current;
        if (hook == null || hook.quietFailed) return;
        hook.quietFailed = true;
        LoggerFactory.getLogger("skyblockultimate").warn("Sound quieting disabled", error);
    }

    // At play HEAD the sound is unresolved. The getters would dereference it and sample its RNG.
    public static boolean observeSound(SoundInstance instance) throws ReflectiveOperationException {
        WorldSignals hook = current;
        if (hook == null || hook.soundFailed || !Minecraft.getInstance().isSameThread()
                || hook.notes.isEmpty() || !(instance instanceof AbstractSoundInstance sound)) return false;
        String id = sound.getIdentifier().toString();
        if (!hook.notes.containsKey(id) && !hook.notes.containsKey("*")) return false;
        hook.handles();
        return sound(id, (float) hook.pitch.get(sound), (float) hook.volume.get(sound),
                sound.getX(), sound.getY(), sound.getZ(), sound.isRelative());
    }

    public static boolean sound(String id, float pitch, float volume, double x, double y, double z, boolean relative) {
        WorldSignals hook = current;
        if (hook != null && !hook.soundFailed && Minecraft.getInstance().isSameThread()
                && (hook.notes.containsKey(id) || hook.notes.containsKey("*")) && hook.active.getAsBoolean()) {
            // A listener may itself play a cue. Restore the outer decision even on failure.
            SoundHeard outer = hook.playing;
            boolean previous = hook.suppressed;
            try {
                hook.playing = new SoundHeard(id, pitch, volume, new Vec3(x, y, z), relative, System.currentTimeMillis());
                hook.suppressed = false;
                hook.kernel.events().post(hook.playing);
                return hook.suppressed;
            } finally {
                hook.playing = outer;
                hook.suppressed = previous;
            }
        }
        return false;
    }

    public static void disableSound(Throwable error) {
        if (current == null || current.soundFailed) return;
        current.soundFailed = true;
        LoggerFactory.getLogger("skyblockultimate").warn("Sound observations disabled", error);
    }

    private static Subscription watch(Map<String, Integer> watched, Set<String> types) {
        Set<String> keys = Set.copyOf(types);
        keys.forEach(key -> watched.merge(key, 1, Integer::sum));
        return new Subscription() {
            private boolean closed;

            @Override
            public void close() {
                if (closed) return;
                closed = true;
                keys.forEach(key -> watched.computeIfPresent(key, (k, n) -> n == 1 ? null : n - 1));
            }
        };
    }

    @Override
    public Subscription watchSent(Set<String> types) {
        return watch(sent, types);
    }

    @Override
    public boolean sentAvailable() {
        return !sentFailed && CaptureHooks.Applied.class.isAssignableFrom(ClientPacketListener.class);
    }

    /** Every particle packet, for the silent recording; null ends it. */
    static void listenPackets(Consumer<ClientboundLevelParticlesPacket> listener) {
        if (current != null) current.packets = listener;
    }

    /** RGB of a dust particle, -1 for every other kind. */
    public static int dustColor(ParticleOptions options) {
        if (!(options instanceof DustParticleOptions dust)) return -1;
        var color = dust.getColor();
        return Math.round(color.x() * 255) << 16 | Math.round(color.y() * 255) << 8 | Math.round(color.z() * 255);
    }

    public static void particleSent(ClientboundLevelParticlesPacket packet) {
        WorldSignals hook = current;
        if (hook == null) return;
        try {
            if (!Minecraft.getInstance().isSameThread() || hook.sentFailed || hook.sent.isEmpty() && hook.packets == null
                    || !hook.active.getAsBoolean()) return;
            if (hook.packets != null) hook.packets.accept(packet);
            if (hook.sent.isEmpty()) return;
            String type = GameIds.of(packet.particle().getType());
            if (hook.sent.containsKey(type)) {
                hook.kernel.events().post(new ParticleSent(type, new Vec3(packet.x(), packet.y(), packet.z()),
                        new Vec3(packet.xDist(), packet.yDist(), packet.zDist()), packet.count(),
                        packet.xMaxSpeed() == packet.yMaxSpeed() && packet.xMaxSpeed() == packet.zMaxSpeed()
                                ? packet.xMaxSpeed() : Float.NaN,
                        packet.alwaysShow() || packet.overrideLimiter(), System.currentTimeMillis(),
                        dustColor(packet.particle())));
            }
        } catch (RuntimeException | LinkageError error) {
            if (hook.sentFailed) return;
            hook.sentFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Particle packet observations disabled", error);
        }
    }

    public static void particle(ParticleOptions options, double x, double y, double z) {
        WorldSignals hook = current;
        if (hook == null || hook.particleFailed || hook.watched.isEmpty()) return;
        try {
            if (!Minecraft.getInstance().isSameThread() || !hook.active.getAsBoolean()) return;
            String type = GameIds.of(options.getType());
            if (hook.watched.containsKey(type)) {
                hook.kernel.events().post(new ParticleSeen(type, new Vec3(x, y, z), System.currentTimeMillis()));
            }
        } catch (RuntimeException | LinkageError e) {
            hook.particleFailed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Particle observations disabled", e);
        }
    }
}
