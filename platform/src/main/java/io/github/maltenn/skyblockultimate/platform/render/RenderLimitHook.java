package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.NightVision;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stale;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Spot;
import io.github.maltenn.skyblockultimate.platform.WorldSignals;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import io.github.maltenn.skyblockultimate.core.render.StaleLinks;
import io.github.maltenn.skyblockultimate.core.render.NightVisionRule;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.fog.FogRenderer;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Sky;
import net.minecraft.world.effect.MobEffects;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Armor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.EndScene;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Props;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.platform.item.ItemBridge;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Lava;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.renderer.fog.environment.LavaFogEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.BlockBursts;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Fire;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stats;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.StatusIcons;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.TreeDebris;
import io.github.maltenn.skyblockultimate.core.render.TreeDebrisShape;
import io.github.maltenn.skyblockultimate.core.render.AxeTrail;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.phys.AABB;
import it.unimi.dsi.fastutil.ints.Int2ByteOpenHashMap;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Block;
import io.github.maltenn.skyblockultimate.core.render.ArmorRule;
import io.github.maltenn.skyblockultimate.core.render.DyingLinks;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import io.github.maltenn.skyblockultimate.platform.world.FishingWatch;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The bridge between the render mixins and {@link RenderLimitRegistry} (architecture §18.2).
 * Rendering only: the mixins skip drawing an entity or creating a particle, nothing else. A few
 * times a second {@link #tick} plans which entity ids to skip; death checks run each frame
 * so they can catch the start of a short animation. Off the SkyBlock server, before {@link #install}, and after any failure, everything
 * is drawn.
 */
public final class RenderLimitHook {
    /** Implemented by the mixin targets, so {@code /sbu status} can tell whether the hooks applied. */
    public interface Applied {
    }

    /** Ticks between plans. */
    private static final int EVERY = 5;
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    private static RenderLimitRegistry registry;
    private static BooleanSupplier onSkyblock = () -> false;
    private static volatile Set<Integer> hidden = Set.of();
    private static volatile Limits limits = Limits.NONE;
    private static final Map<String, Long> LAST_PLAY = new HashMap<>();
    private static long ticks;
    private static final DyingLinks DYING = new DyingLinks();
    private static WeakReference<ClientLevel> renderWorld = new WeakReference<>(null);
    private static boolean hideDeaths;
    private static long dyingHidden;
    private static final int CLUTTER_CAP = 4096;
    private static final IntOpenHashSet COUNTED_STALE = new IntOpenHashSet(CLUTTER_CAP);
    private static final StaleLinks STALE = new StaleLinks(id -> first(COUNTED_STALE, id));
    private static final IntOpenHashSet STALE_IDS = new IntOpenHashSet(CLUTTER_CAP);
    private static final EquipmentSlot[] STAND_SLOTS = EquipmentSlot.values();
    private static Stale stale = Stale.NONE;
    private static boolean hideStale;
    private static long staleHidden;
    private static int staleNow;
    private static final IntOpenHashSet COUNTED = new IntOpenHashSet(CLUTTER_CAP + 1);
    private static boolean hideClutter;
    private static final int TREE_CAP = 4096;
    private static final Int2ByteOpenHashMap TREE_SHAPES = new Int2ByteOpenHashMap(TREE_CAP);
    private static final byte BREAK = 1;
    private static final byte RUNE = 2;
    private static final byte SEEN_HIDDEN = 4;
    private static final byte GHOST = 8;
    private static final AxeTrail TRAIL = new AxeTrail();
    private static ItemStack lastHand;
    private static boolean heldAxe;
    private static long axeTrailHidden;
    private static ClientboundLevelParticlesPacket whipPacket;
    private static long whipHidden;
    private static boolean whipFailed;
    private static final IntOpenHashSet UNRIDDEN = new IntOpenHashSet();
    private static boolean unriddenFailed;
    private static final Set<Block> TREE_BLOCKS = Collections.newSetFromMap(new IdentityHashMap<>());
    private static TreeDebris trees = TreeDebris.NONE;
    private static boolean hideTrees;
    private static Props props = Props.NONE;
    private static EndScene scene = EndScene.NONE;
    private static boolean cleanup;
    private static long propsHidden;
    private static long sceneHidden;
    private static final Int2ByteOpenHashMap VERDICTS = new Int2ByteOpenHashMap(CLUTTER_CAP);
    private static final IntOpenHashSet PROP_IDS = new IntOpenHashSet();
    private static final IntOpenHashSet KEEP_IDS = new IntOpenHashSet();
    /** What the watched item displays show: 1 nothing to hide, 2 always hidden, 3 hidden near the camera. */
    private static final Int2ByteOpenHashMap DISPLAYS = new Int2ByteOpenHashMap();
    private static final IntOpenHashSet COUNTED_PROPS = new IntOpenHashSet();
    private static final IntOpenHashSet COUNTED_SCENE = new IntOpenHashSet();
    private static final Set<EntityType<?>> KEEP_TYPES = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<Item> GROUND = Collections.newSetFromMap(new IdentityHashMap<>());
    private static ItemBridge items;
    private static long treeDebrisHidden;
    private static StatusIcons icons = StatusIcons.NONE;
    private static Set<MobEffect> hiddenIcons = Set.of();
    private static Set<MobEffect> keptIcons = Set.of();
    private static boolean iconsCleared;
    private static boolean hideFire;
    private static final IntOpenHashSet ARMOR_PLAYERS = new IntOpenHashSet(128);
    private static boolean hideArmor;
    private static int armorOpacity;
    private static boolean armorPreview;
    private static int selfId;
    private static int selfMask;
    private static int previewMask;
    private static int othersMask;
    private static float fireShift;
    private static int fireOpacity = 100;
    private static long clutterHidden;
    private static boolean failed;
    private static long planned;
    private static final Vec3[] EMPTY = new Vec3[0];
    private static volatile Vec3[] hiddenHooks = EMPTY;
    private static volatile Map<ParticleType<?>, String> particleIds = Map.of();
    private static long dropped;
    private static long thinned;
    private static long particlesSeen;
    private static long particlesDropped;
    private static long blockEffectsDropped;
    private static boolean blockFailed;

    public interface FlashApplied {}

    public interface LavaApplied {}
    public interface LavaFogApplied {}

    // Baking and section compilation may run off the client thread.
    private static volatile FluidModel lava;
    private static volatile int lavaArgb;
    private static volatile boolean clearFog;
    private static volatile boolean lavaDirty;
    private static long lastRebuild;
    private static boolean rebuilt;

    public static void installLava(FluidModel model) { lava = model; }
    public static FluidModel lavaModel() { return lavaArgb == 0 ? null : lava; }
    public static boolean clearLavaFog() { return clearFog; }

    public static boolean lavaHookApplied() {
        return !failed && lava != null && LavaApplied.class.isAssignableFrom(FluidStateModelSet.class);
    }

    public static boolean lavaFogHookApplied() {
        return !failed && LavaFogApplied.class.isAssignableFrom(LavaFogEnvironment.class);
    }

    public record LavaTint(BlockTintSource water) implements BlockTintSource {
        @Override
        public int color(BlockState state) {
            int color = lavaArgb;
            return biome(color) ? color | (water.color(state) & 0xffffff) : color;
        }

        @Override
        public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
            int color = lavaArgb;
            return biome(color) ? color | (water.colorInWorld(state, level, pos) & 0xffffff) : color;
        }

        private static boolean biome(int color) {
            // Water reserves RGB zero. All fixed tints have nonzero RGB.
            return color != 0 && (color & 0xffffff) == 0;
        }
    }

    private static void cacheLava(Lava rule) {
        clearFog = rule.clearFog() && lavaFogHookApplied();
        boolean see = rule.see() && lavaHookApplied();
        int rgb = switch (rule.tint()) {
            case "blue" -> 0x509aff;
            case "red" -> 0xff4030;
            case "ember" -> 0xff8028;
            // Zero means the water colour of the biome, so black becomes almost black.
            default -> rule.tint().startsWith("#") ? Math.max(1, Integer.parseInt(rule.tint().substring(1), 16)) : 0;
        };
        int next = see ? (((rule.opacity() * 255 + 50) / 100) << 24) | rgb : 0;
        if (next != lavaArgb) {
            lavaArgb = next;
            lavaDirty = true;
        }
    }

    static void requestRebuild() {
        lavaDirty = true;
    }

    // Even a quick reversal can leave newly built sections with the intermediate tint.
    private static void rebuildLava(Minecraft client) {
        if (client.level == null) {
            lavaDirty = false;
            return;
        }
        if (!lavaDirty) return;
        long now = System.nanoTime();
        if (rebuilt && now - lastRebuild < 2_000_000_000L) return;
        rebuilt = true;
        lastRebuild = now;
        lavaDirty = false;
        client.levelExtractor.allChanged();
    }

    public interface FireApplied {}
    public interface FrostApplied {}
    public interface FullBrightApplied {}
    public interface NightVisionApplied {}
    public interface CloudsApplied {}
    public interface SkyFogApplied {}
    public interface ArmorApplied {}
    public interface HeadsApplied {}
    public interface IconsApplied {}
    public interface IconListApplied {}

    public static boolean statusIconsHookApplied() {
        return !failed && IconsApplied.class.isAssignableFrom(Hud.class);
    }

    public static boolean statusIconListHookApplied() {
        return !failed && IconListApplied.class.isAssignableFrom(EffectsInInventory.class);
    }

    public static boolean armorHookApplied() {
        return !failed && ArmorApplied.class.isAssignableFrom(HumanoidArmorLayer.class);
    }

    public static boolean fireHookApplied() {
        return !failed && FireApplied.class.isAssignableFrom(ScreenEffectRenderer.class);
    }

    private static int frostKept = 100;

    public static boolean frostHookApplied() {
        return !failed && FrostApplied.class.isAssignableFrom(Hud.class);
    }

    /** How strongly the frost around the screen is drawn, from how frozen the player is (0 to 1). */
    public static float frost(float frozen) {
        return failed ? frozen : frozen * frostKept / 100;
    }

    /** Share of full light a tick adds or takes, so that the switch is a short fade and not a jump. */
    private static final float BRIGHT_STEP = .2f;
    private static float bright;

    public static boolean fullBrightHookApplied() {
        return !failed && FullBrightApplied.class.isAssignableFrom(LightmapRenderStateExtractor.class);
    }

    /** The least light every place gets now, 0 to 1. */
    public static float bright() {
        return bright;
    }

    private static void cacheBright(int percent) {
        float target = percent / 100f;
        bright = target > bright ? Math.min(target, bright + BRIGHT_STEP) : Math.max(target, bright - BRIGHT_STEP);
    }

    /** Raises what the game just worked out for its light texture. The game works it out anew every tick. */
    public static void light(LightmapRenderState state) {
        if (failed || bright <= 0 || !state.needsUpdate) return;
        try {
            var ambient = state.ambientColor;
            state.ambientColor = new org.joml.Vector3f(Math.max(ambient.x(), bright), Math.max(ambient.y(), bright),
                    Math.max(ambient.z(), bright));
            state.bossOverlayWorldDarkening *= 1 - bright;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    public static boolean flashHookApplied() {
        return !failed && FlashApplied.class.isAssignableFrom(ClientLevel.class);
    }

    public interface BlockEffectsApplied {}

    public static boolean blockEffectsHookApplied() {
        return !blockFailed && BlockEffectsApplied.class.isAssignableFrom(ClientLevel.class);
    }

    public static Stats stats() {
        return failed || registry == null ? Stats.NONE : registry.stats();
    }

    private static void report(Minecraft client, int near, int hooks, boolean inGame) {
        boolean available = !failed && entityHookApplied() && particleHookApplied() && soundHookApplied();
        registry.report(new Stats(near, hooks, hidden.size(), inGame ? dropped : 0, inGame ? thinned : 0,
                inGame ? client.getFps() : 0, available, inGame ? particlesSeen : 0, inGame ? particlesDropped : 0,
                inGame ? blockEffectsDropped : 0, blockEffectsHookApplied(), dyingHidden, clutterHidden),
                flashHookApplied(), fireHookApplied(), inGame && client.player.isOnFire(),
                lavaHookApplied(), lavaFogHookApplied());
    }

    private RenderLimitHook() {
    }

    public static void install(RenderLimitRegistry limitRegistry, BooleanSupplier skyblock) {
        registry = limitRegistry;
        iconsCleared = false;
        onSkyblock = skyblock;
    }

    public static boolean entityHookApplied() {
        return Applied.class.isAssignableFrom(net.minecraft.client.renderer.entity.EntityRenderDispatcher.class);
    }

    public static boolean particleHookApplied() {
        return Applied.class.isAssignableFrom(net.minecraft.client.particle.ParticleEngine.class);
    }

    public static boolean soundHookApplied() {
        return Applied.class.isAssignableFrom(net.minecraft.client.sounds.SoundManager.class);
    }

    /** Entities hidden by the last plan, for {@code /sbu status}. */
    public static int hiddenCount() {
        return hidden.size();
    }

    public static boolean failed() {
        return failed;
    }

    /** Called once per client tick. */
    public static void tick(Minecraft client) {
        armorPreview = false;
        if (registry == null) {
            return;
        }
        try {
            ticks++;
            if (whipPacket != null) whipPacket = null;
            boolean inGame = !failed && client.level != null && client.player != null && onSkyblock.getAsBoolean();
            hideDeaths = inGame && registry.current().dying().bodies();
            hideClutter = inGame && registry.current().clutter().active();
            cacheLava(inGame ? registry.current().lava() : Lava.NONE);
            rebuildLava(client);
            cacheFire(inGame ? registry.current().fire() : Fire.NONE);
            frostKept = inGame ? registry.frost() : 100;
            registry.reportFrost(frostHookApplied());
            cacheBright(inGame ? registry.bright() : 0);
            registry.reportFullBright(fullBrightHookApplied());
            boolean armorAvailable = armorHookApplied();
            int players = cacheArmor(client, inGame && armorAvailable ? registry.current().armor() : Armor.NONE);
            registry.reportArmor(armorAvailable, players);
            cacheSky(inGame ? registry.current().sky() : Sky.NONE);
            registry.reportSky(cloudsAvailable(), skyFogAvailable());
            cacheNightVision(inGame ? registry.current().nightVision() : NightVision.NONE);
            if (nightVisionShown >= 0 && !client.player.hasEffect(MobEffects.NIGHT_VISION)) nightVisionShown = -1;
            registry.reportNightVision(nightVisionHookApplied(), nightVisionShown);
            nightVisionShown = -1;
            clearView = inGame ? registry.clearView() : null;
            if (clearView != null) particleIds();
            cacheCleanup(inGame ? registry.current() : Limits.NONE);
            cacheTrees(inGame ? registry.current().treeDebris() : TreeDebris.NONE);
            cacheIcons(inGame ? registry.current().statusIcons() : StatusIcons.NONE);
            reportIcons(client.player);
            if (!hideClutter && !COUNTED.isEmpty()) COUNTED.clear();
            if (renderWorld.get() != client.level) {
                clearCleanup();
                items = null;
                COUNTED.clear();
                clearTrees();
                DYING.clear();
                clearStale();
                renderWorld = new WeakReference<>(client.level);
            }
            if (!DYING.isEmpty()) {
                if (hideDeaths) DYING.prune(ticks);
                else DYING.clear();
            }
            Stale rule = inGame ? registry.current().stale() : Stale.NONE;
            if (!rule.equals(stale)) {
                if (!rule.active()) clearStale();
                STALE_IDS.clear();
                staleNow = 0;
                if (!rule.tags() && !rule.models()) STALE.clear();
                stale = rule;
                hideStale = rule.active();
            }
            scanUnridden(client, inGame);
            VeilHook.tick(registry, inGame);
            if (ticks % EVERY != 0) return;
            if ((rule.tags() || rule.models()) && staleAvailable()) scanStale(client, rule);
            registry.reportStale(staleAvailable(), staleHidden, staleNow);
            registry.reportProps(propsAvailable(), propsHidden, sceneHidden);
            registry.reportTreeDebris(treeDebrisAvailable(), treeDebrisHidden, axeTrailHidden);
            if (failed) {
                registry.report(Stats.NONE);
                return;
            }
            Limits now = inGame ? registry.current() : Limits.NONE;
            // Resolve ids once so a particle never needs to build an identifier string.
            if ((now.otherHooks().particleRadius() > 0 || now.fishingFocus().radius() > 0
                    || !now.hiddenParticles().isEmpty() || now.particlePercent() < 100 || now.particles().active()
                    || !now.local().particles().isEmpty())) {
                particleIds();
            }
            if (!now.fishingFocus().equals(limits.fishingFocus())) {
                LAST_PLAY.clear();
            }
            limits = now;
            ClientLevel level = client.level;
            LocalPlayer player = client.player;
            boolean distances = now.distances().active();
            cacheLocal(now.local());
            boolean entityRules = distances || !now.local().players().isEmpty() || now.hideDecorativeStands() || now.hideOtherPlayers()
                    || now.nameTagDistance() > 0 || now.maxNameTags() > 0 || now.maxDamageNumbers() > 0
                    || now.hideOtherBobbers() || now.hideChum() || now.fishingFocus().hideOwnChum() || now.maxItems() > 0;
            if (!inGame || (!entityRules && !now.otherHooks().watch())) {
                hidden = Set.of();
                hiddenHooks = EMPTY;
                report(client, 0, 0, inGame);
                return;
            }
            List<RenderPlan.Seen> seen = new ArrayList<>();
            for (Entity entity : level.entitiesForRendering()) {
                if (!entityRules && !(entity instanceof FishingHook)) {
                    continue;
                }
                RenderPlan.Seen s = describe(entity, player, distances);
                if (s != null) {
                    seen.add(s);
                }
            }
            hidden = entityRules ? Set.copyOf(RenderPlan.hidden(seen, now, player.getGameProfile().name())) : Set.of();
            List<RenderPlan.Seen> hooks = now.hideOtherBobbers() ? new ArrayList<>() : List.of();
            if (now.hideOtherBobbers()) {
                for (var entity : seen) {
                    if (entity.kind() == RenderPlan.Kind.FISHING_HOOK && hidden.contains(entity.id())) {
                        hooks.add(entity);
                    }
                }
            }
            hiddenHooks = hooks.isEmpty() || now.otherHooks().particleRadius() == 0 ? EMPTY
                    : hooks.stream().sorted(Comparator.comparingDouble(RenderPlan.Seen::distance)).limit(64)
                            .map(h -> level.getEntity(h.id())).filter(FishingHook.class::isInstance)
                            .map(Entity::position).toArray(Vec3[]::new);
            report(client, RenderPlan.otherHooksNear(seen, Stats.CROWD_RADIUS), hooks.size(), true);
            planned++;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();

    private static RenderPlan.Seen describe(Entity entity, LocalPlayer player, boolean distances) {
        if (entity == player) {
            return null;
        }
        double distance = Math.sqrt(entity.distanceToSqr(player));
        if (entity instanceof FishingHook hook) {
            Player owner = hook.getPlayerOwner();
            boolean own = hook == player.fishing || owner == player;
            String name = owner == null ? "" : owner.getGameProfile().name().toLowerCase(Locale.ROOT);
            return new RenderPlan.Seen(hook.getId(), RenderPlan.Kind.FISHING_HOOK, false, name, false, false,
                    !own, distance);
        }
        if (entity instanceof ArmorStand stand) {
            Component name = stand.getCustomName();
            boolean wears = false;
            List<String> equipment = List.of();
            for (EquipmentSlot slot : SLOTS) {
                var stack = stand.getItemBySlot(slot);
                if (!stack.isEmpty()) {
                    wears = true;
                    if (!limits.hideChum() && !limits.fishingFocus().hideOwnChum()) {
                        break;
                    }
                    if (slot == EquipmentSlot.HEAD || slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND) {
                        if (equipment.isEmpty()) {
                            equipment = new ArrayList<>();
                        }
                        equipment.add(stack.getHoverName().getString());
                    }
                }
            }
            return new RenderPlan.Seen(stand.getId(), RenderPlan.Kind.ARMOR_STAND, stand.isInvisible(),
                    name == null ? "" : name.getString(), name != null && stand.isCustomNameVisible(), wears, false,
                    distance, stand.getX(), stand.getZ(), equipment, stand.getY());
        }
        if (entity instanceof ItemEntity item) {
            return new RenderPlan.Seen(item.getId(), RenderPlan.Kind.ITEM, false, "", false, false, false, distance);
        }
        if (entity instanceof Player other) {
            // Hypixel's NPCs are players with version-2 UUIDs; real players have version 4.
            boolean real = other.getUUID().version() == 4;
            boolean named = real && (distances || !limits.local().players().isEmpty());
            String name = named ? other.getGameProfile().name().toLowerCase(Locale.ROOT) : "";
            return new RenderPlan.Seen(other.getId(), RenderPlan.Kind.PLAYER, other.isInvisible(), name, false, false,
                    real, distance, other.getX(), other.getZ(), List.of(), other.getY());
        }
        if (distances && entity instanceof ItemFrame) {
            return new RenderPlan.Seen(entity.getId(), RenderPlan.Kind.ITEM_FRAME, entity.isInvisible(), "",
                    false, false, false, distance);
        }
        // Keep large bosses even outside the mob reader's range.
        if (distances && entity instanceof LivingEntity && !(entity instanceof WitherBoss)
                && !(entity instanceof EnderDragon)) {
            return new RenderPlan.Seen(entity.getId(), RenderPlan.Kind.MOB, entity.isInvisible(), "",
                    false, false, false, distance);
        }
        return null;
    }

    /** False when the entity should not be drawn this frame. */
    public static boolean mayRender(Entity entity) {
        try {
            if (cleanup && skipDungeon(entity)) return false;
            if (hideTrees && entity instanceof Display.BlockDisplay display && skipTree(display)) return false;
            if (hideClutter && skipEffect(entity)) return false;
            if (hideDeaths && hideDying(entity)) return false;
            if (hideStale && skipStale(entity)) return false;
            if (!UNRIDDEN.isEmpty() && skipUnridden(entity)) return false;
            if (VeilHook.hides(entity)) return false;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return true;
        }
        // Read the live selection each frame, even between five-tick render plans.
        if (!failed && registry != null && entity instanceof ArmorStand && registry.current().hideBiteMarker()) {
            int marker = FishingWatch.markerId();
            if (marker != -1 && entity.getId() == marker) {
                return false;
            }
        }
        Set<Integer> now = hidden;
        return now.isEmpty() || !now.contains(entity.getId());
    }

    public interface TitleApplied {}

    private static final Spot[] NO_SPOTS = new Spot[0];
    private static volatile Spot[] spots = NO_SPOTS;
    private static Local local = Local.NONE;
    private static List<Pattern> titles = List.of();
    private static Component checkedTitle;
    private static Component checkedSubtitle;
    private static boolean titleHidden;
    private static long localParticles;
    private static long titlesHidden;

    private static void cacheLocal(Local next) {
        if (local == next) return;
        if (!local.titles().equals(next.titles())) {
            titles = next.titles().stream().map(Pattern::compile).toList();
            checkedTitle = checkedSubtitle = null;
            titleHidden = false;
        }
        if (!local.particles().equals(next.particles())) spots = next.particles().toArray(Spot[]::new);
        local = next;
    }

    public static boolean titleHookApplied() {
        return !failed && TitleApplied.class.isAssignableFrom(Hud.class);
    }

    /** Whether a card already shows everything in this title. Called every frame a title is up. */
    public static boolean hidesTitle(Component title, Component subtitle) {
        if (titles.isEmpty() || title == null) return false;
        try {
            if (title != checkedTitle || subtitle != checkedSubtitle) {
                checkedTitle = title;
                checkedSubtitle = subtitle;
                titleHidden = RenderPlan.hidesTitle(titles, GameTexts.plain(title),
                        subtitle == null ? "" : GameTexts.plain(subtitle));
                if (titleHidden) titlesHidden++;
            }
            return titleHidden;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    public static String localStatus() {
        return "Room cleanup: players " + (propsAvailable() ? "applied" : "unavailable") + ", titles "
                + (titleHookApplied() ? "applied" : "unavailable") + ", " + titlesHidden + " titles and "
                + localParticles + " particles hidden. Particles hidden close to you (including dye): " + eyeParticles;
    }

    public static boolean staleAvailable() {
        return !failed && entityHookApplied();
    }

    private static void clearStale() {
        hideStale = false;
        stale = Stale.NONE;
        STALE.clear();
        STALE_IDS.clear();
        COUNTED_STALE.clear();
        staleNow = 0;
    }

    private static void scanStale(Minecraft client, Stale rule) {
        STALE.begin(ticks);
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || entity instanceof LocalPlayer || entity.isRemoved()) continue;
            int id = entity.getId();
            double x = entity.getX(), y = entity.getY(), z = entity.getZ();
            if (entity instanceof ArmorStand stand) {
                if (stand.isInvisible() && stand.isCustomNameVisible() && stand.hasCustomName()) {
                    STALE.tag(id, x, y, z);
                }
                continue;
            }
            float health = living.getHealth();
            STALE.body(id, x, y, z, Math.sqrt(entity.distanceToSqr(client.player)), health <= 0);
            if (rule.models() && entity instanceof Player && entity.getUUID().version() != 4
                    && entity.getVehicle() == null) {
                float max = living.getMaxHealth();
                STALE.model(id, x, y, z, max > 0 && max <= 40 && health >= 1000 && health > 10 * max);
            }
        }
        STALE.end(rule);
        STALE_IDS.clear();
        STALE.forEachHidden(STALE_IDS::add);
        staleHidden += STALE.newlyHidden();
        staleNow = STALE.hiddenNow();
    }

    private static boolean skipStale(Entity entity) {
        if (entity instanceof Player) {
            return stale.models() && !(entity instanceof LocalPlayer) && entity.getUUID().version() != 4
                    && entity.getVehicle() == null && STALE_IDS.contains(entity.getId());
        }
        if (!(entity instanceof ArmorStand stand)) return false;
        if (stand.isInvisible()) {
            return stale.tags() && STALE_IDS.contains(stand.getId()) && stand.isCustomNameVisible() && stand.hasCustomName();
        }
        if (!stale.flashStands() || stand.tickCount >= 10 || stand.isMarker() || stand.hasCustomName()) return false;
        for (EquipmentSlot slot : STAND_SLOTS) {
            if (!stand.getItemBySlot(slot).isEmpty()) return false;
        }
        if (first(COUNTED_STALE, stand.getId())) staleHidden++;
        return true;
    }

    public static boolean propsAvailable() {
        return !failed && entityHookApplied();
    }

    public static String cleanupStatus() {
        return "Dungeon props and clean end " + (propsAvailable() ? "applied" : "unavailable")
                + ", " + propsHidden + " props and splashes, " + sceneHidden + " ending entities hidden";
    }

    private static void clearCleanup() {
        DISPLAYS.clear();
        VERDICTS.clear();
        COUNTED_PROPS.clear();
        COUNTED_SCENE.clear();
    }

    private static void cacheCleanup(Limits next) {
        Props p = next.props();
        EndScene end = next.endScene();
        if (props == p && scene == end) return;
        cleanup = p.active() || end.hide();
        if (!cleanup) clearCleanup();
        if (!props.displays().equals(p.displays())) DISPLAYS.clear();
        // Label and skull movement changes only individual ids. Keep other texture reads warm.
        if (!scene.equals(end) || props.damageNumbers() != p.damageNumbers()
                || !props.wornHeads().equals(p.wornHeads())
                || !props.heldHeads().equals(p.heldHeads()) || !props.groundItems().equals(p.groundItems())) {
            VERDICTS.clear();
        } else {
            for (int id : props.ids()) if (!p.ids().contains(id)) VERDICTS.remove(id);
            for (int id : p.ids()) if (!PROP_IDS.contains(id)) VERDICTS.remove(id);
        }
        PROP_IDS.clear();
        PROP_IDS.addAll(p.ids());
        if (!props.groundItems().equals(p.groundItems())) {
            GROUND.clear();
            for (String name : p.groundItems()) {
                if (!name.contains(":")) continue;
                Identifier id = Identifier.tryParse(name);
                if (id != null) BuiltInRegistries.ITEM.getOptional(id).ifPresent(GROUND::add);
            }
        }
        if (!scene.equals(end)) {
            KEEP_IDS.clear();
            KEEP_IDS.addAll(end.keepIds());
            KEEP_TYPES.clear();
            for (String name : end.keepTypes()) {
                Identifier id = Identifier.tryParse(name);
                if (id != null) BuiltInRegistries.ENTITY_TYPE.getOptional(id).ifPresent(KEEP_TYPES::add);
            }
        }
        props = p;
        scene = end;
    }

    private static boolean skipDungeon(Entity entity) {
        if (entity instanceof LocalPlayer) return false;
        int id = entity.getId();
        if (entity instanceof Display.ItemDisplay display && props.displays().active() && skipDisplay(display)) {
            if (first(COUNTED_PROPS, id)) propsHidden++;
            return true;
        }
        byte verdict = VERDICTS.get(id);
        if (verdict != 0) return verdict == 2;
        boolean prop = damageSplash(entity) || PROP_IDS.contains(id) || isProp(entity);
        boolean ending = !prop && scene.hide() && !KEEP_IDS.contains(id) && !KEEP_TYPES.contains(entity.getType())
                && !(scene.keepPlayers() && entity instanceof RemotePlayer)
                && !(entity instanceof ArmorStand && !entity.hasCustomName());
        if (prop && first(COUNTED_PROPS, id)) propsHidden++;
        if (ending && first(COUNTED_SCENE, id)) sceneHidden++;
        if (VERDICTS.size() >= CLUTTER_CAP) VERDICTS.clear();
        boolean hide = prop || ending;
        if (settled(hide, entity.tickCount)) VERDICTS.put(id, (byte) (hide ? 2 : 1));
        return hide;
    }

    /** The name, head or stack of a new entity can come a few packets after it. */
    static boolean settled(boolean hide, int age) {
        return hide || age >= 10;
    }

    private static boolean skipDisplay(Display.ItemDisplay display) {
        byte kind = DISPLAYS.get(display.getId());
        if (kind == 0) {
            var state = display.itemRenderState();
            if (state == null || state.itemStack().isEmpty()) return false;
            if (items == null) items = new ItemBridge();
            String item = items.read(state.itemStack()).map(found -> found.id()).orElse("");
            var rule = props.displays();
            kind = (byte) (rule.always().contains(item) ? 2 : rule.near().contains(item) ? 3 : 1);
            if (DISPLAYS.size() >= CLUTTER_CAP) DISPLAYS.clear();
            DISPLAYS.put(display.getId(), kind);
        }
        if (kind != 3) return kind == 2;
        double reach = props.displays().distance();
        return Minecraft.getInstance().gameRenderer.mainCamera().position().distanceToSqr(display.position()) <= reach * reach;
    }

    private static boolean first(IntOpenHashSet counted, int id) {
        if (counted.size() >= CLUTTER_CAP && !counted.contains(id)) counted.clear();
        return counted.add(id);
    }

    private static boolean damageSplash(Entity entity) {
        if (!props.damageNumbers() || !(entity instanceof ArmorStand stand) || !stand.isInvisible()) return false;
        Component name = stand.getCustomName();
        return name != null && RenderPlan.damageNumber(name.getString());
    }

    private static boolean isProp(Entity entity) {
        if (entity instanceof ArmorStand stand && stand.isInvisible()) {
            return matchesHead(stand, EquipmentSlot.HEAD, props.wornHeads())
                    || matchesHead(stand, EquipmentSlot.MAINHAND, props.heldHeads());
        }
        if (entity instanceof ItemEntity drop && !props.groundItems().isEmpty()) {
            ItemStack stack = drop.getItem();
            if (GROUND.contains(stack.getItem())) return true;
            if (items == null) items = new ItemBridge();
            var item = items.read(stack);
            return item.isPresent() && props.groundItems().contains(item.get().id());
        }
        return false;
    }

    private static boolean matchesHead(ArmorStand stand, EquipmentSlot slot, Set<String> hashes) {
        if (hashes.isEmpty()) return false;
        ItemStack stack = stand.getItemBySlot(slot);
        if (!stack.is(Items.PLAYER_HEAD)) return false;
        var profile = stack.get(DataComponents.PROFILE);
        if (profile == null) return false;
        for (var property : profile.partialProfile().properties().get("textures")) {
            return ItemCatalog.textureHash(property.value()).filter(hashes::contains).isPresent();
        }
        return false;
    }

    public static boolean treeDebrisAvailable() {
        return !failed && entityHookApplied();
    }

    public static String axeTrailStatus() {
        boolean applied = CaptureHooks.Applied.class.isAssignableFrom(ClientPacketListener.class);
        return (failed ? "failed" : applied ? "applied" : "missing") + ", " + axeTrailHidden + " packets hidden";
    }

    public static String whipTrailStatus() {
        boolean applied = CaptureHooks.Applied.class.isAssignableFrom(ClientPacketListener.class)
                && Applied.class.isAssignableFrom(net.minecraft.client.particle.ParticleEngine.class);
        return (whipFailed || failed ? "failed" : !applied ? "missing"
                : registry == null || registry.whipDust() == null ? "off" : "on") + ", " + whipHidden + " hidden";
    }

    public static long whipHidden() { return whipHidden; }

    public interface DragonTintApplied {}

    /** Whether an ender dragon may flash red. Its death glow is another value and stays. */
    public static boolean dragonTint(boolean red) {
        return red && (failed || registry == null || !registry.dragonTintHidden());
    }

    public static String dragonTintStatus() {
        return !DragonTintApplied.class.isAssignableFrom(net.minecraft.client.renderer.entity.EnderDragonRenderer.class)
                ? "missing" : registry != null && registry.dragonTintHidden() ? "on" : "off";
    }

    public static String unriddenStatus() {
        return (unriddenFailed || failed ? "failed" : !entityHookApplied() ? "missing"
                : registry == null || registry.unridden().isEmpty() ? "off" : "on") + ", " + UNRIDDEN.size() + " hidden";
    }

    /** Once a tick, and only while a rule is open: picks the entities, so a frame needs one id lookup. */
    private static void scanUnridden(Minecraft client, boolean inGame) {
        if (!UNRIDDEN.isEmpty()) UNRIDDEN.clear();
        if (!inGame || unriddenFailed || registry.unridden().isEmpty() || client.player.isDeadOrDying()) return;
        try {
            for (var rule : registry.unridden()) {
                double reach = rule.distance();
                for (Entity entity : client.level.getEntities(client.player,
                        client.player.getBoundingBox().inflate(reach))) {
                    if (entity.distanceToSqr(client.player) <= reach * reach && !ridden(entity)
                            && rule.types().contains(String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())))) {
                        UNRIDDEN.add(entity.getId());
                    }
                }
            }
        } catch (RuntimeException | LinkageError e) {
            failUnridden(e);
        }
    }

    /** Between ticks a swap, a rider, a death or another world brings the entity back in the next frame. */
    private static boolean skipUnridden(Entity entity) {
        if (!UNRIDDEN.contains(entity.getId())) return false;
        try {
            var player = Minecraft.getInstance().player;
            return !registry.unridden().isEmpty() && entity.level() == renderWorld.get()
                    && player != null && !player.isDeadOrDying() && !ridden(entity);
        } catch (RuntimeException | LinkageError e) {
            failUnridden(e);
            return false;
        }
    }

    /** Labels are often armor stands sitting on the animal: they are nobody. */
    private static boolean ridden(Entity entity) {
        if (!entity.isVehicle()) return false;
        for (Entity rider : entity.getIndirectPassengers()) {
            if (rider instanceof LivingEntity && !(rider instanceof ArmorStand)) return true;
        }
        return false;
    }

    private static void failUnridden(Throwable error) {
        unriddenFailed = true;
        UNRIDDEN.clear();
        LOG.warn("Hiding unridden animals disabled", error);
    }

    /** Vanilla synchronously creates count-zero dust with the packet's options and exact position. */
    public static void whipTrail(ClientboundLevelParticlesPacket packet) {
        try {
            Minecraft client = Minecraft.getInstance();
            if (!client.isSameThread()) return;
            if (whipPacket != null) whipPacket = null;
            var dust = registry == null ? null : registry.whipDust();
            if (dust == null || whipFailed || failed
                    || packet.particle().getType() != ParticleTypes.DUST || client.player == null
                    || client.level == null || client.level != renderWorld.get() || !onSkyblock.getAsBoolean()) return;
            if (dust.hide(packet.count(), packet.xMaxSpeed(), packet.yMaxSpeed(), packet.zMaxSpeed(),
                    packet.xDist(), packet.yDist(), packet.zDist(), packet.x(), packet.y(), packet.z(),
                    client.player.distanceToSqr(packet.x(), packet.y(), packet.z()), System.currentTimeMillis())) {
                whipPacket = packet;
            }
        } catch (RuntimeException | LinkageError error) {
            whipFailed = true;
            org.slf4j.LoggerFactory.getLogger("skyblockultimate").warn("Whip trails disabled", error);
        }
    }

    public static void endWhip(ClientboundLevelParticlesPacket packet) {
        if (whipPacket == packet) whipPacket = null;
    }

    private static void clearTrees() {
        TREE_SHAPES.clear();
        TRAIL.clear();
        lastHand = null;
        heldAxe = false;
    }

    /** Runs after WorldSignals so hidden sparks still confirm throws. */
    public static boolean axeTrail(ClientboundLevelParticlesPacket packet) {
        try {
            Minecraft client = Minecraft.getInstance();
            if (!client.isSameThread() || failed || (!trees.trail() && !trees.ghosts())) return false;
            if (!AxeTrail.matches(packet.particle().getType() == ParticleTypes.WAX_ON ? "minecraft:wax_on" : "",
                    packet.count(), packet.xMaxSpeed(), packet.yMaxSpeed(), packet.zMaxSpeed(),
                    packet.xDist(), packet.yDist(), packet.zDist(), packet.overrideLimiter())) return false;
            if (client.player == null || client.level == null || client.level != renderWorld.get()
                    || !onSkyblock.getAsBoolean() || trees.axes().isEmpty()) return false;
            ItemStack hand = client.player.getMainHandItem();
            if (hand != lastHand) {
                heldAxe = isAxe(hand);
                lastHand = hand;
            }
            double x = packet.x(), y = packet.y(), z = packet.z();
            if (!heldAxe && !nearAxe(client.level, x, y, z)) return false;
            if (trees.ghosts()) TRAIL.add(x, y, z, ticks);
            if (!trees.trail()) return false;
            axeTrailHidden++;
            return true;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    private static boolean isAxe(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (items == null) items = new ItemBridge();
        var item = items.read(stack);
        return item.isPresent() && trees.axes().contains(item.get().id());
    }

    private static boolean nearAxe(ClientLevel level, double x, double y, double z) {
        // Include marker stands with zero-sized boxes exactly on the boundary.
        var box = new AABB(x - 4, y - 4, z - 4, x + 4, y + 4, z + 4).inflate(1e-6);
        for (ArmorStand stand : level.getEntitiesOfClass(ArmorStand.class, box)) {
            if (stand.isInvisible() && stand.distanceToSqr(x, y, z) <= 16 && isAxe(stand.getMainHandItem())) {
                return true;
            }
        }
        return false;
    }

    private static void cacheTrees(TreeDebris next) {
        if (trees == next) return;
        hideTrees = !next.blocks().isEmpty() && (next.breaking() || next.runes()
                || next.ghosts() && !next.axes().isEmpty());
        if (!hideTrees) TREE_SHAPES.clear();
        if (!next.axes().equals(trees.axes()) || (!next.ghosts() && !next.trail())) {
            TRAIL.clear();
            lastHand = null;
            // Keep the original first sighting and counted bit when debris is still enabled.
            for (var entry : TREE_SHAPES.int2ByteEntrySet()) {
                entry.setValue((byte) (entry.getByteValue() & ~GHOST));
            }
        }
        if (!trees.blocks().equals(next.blocks())) {
            TREE_BLOCKS.clear();
            for (String name : next.blocks()) {
                Identifier id = Identifier.tryParse(name);
                if (id != null) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(TREE_BLOCKS::add);
            }
        }
        trees = next;
    }

    private static boolean skipTree(Display.BlockDisplay display) {
        Block block = display.getBlockState().getBlock();
        if (!TREE_BLOCKS.contains(block)) return false;
        int id = display.getId();
        // Keep the counted bit beside the shape so a warm frame needs just one lookup.
        byte cached = TREE_SHAPES.get(id);
        byte shape = cached;
        if (cached == 0) {
            var state = display.renderState();
            if (state == null) return false;
            var scale = state.transformation().get(1f).scale();
            shape = switch (TreeDebrisShape.classify(display.getXRot(), scale.x(), scale.y(), scale.z())) {
                case BREAK -> BREAK;
                case RUNE -> RUNE;
                case UNKNOWN -> 0;
            };
            if (shape == 0) return false;
            if (shape == RUNE && trees.ghosts()) {
                String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
                if ((path.endsWith("_log") || path.endsWith("_wood"))
                        && TRAIL.near(display.getX(), display.getY(), display.getZ(), ticks)) shape |= GHOST;
            }
            if (TREE_SHAPES.size() >= TREE_CAP) TREE_SHAPES.clear();
        }
        boolean hide = (shape & BREAK) != 0 ? trees.breaking()
                : trees.runes() || trees.ghosts() && (shape & GHOST) != 0;
        if (hide && (shape & SEEN_HIDDEN) == 0) {
            treeDebrisHidden++;
            shape |= SEEN_HIDDEN;
        }
        if (shape != cached) TREE_SHAPES.put(id, shape);
        return hide;
    }

    private static boolean skipEffect(Entity entity) {
        var rule = registry.current().clutter();
        if ((rule.fallingBlocks() && entity instanceof FallingBlockEntity)
                || (rule.lightning() && entity instanceof LightningBolt)
                || (rule.orbs() && entity instanceof ExperienceOrb)) {
            if (COUNTED.add(entity.getId())) {
                clutterHidden++;
                if (COUNTED.size() > CLUTTER_CAP) {
                    COUNTED.clear();
                    COUNTED.add(entity.getId());
                }
            }
            return true;
        }
        return false;
    }

    private static void cacheIcons(StatusIcons next) {
        if (icons == next) return;
        if (!next.active()) next = StatusIcons.NONE;
        hiddenIcons = resolveEffects(next.hide());
        keptIcons = resolveEffects(next.keep());
        icons = next;
    }

    private static Set<MobEffect> resolveEffects(Set<String> ids) {
        if (ids.isEmpty()) return Set.of();
        Set<MobEffect> effects = Collections.newSetFromMap(new IdentityHashMap<>());
        for (MobEffect effect : BuiltInRegistries.MOB_EFFECT) {
            if (ids.contains(String.valueOf(BuiltInRegistries.MOB_EFFECT.getKey(effect)))) effects.add(effect);
        }
        return effects;
    }

    public static boolean showsIcon(MobEffectInstance instance) {
        if (icons == StatusIcons.NONE) return true;
        try {
            MobEffect effect = instance.getEffect().value();
            return RenderPlan.showIcon(hiddenIcons.contains(effect), keptIcons.contains(effect),
                    effect.isBeneficial(), instance.isInfiniteDuration(), instance.getDuration(), icons);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return true;
        }
    }

    public static Collection<MobEffectInstance> listed(Collection<MobEffectInstance> effects) {
        if (!icons.inventory()) return effects;
        try {
            for (var effect : effects) {
                if (!showsIcon(effect)) {
                    var kept = new ArrayList<MobEffectInstance>(effects.size());
                    for (var candidate : effects) {
                        if (showsIcon(candidate)) kept.add(candidate);
                    }
                    return failed ? effects : kept;
                }
            }
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
        return effects;
    }

    private static void reportIcons(LocalPlayer player) {
        if (!icons.active()) {
            if (!iconsCleared) registry.reportStatusIcons(statusIconsHookApplied(), 0, 0);
            iconsCleared = true;
            return;
        }
        iconsCleared = false;
        if (ticks % 20 != 0) return;
        int shown = 0;
        int suppressed = 0;
        boolean available = statusIconsHookApplied();
        if (available && !VanillaStyle.effectsHidden()) {
            for (var instance : player.getActiveEffects()) {
                if (!instance.showIcon()) continue;
                if (showsIcon(instance)) shown++;
                else suppressed++;
                if (failed) return;
            }
        }
        registry.reportStatusIcons(available, shown, suppressed);
    }

    private static boolean cloudsSeen;
    private static boolean hideClouds;
    private static float skyScale = 1;
    private static int skyRgb = -1;
    private static org.joml.Vector3fc skyColor;

    /** The chosen colour of the sky disc, or the island's own. */
    public static org.joml.Vector3fc skyColor(org.joml.Vector3fc original) {
        return skyColor == null || failed ? original : skyColor;
    }


    private static void cacheSky(Sky rule) {
        hideClouds = rule.hideClouds();
        skyScale = rule.nightVisionPercent() / 100f;
        if (rule.color() == skyRgb) return;
        skyRgb = rule.color();
        skyColor = skyRgb < 0 ? null : new org.joml.Vector3f((skyRgb >> 16 & 255) / 255f, (skyRgb >> 8 & 255) / 255f,
                (skyRgb & 255) / 255f);
    }

    public static boolean cloudsAvailable() {
        return !failed && cloudsSeen && CloudsApplied.class.isAssignableFrom(LevelRenderer.class);
    }

    // The fog call can remain idle indefinitely without Night Vision.
    public static boolean skyFogAvailable() {
        return !failed && SkyFogApplied.class.isAssignableFrom(FogRenderer.class);
    }

    public static boolean clouds(boolean original) {
        cloudsSeen = true;
        return original && !hideClouds;
    }

    public static float skyFog(float original) {
        return original * skyScale;
    }

    private static NightVision vision = NightVision.NONE;
    private static int nightVisionShown = -1;

    public static boolean nightVisionHookApplied() {
        return !failed && NightVisionApplied.class.isAssignableFrom(GameRenderer.class);
    }

    private static void cacheNightVision(NightVision rule) {
        if (!rule.equals(vision)) nightVisionShown = -1;
        vision = rule.active() ? rule : NightVision.NONE;
    }

    public static float nightVision(LivingEntity entity, float partial, float vanilla) {
        if (vision == NightVision.NONE) return vanilla;
        try {
            if (entity != Minecraft.getInstance().player) return vanilla;
            var effect = entity.getEffect(MobEffects.NIGHT_VISION);
            if (effect == null) return vanilla;
            float intensity = NightVisionRule.scale(vision, vanilla, effect.isInfiniteDuration(),
                    effect.getDuration() - partial);
            nightVisionShown = Math.round(100 * intensity);
            return intensity;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return vanilla;
        }
    }

    private static int cacheArmor(Minecraft client, Armor rule) {
        if (!rule.active()) {
            hideArmor = false;
            armorOpacity = 0;
            if (!ARMOR_PLAYERS.isEmpty()) ARMOR_PLAYERS.clear();
            return 0;
        }
        int supported = HeadsApplied.class.isAssignableFrom(CustomHeadLayer.class) ? ~0 : ~ArmorRule.HEADS;
        selfId = client.player.getId();
        armorOpacity = rule.opacity();
        boolean invisible = client.player.isInvisible();
        selfMask = ArmorRule.mask(rule, true, true, invisible, false) & supported;
        previewMask = ArmorRule.mask(rule, true, true, invisible, true) & supported;
        othersMask = ArmorRule.mask(rule, false, true, false, false) & supported;
        ARMOR_PLAYERS.clear();
        if (othersMask != 0) {
            var players = client.level.players();
            for (int i = 0; i < players.size(); i++) {
                var other = players.get(i);
                if (other != client.player && other.getUUID().version() == 4 && !other.isInvisible()) {
                    ARMOR_PLAYERS.add(other.getId());
                }
            }
        }
        hideArmor = selfMask != 0 || !ARMOR_PLAYERS.isEmpty();
        return ARMOR_PLAYERS.size() + (selfMask != 0 ? 1 : 0);
    }

    public static void armorPreview(boolean preview) {
        armorPreview = preview;
    }

    private static int armorMask(int id) {
        if (id == selfId) return armorPreview ? previewMask : selfMask;
        return ARMOR_PLAYERS.contains(id) ? othersMask : 0;
    }

    public static boolean skipArmor(int id, EquipmentSlot slot) {
        if (!hideArmor) return false;
        try {
            int bit = switch (slot) {
                case HEAD -> ArmorRule.HEAD;
                case CHEST -> ArmorRule.CHEST;
                case LEGS -> ArmorRule.LEGS;
                case FEET -> ArmorRule.FEET;
                default -> 0;
            };
            return ArmorRule.hides(armorMask(id), bit);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    /** Percent of an armor piece to draw instead of leaving it out, or 0. */
    public static int fadedArmor(int id, EquipmentSlot slot) {
        return armorOpacity > 0 && skipArmor(id, slot) ? armorOpacity : 0;
    }

    public static boolean skipHeads(int id) {
        if (!hideArmor) return false;
        try {
            return ArmorRule.hides(armorMask(id), ArmorRule.HEADS);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    private static void cacheFire(Fire fire) {
        hideFire = fire.hide();
        fireShift = fire.lower() / 200.0f;
        fireOpacity = fire.opacity();
    }

    public static boolean mayBurn() {
        return !hideFire;
    }

    public static float fireY(float y) {
        return fireShift == 0 ? y : y - fireShift;
    }

    public static int fireColor(int argb) {
        if (fireOpacity == 100) return argb;
        // Round in integer arithmetic, including exact half steps.
        int alpha = ((argb >>> 24) * fireOpacity + 50) / 100;
        return (alpha << 24) | (argb & 0x00FFFFFF);
    }

    public static boolean mayFlash() {
        try {
            if (!hideClutter || !registry.current().clutter().skyFlash()) return true;
            clutterHidden++;
            return false;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return true;
        }
    }

    private static boolean hideDying(Entity entity) {
        var rule = registry.current().dying();
        if (!rule.bodies() || !(entity instanceof LivingEntity living)) return false;
        if (entity instanceof ArmorStand stand) {
            return rule.tags() && !DYING.isEmpty() && stand.isInvisible() && stand.isCustomNameVisible()
                    && stand.hasCustomName() && DYING.labels(stand.getId(), stand.getX(), stand.getY(), stand.getZ());
        }
        if (!(living.getHealth() <= 0) || entity instanceof LocalPlayer || entity instanceof WitherBoss
                || entity instanceof EnderDragon || (entity instanceof Player && !rule.players())
                || (!rule.keepIds().isEmpty() && rule.keepIds().contains(entity.getId()))) return false;
        if (DYING.dying(entity.getId(), entity.getX(), entity.getY(), entity.getZ(), ticks)) dyingHidden++;
        return true;
    }

    private static void particleIds() {
        if (!particleIds.isEmpty()) return;
        Map<ParticleType<?>, String> ids = new IdentityHashMap<>();
        for (var type : BuiltInRegistries.PARTICLE_TYPE) {
            ids.put(type, String.valueOf(BuiltInRegistries.PARTICLE_TYPE.getKey(type)));
        }
        particleIds = ids;
    }

    private static RenderLimitRegistry.ViewRules clearView;
    private static long eyeParticles;

    public static long eyeParticles() { return eyeParticles; }

    /** Whether a particle would be in the eyes of the player, or too close around them. */
    private static boolean inTheEyes(ParticleOptions options, double x, double y, double z) {
        var rule = clearView;
        if (rule == null || failed || Double.isNaN(x)) return false;
        try {
            var client = Minecraft.getInstance();
            boolean first = client.options.getCameraType().isFirstPerson();
            if (!first && client.player == null) return false;
            var eyes = first ? client.gameRenderer.mainCamera().position() : client.player.getEyePosition();
            double distance = eyes.distanceToSqr(x, y, z);
            if (!rule.inRange(distance) || !rule.hides(particleIds.getOrDefault(options.getType(), ""), distance, first)) {
                return false;
            }
            eyeParticles++;
            return true;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    /** False when the particle should not be created. */
    public static boolean mayCreate(ParticleOptions options) {
        return mayCreate(options, Double.NaN, 0, 0);
    }

    public static boolean mayCreate(ParticleOptions options, double x, double y, double z) {
        // ParticleEngineMixin already posted ParticleSeen. Never suppress a neighbour by position alone.
        var packet = whipPacket;
        if (packet != null && options == packet.particle() && x == packet.x() && y == packet.y() && z == packet.z()) {
            whipPacket = null;
            whipHidden++;
            return false;
        }
        if (inTheEyes(options, x, y, z)) return false;
        Limits now = limits;
        try {
            var focus = now.fishingFocus();
            var hooks = hiddenHooks;
            boolean positioned = !Double.isNaN(x);
            boolean fishing = positioned && focus.radius() > 0 && !focus.particles().isEmpty();
            boolean nearby = positioned && hooks.length > 0 && now.otherHooks().particleRadius() > 0;
            boolean general = !now.hiddenParticles().isEmpty() || now.particlePercent() < 100 || now.particles().active();
            Spot[] marked = positioned ? spots : NO_SPOTS;
            if (failed || !(fishing || nearby || general || marked.length > 0)) {
                return true;
            }
            if (general) particlesSeen++;
            String type = particleIds.getOrDefault(options.getType(), "");
            if (marked.length > 0 && RenderPlan.nearSpot(marked, type, WorldSignals.dustColor(options), x, y, z)) {
                localParticles++;
                return false;
            }
            if (nearby && now.otherHooks().particles().contains(type)) {
                double nearest = Double.POSITIVE_INFINITY;
                for (Vec3 hook : hooks) {
                    nearest = Math.min(nearest, hook.distanceToSqr(x, y, z));
                }
                if (RenderPlan.dropHookParticle(type, Math.sqrt(nearest), FishingWatch.focusDistance(x, y, z), now)) {
                    dropped++;
                    return false;
                }
            }
            if (fishing && focus.particles().contains(type)
                    && !RenderPlan.drawFishingParticle(type, FishingWatch.focusDistance(x, y, z), now)) {
                dropped++;
                return false;
            }
            if (!general) return true;
            var rules = now.particles();
            double near = positioned && (rules.keepNear() > 0 || rules.farDistance() > 0)
                    ? nearDistance(x, y, z) : Double.NaN;
            if (RenderPlan.drawParticle(type, near, now, ThreadLocalRandom.current().nextDouble())) return true;
            particlesDropped++;
            return false;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return true;
        }
    }

    private static double nearDistance(double x, double y, double z) {
        var player = Minecraft.getInstance().player;
        return player == null ? Double.NaN
                : Math.min(Math.sqrt(player.distanceToSqr(x, y, z)), FishingWatch.focusDistance(x, y, z));
    }

    public static boolean mayBlockBurst(double x, double y, double z) {
        if (blockFailed) return true;
        try {
            Limits now = limits;
            double near = now.particles().blockBursts() == BlockBursts.OTHERS ? nearDistance(x, y, z) : 0;
            if (Double.isNaN(near) || RenderPlan.drawBlockBurst(near, now)) return true;
            blockEffectsDropped++;
            return false;
        } catch (RuntimeException | LinkageError e) {
            return failBlocks(e);
        }
    }

    public static boolean mayCrack() {
        if (blockFailed) return true;
        try {
            if (RenderPlan.drawCrack(limits)) return true;
            blockEffectsDropped++;
            return false;
        } catch (RuntimeException | LinkageError e) {
            return failBlocks(e);
        }
    }

    private static boolean failBlocks(Throwable error) {
        blockFailed = true;
        LOG.error("Block effect limits failed, drawing all block effects", error);
        return true;
    }

    public static boolean filteringSounds() {
        return !failed && !limits.fishingFocus().sounds().isEmpty();
    }

    public static boolean mayPlay(String id, double x, double y, double z) {
        Limits now = limits;
        var focus = now.fishingFocus();
        if (failed || focus.radius() == 0 || !focus.sounds().contains(id)) {
            return true;
        }
        try {
            Minecraft client = Minecraft.getInstance();
            if (!client.isSameThread() || client.player == null) {
                return true;
            }
            // Cast and retrieve can originate at the player even while the hook is far away.
            boolean near = client.player.distanceToSqr(x, y, z) <= focus.radius() * focus.radius()
                    || FishingWatch.focusDistance(x, y, z) <= focus.radius();
            long time = System.nanoTime() / 1_000_000L;
            if (!RenderPlan.playSound(id, time, LAST_PLAY.getOrDefault(id, Long.MIN_VALUE), near, now)) {
                thinned++;
                return false;
            }
            LAST_PLAY.put(id, time);
            return true;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return true;
        }
    }

    public static void fail(Throwable e) {
        failed = true;
        hideClutter = false;
        cleanup = false;
        clearCleanup();
        hideTrees = false;
        trees = TreeDebris.NONE;
        clearTrees();
        TREE_BLOCKS.clear();
        cacheLava(Lava.NONE); // Next client tick also rebuilds after failure.
        cacheFire(Fire.NONE);
        cacheSky(Sky.NONE);
        cacheNightVision(NightVision.NONE);
        bright = 0;
        hideArmor = false;
        ARMOR_PLAYERS.clear();
        icons = StatusIcons.NONE;
        hiddenIcons = Set.of();
        keptIcons = Set.of();
        iconsCleared = false;
        COUNTED.clear();
        hideDeaths = false;
        DYING.clear();
        clearStale();
        hiddenHooks = EMPTY;
        hidden = Set.of();
        cacheLocal(Local.NONE);
        limits = Limits.NONE;
        LOG.error("Skyblock Ultimate render limits failed; drawing everything from now on", e);
    }

    /** Plans made so far, for the self-test. */
    public static long planned() {
        return planned;
    }
}
