package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Client-thread observations before rendering limits. Close the watch to release its ids. */
@Experimental
public interface Sounds {
    /** SkyBlock leggings id, positional sound ids and radius in blocks from the wearer's feet. */
    @Experimental
    record WornSource(Set<String> ids, String leggings, double blocks, boolean others, boolean self) {
        public WornSource {
            if (leggings.isBlank() || !(blocks >= 1 && blocks <= 16)) {
                throw new IllegalArgumentException("Expected leggings and a radius of 1 to 16 blocks");
            }
            var names = new HashSet<String>();
            for (String id : ids) {
                if (id.isBlank()) throw new IllegalArgumentException("Blank sound id");
                String name = id.trim().toLowerCase(Locale.ROOT);
                names.add(name.contains(":") ? name : "minecraft:" + name);
            }
            ids = Set.copyOf(names);
        }
    }

    /**
     * Stop local plays of these ids starting at a block centre near a player visibly wearing
     * these leggings. The nearest wearer decides, ties play. Never exposes who or where they are.
     */
    @Experimental
    default Subscription quietWorn(WornSource rule) { return () -> {}; }

    /** Plays stopped since startup for this leggings id. */
    @Experimental
    default long quietedWorn(String leggings) { return 0; }

    /** Whether the worn-source playback hook is installed and healthy. */
    @Experimental
    default boolean quietWornAvailable() { return false; }

    /**
     * Reduce positional playback after game volume limits. Empty source volume or pitch matches every one.
     * Watches still hear the play, so a feature that listens for a sound works while the player has it muted.
     */
    @Experimental
    record Level(Set<String> ids, java.util.OptionalDouble sourceVolume, java.util.OptionalDouble pitch, int percent) {
        /** Half of the 1/63 steps Hypixel's pitches come in. */
        public static final double SAME_PITCH = 0.5 / 63;

        public Level {
            ids = Set.copyOf(ids);
            if (percent < 0 || percent > 100) throw new IllegalArgumentException("Invalid sound level");
        }

        public Level(Set<String> ids, java.util.OptionalDouble sourceVolume, int percent) {
            this(ids, sourceVolume, java.util.OptionalDouble.empty(), percent);
        }
    }

    @Experimental
    default Subscription quiet(Level level) { return () -> {}; }

    /**
     * One exact kind of play: ids with the volume and pitch the server sent, both ends included.
     * @param gapMs zero mutes, otherwise each id plays once per gap
     */
    @Experimental
    record Exact(Set<String> ids, float minVolume, float maxVolume, float minPitch, float maxPitch, int gapMs) {
        public Exact {
            var names = new HashSet<String>();
            for (String id : ids) {
                if (id.isBlank()) throw new IllegalArgumentException("Blank sound id");
                String name = id.trim().toLowerCase(Locale.ROOT);
                names.add(name.contains(":") ? name : "minecraft:" + name);
            }
            ids = Set.copyOf(names);
            if (!(minVolume <= maxVolume) || !(minPitch <= maxPitch)) {
                throw new IllegalArgumentException("Empty volume or pitch range");
            }
            if (gapMs < 0 || gapMs > 600_000) throw new IllegalArgumentException("Invalid sound gap " + gapMs);
        }

        /** Any volume and pitch. */
        public static Exact any(Set<String> ids, int gapMs) {
            return new Exact(ids, 0, Float.MAX_VALUE, 0, Float.MAX_VALUE, gapMs);
        }

        public boolean matches(float volume, float pitch) {
            return volume >= minVolume && volume <= maxVolume && pitch >= minPitch && pitch <= maxPitch;
        }
    }

    /** Quiet only plays inside the volume and pitch range, until closed. Counted by {@link #quieted}. */
    @Experimental
    default Subscription quiet(Exact rule) { return () -> {}; }

    Subscription watch(Set<String> ids);

    /**
     * Every sound, for a short window where the server chooses the id, or for a list of what was just heard.
     * Each play then posts an event, so the listener does no more than note it.
     */
    default Subscription watchAll() { return () -> {}; }

    /** During synchronous SoundHeard delivery only, suppress this exact positional play locally. */
    @Experimental
    default void quietCurrent(SoundHeard play) {}

    boolean available();

    /**
     * Quiet exact positional sound ids until closed. Zero mutes, otherwise the longest
     * gap wins and allows one play per id per gap. Mute overrides every gap.
     * Ids are lower-cased and default to the minecraft namespace.
     * @throws IllegalArgumentException for blank ids or gaps outside 0..600000 milliseconds
     */
    default Subscription quiet(Map<String, Integer> gapMsById) { return () -> {}; }

    /** Plays stopped since startup across these ids, normalised as in {@link #quiet}. */
    default long quieted(Set<String> ids) { return 0; }

    /** Whether the playback hook is installed and quieting has not failed. */
    default boolean quietAvailable() { return false; }
}
