package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Limits on what the game draws, for frame rate (architecture §18.2). Rendering only: nothing is
 * removed from the world or changed toward the server, things are only not drawn. Obtain it with
 * {@code context.service(RenderLimits.class)} and keep the handle with {@code context.own(...)}.
 * When several features set limits, the strictest of each wins.
 */
@Experimental
public interface RenderLimits {
    /** Applies limits until the handle is closed. */
    Handle apply(Limits limits);

    /** Radius in blocks for each weapon, zero keeps that weapon visible. */
    @Experimental
    record WhipTrails(int flay, int whip) {
        public WhipTrails {
            if (flay < 0 || whip < 0) throw new IllegalArgumentException("Negative trail distance");
        }
    }

    /**
     * Particles not to draw close to the player.
     *
     * @param particles full particle ids such as {@code minecraft:bubble}
     * @param radius blocks around the camera, above 0 and at most 16
     * @param exceptListed when true, this rule hides every kind except the listed ones
     * @param everyCamera also in third person, there around the player's head. Otherwise in first person only
     */
    @Experimental
    record ClearView(Set<String> particles, double radius, boolean exceptListed, boolean everyCamera) {
        public ClearView(Set<String> particles, double radius, boolean exceptListed) {
            this(particles, radius, exceptListed, false);
        }

        public ClearView(Set<String> particles, double radius) {
            this(particles, radius, false);
        }

        public static ClearView allExcept(Set<String> keep, double radius) {
            return new ClearView(keep, radius, true);
        }

        /** Around the player in every camera view. */
        public static ClearView aroundPlayer(Set<String> particles, double radius) {
            return new ClearView(particles, radius, false, true);
        }

        public ClearView {
            particles = Set.copyOf(particles);
            if (!(radius > 0) || radius > 16) throw new IllegalArgumentException("Radius must be above 0 and at most 16");
        }

        public boolean hides(String particle, double distanceSquared) {
            return distanceSquared <= radius * radius && particles.contains(particle) != exceptListed;
        }
    }

    /** Applies until closed. Particle observers still see every particle. Unsupported platforms draw all of them. */
    @Experimental
    default Subscription clearView(ClearView rule) { return () -> {}; }

    /** Thin confirmed dust lines after particle observers. Unsupported platforms keep all dust. */
    @Experimental
    default Subscription hideWhipTrails(WhipTrails rule) { return () -> {}; }

    /** Least of its own strength a faded body keeps. Below it the game would drop most of its pixels. */
    int FAINTEST = 15;

    /**
     * Bodies in the way of something the player looks at. Never the player, and never anything the game
     * itself does not draw: an invisible body stays invisible. Drawn the same way as {@link BodyFades}, with
     * what they wear and hold; unlike those, real players can be named here and bodies can be left out.
     * Where both name one body, the fainter stands.
     *
     * @param bodies  entity ids of living bodies to draw see-through
     * @param opacity percent of a body that stays, {@link #FAINTEST} to 99, or 0 to leave the bodies out
     * @param clear   places where some kinds of entity are not drawn
     */
    @Experimental
    record Veil(Set<Integer> bodies, int opacity, Set<Clear> clear) {
        public static final Veil NONE = new Veil(Set.of(), 0, Set.of());

        public Veil {
            bodies = Set.copyOf(bodies);
            clear = Set.copyOf(clear);
            if (opacity != 0 && (opacity < FAINTEST || opacity > 99)) {
                throw new IllegalArgumentException("Opacity must be 0 or " + FAINTEST + " to 99");
            }
        }

        public boolean active() { return !bodies.isEmpty() || !clear.isEmpty(); }
    }

    /**
     * @param types  entity type ids, such as {@code minecraft:fireball}
     * @param center middle of the place
     * @param radius blocks around it, above 0 and at most 32
     */
    @Experimental
    record Clear(Set<String> types, Vec3 center, double radius) {
        public Clear {
            types = Set.copyOf(types);
            Objects.requireNonNull(center, "center");
            if (!(radius > 0) || radius > 32) throw new IllegalArgumentException("Radius must be above 0 and at most 32");
        }
    }

    /** A veil that follows a fight. */
    @Experimental
    interface VeilHandle extends Subscription {
        void set(Veil veil);
    }

    /** A veil of this feature, empty until it is set. Unsupported platforms draw everything as usual. */
    @Experimental
    default VeilHandle veil() {
        return new VeilHandle() {
            @Override
            public void set(Veil veil) {}

            @Override
            public void close() {}
        };
    }

    /** Whether bodies can be drawn see-through. Without it they are drawn as usual. */
    @Experimental
    default boolean veilAvailable() { return false; }

    /**
     * Keeps the distance haze of the air at least this many blocks away until the subscription is closed.
     * The haze at the edge of the render distance stays, and so do the fog of a boss fight, blindness, darkness,
     * water, lava and powder snow. The farthest request wins.
     */
    @Experimental
    default Subscription clearAir(int blocks) { return () -> {}; }

