package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;
import java.util.Locale;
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

    /** The limits in force now, merged over every open handle. */
    Limits current();

    /** Most recent client plan, with cumulative fishing counters since startup. */
    @Experimental
    record Stats(int otherHooksNear, int otherHooksHidden, int entitiesHidden, long fishingParticlesDropped,
            long soundsThinned, int fps, boolean available) {
        public static final int CROWD_RADIUS = 24;
        public static final Stats NONE = new Stats(0, 0, 0, 0, 0, 0, false);
    }

    default Stats stats() {
        return Stats.NONE;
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
     */
    record FishingFocus(Set<String> particles, double radius, Set<String> sounds, int soundGapMs) {
        public static final FishingFocus NONE = new FishingFocus(Set.of(), 0, Set.of(), 0);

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
     */
    record Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
            int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
            int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
            FishingFocus fishingFocus, OtherHooks otherHooks, Distances distances) {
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

        public Limits {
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
}
