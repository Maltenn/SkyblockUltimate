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
     */
    record Limits(boolean hideDecorativeStands, int nameTagDistance, int maxNameTags, List<String> keepNames,
            int maxDamageNumbers, int maxItems, boolean hideOtherPlayers, Set<String> hiddenParticles,
            int particlePercent, boolean hideBiteMarker, boolean hideOtherBobbers, boolean hideChum,
            FishingFocus fishingFocus) {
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

        public Limits {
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