    /** Whether the air fog hook applied. */
    @Experimental
    default boolean clearAirAvailable() { return false; }

    /**
     * Fades the frost around the screen of a freezing player until the subscription is closed. The lowest open
     * request wins. Unsupported platforms keep the frost.
     *
     * @param opacity percent of the game's own strength to keep, 0 to 100
     */
    @Experimental
    default Subscription fadeFrost(int opacity) { return () -> {}; }

    /** Whether the hook for {@link #fadeFrost} applied. */
    @Experimental
    default boolean frostAvailable() { return false; }

    /**
     * Lights the world evenly until the subscription is closed, without touching the player's own brightness
     * option. The strongest open request wins. Darkness and blindness effects stay as the game draws them.
     * Unsupported platforms keep the game's light.
     *
     * @param strength percent of full light that every place gets at least, 0 to 100
     */
    @Experimental
    default Subscription fullBright(int strength) { return () -> {}; }

    /** Whether the hook for {@link #fullBright} applied. */
    @Experimental
    default boolean fullBrightAvailable() { return false; }

    /**
     * Entities to leave undrawn while nobody rides them.
     *
     * @param types    entity type ids, such as {@code minecraft:horse}
     * @param distance blocks from the player, further ones stay
     */
    @Experimental
    record Unridden(Set<String> types, double distance) {
        public Unridden {
            types = Set.copyOf(types);
            if (!(distance > 0)) throw new IllegalArgumentException("Distance must be positive");
        }
    }

    /**
     * Does not draw matching entities until the subscription is closed. One that carries a player or mob
     * stays, and so does everything while the player is dead. Unsupported platforms keep all of them.
     */
    @Experimental
    default Subscription hideUnridden(Unridden rule) { return () -> {}; }

    /** Draws ender dragons in their own colours while they are hit, without the red flash, until closed. */
    @Experimental
    default Subscription hideDragonTint() { return () -> {}; }

    /**
     * Does not draw the flames on burning mobs, players and other entities until the subscription is closed.
     * The flames on your own screen are {@link Fire}. Unsupported platforms keep all flames.
     */
    @Experimental
    default Subscription hideEntityFire() { return () -> {}; }

    /**
     * Draws the player's own name tag in third person, as other players' names are drawn, until the subscription
     * is closed. Not in menus, with the HUD hidden or while invisible.
     */
    @Experimental
    default Subscription showOwnName() { return () -> {}; }

    /**
     * Skips client work of which nothing can be seen, until the subscription is closed. Unlike limits
     * this never changes the picture: it hides nothing.
     */
    @Experimental
    default Subscription skipUnseenWork() {
        return () -> { };
    }

    /** Whether every hook for {@link #skipUnseenWork()} applied and none failed. */
    @Experimental
    default boolean unseenWorkAvailable() {
        return false;
    }

    /** Entities in view last second that would have been prepared without drawing anything, per frame. */
    @Experimental
    default int unseenEntities() {
        return 0;
    }

    /** The limits in force now, merged over every open handle. */
    Limits current();

    /** Most recent client plan, with cumulative particle, sound and hidden death and clutter counters since startup. */
    @Experimental
    record Stats(int otherHooksNear, int otherHooksHidden, int entitiesHidden, long fishingParticlesDropped,
            long soundsThinned, int fps, boolean available, long particlesSeen, long particlesDropped,
            long blockEffectsDropped, boolean blockHook, long dyingHidden, long clutterHidden) {
        public Stats(int otherHooksNear, int otherHooksHidden, int entitiesHidden, long fishingParticlesDropped,
                long soundsThinned, int fps, boolean available, long particlesSeen, long particlesDropped,
                long blockEffectsDropped, boolean blockHook, long dyingHidden) {
            this(otherHooksNear, otherHooksHidden, entitiesHidden, fishingParticlesDropped, soundsThinned,
                    fps, available, particlesSeen, particlesDropped, blockEffectsDropped, blockHook, dyingHidden, 0);
        }

        public Stats(int otherHooksNear, int otherHooksHidden, int entitiesHidden, long fishingParticlesDropped,
                long soundsThinned, int fps, boolean available, long particlesSeen, long particlesDropped,
                long blockEffectsDropped, boolean blockHook) {
            this(otherHooksNear, otherHooksHidden, entitiesHidden, fishingParticlesDropped, soundsThinned,
                    fps, available, particlesSeen, particlesDropped, blockEffectsDropped, blockHook, 0);
        }

        public Stats(int otherHooksNear, int otherHooksHidden, int entitiesHidden, long fishingParticlesDropped,
                long soundsThinned, int fps, boolean available) {
            this(otherHooksNear, otherHooksHidden, entitiesHidden, fishingParticlesDropped, soundsThinned,
                    fps, available, 0, 0, 0, false);
        }

        public static final int CROWD_RADIUS = 24;
        public static final Stats NONE = new Stats(0, 0, 0, 0, 0, 0, false);
    }

    default Stats stats() {
        return Stats.NONE;
    }

    /** Independent of the entity, particle and sound hooks. */
    default boolean flashAvailable() {
        return false;
    }

    /** Whether the HUD icon hook applied independently of other render hooks. */
    default boolean statusIconsAvailable() { return false; }

    /** HUD icons retained at the last sample. */
    default int statusIconsShown() { return 0; }

    /** HUD icons suppressed by this filter at the last sample. */
    default int statusIconsHidden() { return 0; }

    /** Whether the first-person fire hook applied, independent of other hooks. */
    default boolean fireAvailable() {
        return false;
    }

    /** Whether the player is on fire right now. False outside SkyBlock. */
    default boolean burning() {
        return false;
    }

    /** Watch nearby hooks, spare named owners and filter listed particles near hidden hooks. */
    @Experimental
    record OtherHooks(boolean watch, Set<String> keepOwners, double particleRadius, Set<String> particles) {
        public static final OtherHooks NONE = new OtherHooks(false, Set.of(), 0, Set.of());

        public OtherHooks {
            keepOwners = keepOwners.stream().map(n -> n.strip().toLowerCase(Locale.ROOT))
                    .filter(n -> !n.isEmpty()).collect(java.util.stream.Collectors.toUnmodifiableSet());
            particles = Set.copyOf(particles);
            if (!Double.isFinite(particleRadius) || particleRadius < 0) {
                throw new IllegalArgumentException("Invalid hook particle radius");
            }
        }
    }

    /**
     * Maximum drawing distances in blocks. Zero leaves that category unlimited.
     * @param players other real players
     * @param mobs living mob bodies
     * @param stands visible armor stands and stands wearing equipment
     * @param frames item frames including glowing ones
     * @param items dropped items
     * @param keepPlayers exact player names exempt from distance limits, ignoring case
     * @param keepIds entity ids exempt from distance limits
     */
    @Experimental
    record Distances(int players, int mobs, int stands, int frames, int items,
            Set<String> keepPlayers, Set<Integer> keepIds) {
        public static final Distances NONE = new Distances(0, 0, 0, 0, 0, Set.of(), Set.of());

        public Distances {
            if (players < 0 || mobs < 0 || stands < 0 || frames < 0 || items < 0) {
                throw new IllegalArgumentException("Distances cannot be negative");
            }
            keepPlayers = keepPlayers.stream().map(n -> n.strip().toLowerCase(Locale.ROOT))
                    .filter(n -> !n.isEmpty()).collect(java.util.stream.Collectors.toUnmodifiableSet());
            keepIds = Set.copyOf(keepIds);
        }

        public boolean active() {
            return players > 0 || mobs > 0 || stands > 0 || frames > 0 || items > 0;
        }
    }

    /** Vanilla effect entities and sky flashes that are not drawn. */
    @Experimental
    record Clutter(boolean fallingBlocks, boolean lightning, boolean skyFlash, boolean orbs) {
        public static final Clutter NONE = new Clutter(false, false, false, false);

        public boolean active() {
            return fallingBlocks || lightning || skyFlash || orbs;
        }
    }

    /** First-person flames. Lowering and retained opacity are percentages of maximum travel and vanilla alpha. */
    @Experimental
    record Fire(boolean hide, int lower, int opacity) {
        public static final Fire NONE = new Fire(false, 0, 100);

        public Fire {
            if (lower < 0 || lower > 100 || opacity < 0 || opacity > 100) {
                throw new IllegalArgumentException("Fire percentages must be 0 to 100");
            }
        }

        public boolean active() {
            return hide || lower > 0 || opacity < 100;
        }
    }

    /** Mobs that are not drawn while they die. */
    @Experimental
    record Dying(boolean bodies, boolean tags, boolean players, Set<Integer> keepIds) {
        public static final Dying NONE = new Dying(false, false, false, Set.of());

        public Dying {
            keepIds = Set.copyOf(keepIds);
        }

        public boolean active() {
            return bodies || tags;
        }
    }

    @Experimental
    enum BlockBursts { KEEP, OTHERS, ALL }

    /** Shares drawn per type. Safety exemptions override all general particle limits. */
    @Experimental
    record ParticleRules(Map<String, Integer> percent, Set<String> neverHide, double keepNear,
            double farDistance, BlockBursts blockBursts, boolean hideCracks) {
        public static final ParticleRules NONE = new ParticleRules(Map.of(), Set.of(), 0, 0, BlockBursts.KEEP, false);

        public ParticleRules {
            if (percent == null || neverHide == null || blockBursts == null || !Double.isFinite(keepNear)
                    || keepNear < 0 || !Double.isFinite(farDistance) || farDistance < 0) {
                throw new IllegalArgumentException("Invalid particle rules");
            }
            var shares = new HashMap<String, Integer>();
            percent.forEach((type, share) -> {
                if (share == null || share < 0 || share > 100) {
                    throw new IllegalArgumentException("Particle share must be 0 to 100");
                }
                shares.merge(id(type), share, Math::min);
            });
            var protectedIds = new HashSet<String>();
            for (String type : neverHide) protectedIds.add(id(type));
            percent = Map.copyOf(shares);
            neverHide = Set.copyOf(protectedIds);
        }

        private static String id(String type) {
            if (type == null || type.isBlank()) throw new IllegalArgumentException("Missing particle id");
            String name = type.strip().toLowerCase(Locale.ROOT);
            return name.contains(":") ? name : "minecraft:" + name;
        }

        public boolean active() {
            return !equals(NONE);
        }
    }

    /** Floating tree block displays, filtered by shape. */
    @Experimental
    record TreeDebris(boolean breaking, boolean runes, Set<String> blocks,
            boolean ghosts, boolean trail, Set<String> axes) {
        public TreeDebris(boolean breaking, boolean runes, Set<String> blocks) {
            this(breaking, runes, blocks, false, false, Set.of());
        }

        public static final TreeDebris NONE = new TreeDebris(false, false, Set.of());

        public TreeDebris {
            var ids = new HashSet<String>();
            for (String block : blocks) {
                if (block == null || block.isBlank()) throw new IllegalArgumentException("Missing block id");
                String id = block.strip().toLowerCase(Locale.ROOT);
                ids.add(id.contains(":") ? id : "minecraft:" + id);
            }
            blocks = Set.copyOf(ids);
            ids.clear();
            for (String axe : axes) {
                if (axe == null || axe.isBlank()) throw new IllegalArgumentException("Missing axe id");
                ids.add(axe.strip().toUpperCase(Locale.ROOT));
            }
            axes = Set.copyOf(ids);
        }

        public boolean active() {
            return (breaking || runes) && !blocks.isEmpty() || (ghosts || trail) && !axes.isEmpty();
        }
    }

    default boolean treeDebrisAvailable() { return false; }

    default long treeDebrisHidden() { return 0; }

    /** Throwing Axe trail packets suppressed since startup. */
    default long axeTrailHidden() { return 0; }

    /** Explicit ids, invisible stand head textures and dropped item ids.
     * @param damageNumbers hide floating damage numbers
     * @param displays      items shown in the air
     */
    @Experimental
    record Props(Set<Integer> ids, Set<String> wornHeads, Set<String> heldHeads, Set<String> groundItems,
            boolean damageNumbers, ItemDisplays displays) {
        public Props(Set<Integer> ids, Set<String> wornHeads, Set<String> heldHeads, Set<String> groundItems,
                boolean damageNumbers) {
            this(ids, wornHeads, heldHeads, groundItems, damageNumbers, ItemDisplays.NONE);
        }

        public Props(Set<Integer> ids, Set<String> wornHeads, Set<String> heldHeads, Set<String> groundItems) {
            this(ids, wornHeads, heldHeads, groundItems, false);
        }

        public static final Props NONE = new Props(Set.of(), Set.of(), Set.of(), Set.of());

        public Props {
            ids = Set.copyOf(ids);
            wornHeads = normalize(wornHeads, false);
            heldHeads = normalize(heldHeads, false);
            groundItems = normalize(groundItems, true);
            Objects.requireNonNull(displays, "displays");
        }

        private static Set<String> normalize(Set<String> values, boolean items) {
            var result = new HashSet<String>();
            for (String value : values) {
                if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing prop id");
                String id = value.strip();
                result.add(items && !id.contains(":") ? id.toUpperCase(Locale.ROOT) : id.toLowerCase(Locale.ROOT));
            }
            return Set.copyOf(result);
        }

        public boolean active() {
            return !ids.isEmpty() || !wornHeads.isEmpty() || !heldHeads.isEmpty() || !groundItems.isEmpty() || damageNumbers
                    || displays.active();
        }
    }

    /** Item displays to hide by SkyBlock item id.
     * @param always   hidden at any distance
     * @param near     hidden only within {@code distance} blocks of the camera
     */
    @Experimental
    record ItemDisplays(Set<String> always, Set<String> near, double distance) {
        public static final ItemDisplays NONE = new ItemDisplays(Set.of(), Set.of(), 0);

        public ItemDisplays {
            always = Props.normalize(always, true);
            near = Props.normalize(near, true);
            if (!(distance >= 0)) throw new IllegalArgumentException("distance: " + distance);
        }

        public boolean active() {
            return !always.isEmpty() || !near.isEmpty() && distance > 0;
        }
    }

    /** Hide the ending scene except the local player, unnamed armor stands and specified keeps. */
    @Experimental
    record EndScene(boolean hide, boolean keepPlayers, Set<Integer> keepIds, Set<String> keepTypes) {
        public static final EndScene NONE = new EndScene(false, true, Set.of(), Set.of());

        public EndScene {
            keepIds = Set.copyOf(keepIds);
            keepTypes = StatusIcons.ids(keepTypes);
        }
    }

    /**
     * Real players only. Head selects armor models, heads selects skulls and worn blocks.
     * @param opacity percent of the armor that stays visible, 0 hides it. Worn heads are always hidden whole
     */
    @Experimental
    record Armor(boolean others, boolean self, boolean head, boolean chest, boolean legs, boolean feet,
            boolean heads, boolean keepPreviews, int opacity) {
        public Armor(boolean others, boolean self, boolean head, boolean chest, boolean legs, boolean feet,
                boolean heads, boolean keepPreviews) {
            this(others, self, head, chest, legs, feet, heads, keepPreviews, 0);
        }

        public Armor {
            if (opacity < 0 || opacity > 90) throw new IllegalArgumentException("Invalid armor opacity");
        }

        public static final Armor NONE = new Armor(false, false, false, false, false, false, false, true);

        public boolean active() {
            return (others || self) && (head || chest || legs || feet || heads);
        }
    }

    /**
     * Brightness of an existing Night Vision effect.
     * @param strength percent of full brightness (0 to 100)
     * @param fade smooth, hold or vanilla ending
     * @param fadeSeconds duration of the smooth fade (0 to 10)
     */
    @Experimental
    record NightVision(int strength, String fade, int fadeSeconds) {
        /** Leave the vanilla intensity unchanged. */
        public static final NightVision NONE = new NightVision(100, "vanilla", 0);

        /** Reject invalid percentages, modes and fade lengths. */
        public NightVision {
            if (strength < 0 || strength > 100 || fadeSeconds < 0 || fadeSeconds > 10
                    || !("smooth".equals(fade) || "hold".equals(fade) || "vanilla".equals(fade))) {
                throw new IllegalArgumentException("Invalid Night Vision rule");
            }
        }

        /** Whether the renderer should adjust Night Vision. */
        public boolean active() { return !equals(NONE); }
    }

    /**
     * Drawing rules for entities left behind on SkyBlock.
     * @param tags hide frozen labels after nearby or dead bodies disappear
     * @param models hide frozen player-model mobs without their labels
     * @param flashStands hide newly loaded bare stands
     * @param graceTicks minimum stationary time without a partner, 20 to 200 ticks
     */
    @Experimental
    record Stale(boolean tags, boolean models, boolean flashStands, int graceTicks) {
        /** Draw all entities. */
        public static final Stale NONE = new Stale(false, false, false, 40);

        /** Reject grace times outside one to ten seconds. */
        public Stale {
            if (graceTicks < 20 || graceTicks > 200) throw new IllegalArgumentException("Invalid stale grace");
        }

        /** Whether any stale entity filter is enabled. */
        public boolean active() { return tags || models || flashStands; }
    }

    /** Whether the entity drawing hook is available. */
    default boolean staleAvailable() { return false; }

    /** Entities hidden since startup, counted once each. */
    default long staleHidden() { return 0; }

    /** Frozen entities hidden at the last scan. */
    default int staleNow() { return 0; }

    /** Whether the Night Vision intensity hook applied. */
    default boolean nightVisionAvailable() { return false; }

    default boolean cloudsAvailable() { return false; }
    default boolean skyFogAvailable() { return false; }

    /**
     * Cloud visibility, the share of Night Vision retained in air fog and the colour of the sky above the horizon.
     * @param color RGB, or -1 for the island's own sky
     */
    @Experimental
    record Sky(boolean hideClouds, int nightVisionPercent, int color) {
        public Sky(boolean hideClouds, int nightVisionPercent) {
            this(hideClouds, nightVisionPercent, -1);
        }

        public static final Sky NONE = new Sky(false, 100);

        public Sky {
            if (nightVisionPercent < 0 || nightVisionPercent > 100) {
                throw new IllegalArgumentException("Invalid sky brightness");
            }
            if (color < -1 || color > 0xFFFFFF) throw new IllegalArgumentException("Invalid sky colour");
        }

        public boolean active() { return hideClouds || nightVisionPercent < 100 || color >= 0; }
    }

    /** Last drawn percent, or -1 without an effect or active rule. */
    default int nightVisionShown() { return -1; }

    /** Whether the player armor layer hook applied. */
    default boolean armorAvailable() { return false; }

    /** Loaded players covered by the armor rule last tick, including self when selected. */
    default int armorPlayers() { return 0; }

    default boolean propsAvailable() { return false; }

    default long propsHidden() { return 0; }

    default long endSceneHidden() { return 0; }

    /**
     * What not to draw in small places, such as one puzzle room. Everything outside them stays as it is.
     * Rules of several features add up, except that a player kept by one of them always stays visible.
     * @param players other real players with their feet inside one of these boxes
     * @param keepPlayers names always drawn, ignoring case (party members)
     * @param particles particles near these points, after {@link io.github.maltenn.skyblockultimate.api.world.ParticleSent} saw them
     * @param titles regular expressions for whole titles without colours that a card already shows.
     *     A title with other text above or below it stays
     */
    @Experimental
    record Local(Set<Box> players, Set<String> keepPlayers, Set<Spot> particles, Set<String> titles) {
        /** Draws everything. */
        public static final Local NONE = new Local(Set.of(), Set.of(), Set.of(), Set.of());

        public Local {
            players = Set.copyOf(players);
            keepPlayers = keepPlayers.stream().map(n -> n.strip().toLowerCase(Locale.ROOT))
                    .filter(n -> !n.isEmpty()).collect(java.util.stream.Collectors.toUnmodifiableSet());
            particles = Set.copyOf(particles);
            titles = Set.copyOf(titles);
        }

        /** Hides players in one box. */
        public static Local players(Box box, Set<String> keep) {
            return new Local(Set.of(box), keep, Set.of(), Set.of());
        }

        /** Hides particles near these points. */
        public static Local particles(Set<Spot> spots) {
            return new Local(Set.of(), Set.of(), spots, Set.of());
        }

        /** Hides titles matching these expressions. */
        public static Local titles(Set<String> expressions) {
            return new Local(Set.of(), Set.of(), Set.of(), expressions);
        }
    }

    /**
     * A point with particles around it that a mark already explains.
     * @param radius blocks around the point or rim, above 0 and at most 32
     * @param ringRadius horizontal ring radius, zero for a single point
     * @param types particle ids such as {@code minecraft:firework}, empty for every type
     * @param color RGB a dust particle must have, -1 for any
     */
    @Experimental
    record Spot(Vec3 center, double radius, Set<String> types, double ringRadius, int color) {
        public Spot(Vec3 center, double radius, Set<String> types, double ringRadius) {
            this(center, radius, types, ringRadius, -1);
        }

        public Spot(Vec3 center, double radius, Set<String> types) {
            this(center, radius, types, 0);
        }

        public Spot {
            Objects.requireNonNull(center, "center");
            types = Set.copyOf(types);
            if (!(radius > 0) || radius > 32) throw new IllegalArgumentException("Spot radius must be above 0 and at most 32");
            if (!(ringRadius >= 0 && ringRadius <= 32)) throw new IllegalArgumentException("Ring radius must be 0 to 32");
        }
    }

    /** Changed limits of one feature. */
    interface Handle extends Subscription {
        void set(Limits limits);
    }

    /**
     * Positional fishing effects.
     * @param particles particle ids to drop outside the radius
     * @param radius protected distance in blocks from the bobber, zero disables filtering
     * @param sounds sound ids to thin outside the radius
     * @param soundGapMs minimum time between plays per id, zero mutes distant sounds
     * @param hideOwnChum skip the player's own bucket stands and labels
     */
    record FishingFocus(Set<String> particles, double radius, Set<String> sounds, int soundGapMs, boolean hideOwnChum) {
        public static final FishingFocus NONE = new FishingFocus(Set.of(), 0, Set.of(), 0);

        /** Keeps the player's own bucket visible. */
        public FishingFocus(Set<String> particles, double radius, Set<String> sounds, int soundGapMs) {
            this(particles, radius, sounds, soundGapMs, false);
        }

        public FishingFocus {
            particles = Set.copyOf(particles);
            sounds = Set.copyOf(sounds);
            if (!Double.isFinite(radius) || radius < 0 || soundGapMs < 0) {
                throw new IllegalArgumentException("Invalid fishing radius or sound gap");
            }
        }
    }

    /**
     * What not to draw. A count or distance of 0 means no limit.
     *
     * @param hideDecorativeStands invisible armor stands with no name and nothing worn (they draw nothing anyway)
     * @param nameTagDistance floating name tags and holograms farther than this many blocks are not drawn
     * @param maxNameTags at most this many floating name tags, nearest first
     * @param keepNames text that keeps a name tag always drawn when its name contains it (case ignored)
     * @param maxDamageNumbers at most this many floating damage numbers, nearest first
     * @param maxItems at most this many items lying on the ground, nearest first
     * @param hideOtherPlayers other real players (not NPCs) are not drawn
     * @param hiddenParticles particle type ids such as {@code minecraft:crit} that are not drawn
     * @param particlePercent share of the remaining particles that are drawn, 0 to 100
     * @param hideBiteMarker skip the selected fishing marker for this frame
     * @param hideOtherBobbers skip other hooks and their lines
     * @param hideChum skip other players' bucket stands and labels
     * @param fishingFocus rules for distant fishing particles and sounds
     * @param otherHooks crowd monitoring and hook-specific rules
     * @param distances drawing distances and exceptions by entity category
     * @param particles general particle and block effect rules
     * @param dying death animation and linked name tag rules
     * @param clutter vanilla effects to skip
     * @param statusIcons filter for HUD icons and optionally inventory effects
     * @param lava liquid appearance and fog distance
     * @param fire first-person flame adjustments
     * @param treeDebris floating tree block display rules
     * @param props dungeon props to skip
     * @param endScene ending scene and exemptions
     * @param armor player equipment layers to skip
     * @param nightVision brightness and ending of an existing Night Vision effect
     * @param stale stale entity drawing rules
     * @param sky cloud and fog rules
     * @param local rules for small places
     */
    record Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
            int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
            int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
            FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances, ParticleRules particles, Dying dying,
            Clutter clutter, Fire fire, StatusIcons statusIcons, Lava lava, TreeDebris treeDebris,
            Props props, EndScene endScene, Armor armor, NightVision nightVision, Stale stale, Sky sky, Local local) {
        /** Rules for named props and bodies only. */
        public static Limits of(Props props) {
            return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                    FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE, Clutter.NONE,
                    Fire.NONE, StatusIcons.NONE, Lava.NONE, TreeDebris.NONE, props, EndScene.NONE, Armor.NONE,
                    NightVision.NONE, Stale.NONE, Sky.NONE, Local.NONE);
        }

        /** Rules for small places only. */
        public static Limits of(Local local) {
            return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                    FishingFocus.NONE, OtherHooks.NONE, Distances.NONE, ParticleRules.NONE, Dying.NONE, Clutter.NONE,
                    Fire.NONE, StatusIcons.NONE, Lava.NONE, TreeDebris.NONE, Props.NONE, EndScene.NONE, Armor.NONE,
                    NightVision.NONE, Stale.NONE, Sky.NONE, local);
        }

        /** Creates limits without rules for small places. */
        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
            int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
            int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
            FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances, ParticleRules particles, Dying dying,
            Clutter clutter, Fire fire, StatusIcons statusIcons, Lava lava, TreeDebris treeDebris,
            Props props, EndScene endScene, Armor armor, NightVision nightVision, Stale stale, Sky sky) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, otherHooks, distances, particles, dying, clutter, fire, statusIcons, lava,
                    treeDebris, props, endScene, armor, nightVision, stale, sky, Local.NONE);
        }

        /** Creates limits that preserve the vanilla sky. */
        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
            int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
            int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
            FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances, ParticleRules particles, Dying dying,
            Clutter clutter, Fire fire, StatusIcons statusIcons, Lava lava, TreeDebris treeDebris,
            Props props, EndScene endScene, Armor armor, NightVision nightVision, Stale stale) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, otherHooks, distances, particles, dying, clutter, fire, statusIcons, lava,
                    treeDebris, props, endScene, armor, nightVision, stale, Sky.NONE);
        }

        /** Creates limits that leave stale entities visible. */
        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
            int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
            int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
            FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances, ParticleRules particles, Dying dying,
            Clutter clutter, Fire fire, StatusIcons statusIcons, Lava lava, TreeDebris treeDebris,
            Props props, EndScene endScene, Armor armor, NightVision nightVision) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, otherHooks, distances, particles, dying, clutter, fire, statusIcons, lava,
                    treeDebris, props, endScene, armor, nightVision, Stale.NONE);
        }

        /** Creates limits with vanilla Night Vision. */
        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
            int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
            int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
            FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances, ParticleRules particles, Dying dying,
            Clutter clutter, Fire fire, StatusIcons statusIcons, Lava lava, TreeDebris treeDebris,
            Props props, EndScene endScene, Armor armor) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, otherHooks, distances, particles, dying, clutter, fire, statusIcons, lava,
                    treeDebris, props, endScene, armor, NightVision.NONE);
        }

        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
            int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
            int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
            FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances, ParticleRules particles, Dying dying,
            Clutter clutter, Fire fire, StatusIcons statusIcons, Lava lava, TreeDebris treeDebris,
            Props props, EndScene endScene) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, otherHooks, distances, particles, dying, clutter, fire, statusIcons, lava,
                    treeDebris, props, endScene, Armor.NONE);
        }

        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
            int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
            int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
            FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances, ParticleRules particles, Dying dying,
            Clutter clutter, Fire fire, StatusIcons statusIcons, Lava lava, TreeDebris treeDebris) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, otherHooks, distances, particles, dying, clutter, fire, statusIcons, lava,
                    treeDebris, Props.NONE, EndScene.NONE);
        }

        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
            int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
            int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
            FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances, ParticleRules particles, Dying dying,
            Clutter clutter, Fire fire, StatusIcons statusIcons, Lava lava) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, otherHooks, distances, particles, dying, clutter, fire, statusIcons, lava, TreeDebris.NONE);
        }

        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
            int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
            int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
            FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances, ParticleRules particles, Dying dying,
            Clutter clutter, Fire fire, StatusIcons statusIcons) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, otherHooks, distances, particles, dying, clutter, fire, statusIcons, Lava.NONE);
        }

        /** Draws everything. */
        public static final Limits NONE = new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false);

        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
                int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
                int particlePercent) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, false);
        }

        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
                int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
                int particlePercent, boolean hideBiteMarker) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, false, false, FishingFocus.NONE);
        }

        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
                int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
                int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
                FishingFocus fishingFocus) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, OtherHooks.NONE);
        }

        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
                int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
                int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
                FishingFocus fishingFocus, OtherHooks otherHooks) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, otherHooks, Distances.NONE);
        }

        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
                int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
                int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
                FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, otherHooks, distances, ParticleRules.NONE);
        }

        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
                int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
                int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
                FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances, ParticleRules particles) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, otherHooks, distances, particles, Dying.NONE);
        }

        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
                int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
                int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
                FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances, ParticleRules particles, Dying dying) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, otherHooks, distances, particles, dying, Clutter.NONE);
        }

        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
                int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
                int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
                FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances, ParticleRules particles, Dying dying,
                Clutter clutter) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, otherHooks, distances, particles, dying, clutter, Fire.NONE);
        }

        public Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
                int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
                int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
                FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances, ParticleRules particles, Dying dying,
                Clutter clutter, Fire fire) {
            this(hideDecorativeStands, nameTagDistance, maxNameTags, keepNames, maxDamageNumbers, maxItems,
                    hideOtherPlayers, hiddenParticles, particlePercent, hideBiteMarker, hideOtherBobbers, hideChum,
                    fishingFocus, otherHooks, distances, particles, dying, clutter, fire, StatusIcons.NONE);
        }

        public Limits {
            Objects.requireNonNull(statusIcons, "statusIcons");
            Objects.requireNonNull(props, "props");
            Objects.requireNonNull(endScene, "endScene");
            Objects.requireNonNull(armor, "armor");
            Objects.requireNonNull(nightVision, "nightVision");
            Objects.requireNonNull(stale, "stale");
            Objects.requireNonNull(sky, "sky");
            Objects.requireNonNull(local, "local");
            Objects.requireNonNull(treeDebris, "treeDebris");
            Objects.requireNonNull(lava, "lava");
            Objects.requireNonNull(fire, "fire");
            Objects.requireNonNull(clutter, "clutter");
            Objects.requireNonNull(dying, "dying");
            Objects.requireNonNull(particles, "particles");
            Objects.requireNonNull(distances, "distances");
            Objects.requireNonNull(otherHooks, "otherHooks");
            Objects.requireNonNull(fishingFocus, "fishingFocus");
            keepNames = keepNames.stream().map(n -> n.strip().toLowerCase(Locale.ROOT)).filter(n -> !n.isEmpty()).toList();
            hiddenParticles = Set.copyOf(Objects.requireNonNull(hiddenParticles, "hiddenParticles"));
            if (nameTagDistance < 0 || maxNameTags < 0 || maxDamageNumbers < 0 || maxItems < 0) {
                throw new IllegalArgumentException("limits cannot be negative");
            }
            if (particlePercent < 0 || particlePercent > 100) {
                throw new IllegalArgumentException("particlePercent is 0 to 100");
            }
        }

        /** True when nothing is limited. */
        public boolean none() {
            return equals(NONE);
        }
    }

    /** Whether the lava model hook applied. */
    default boolean lavaAvailable() { return false; }

    /** Whether the lava fog hook applied. */
    default boolean lavaFogAvailable() { return false; }

    @Experimental
    record Lava(boolean see, int opacity, String tint, boolean clearFog) {
        public static final Lava NONE = new Lava(false, 100, "", false);

        public Lava {
            if (opacity < 10 || opacity > 100) throw new IllegalArgumentException("Lava opacity must be 10 to 100");
            if (!Set.of("ember", "red", "blue", "water").contains(tint) && !tint.matches("#[0-9a-f]{6}")
                    && (see || !tint.isEmpty())) {
                throw new IllegalArgumentException("Unknown lava tint");
            }
        }

        public boolean active() { return see || clearFog; }
    }

    /** A zero duration disables the timer rule. Explicit keeps take priority over hides. */
    @Experimental
    record StatusIcons(int lastingSeconds, boolean keepHarmful, Set<String> hide, Set<String> keep, boolean inventory) {
        public static final StatusIcons NONE = new StatusIcons(0, false, Set.of(), Set.of(), false);

        public StatusIcons {
            if (lastingSeconds < 0) throw new IllegalArgumentException("Negative status icon duration");
            hide = ids(hide);
            keep = ids(keep);
        }

        private static Set<String> ids(Set<String> names) {
            var ids = new HashSet<String>();
            for (String name : names) {
                if (name == null || name.isBlank()) throw new IllegalArgumentException("Missing effect id");
                String id = name.strip().toLowerCase(Locale.ROOT);
                ids.add(id.contains(":") ? id : "minecraft:" + id);
            }
            return Set.copyOf(ids);
        }

        public boolean active() {
            return lastingSeconds > 0 || !hide.isEmpty();
        }
    }
}
