package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.annotation.Internal;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * State that outlives a feature restart, until the game closes. Hypixel opens a new connection on
 * every island change (docs/playtests/2026-12-21.md), which withdraws all values and starts every
 * feature again with fresh fields. "Warn once" memory and running clocks belong here instead.
 * Keep one in a static field; key what belongs to a profile by the profile yourself.
 */
@Experimental
public final class AcrossWarps<T> {
    private static final Set<AcrossWarps<?>> ALL = Collections.synchronizedSet(
            Collections.newSetFromMap(new WeakHashMap<>()));

    private final Map<Values, T> kept = Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<Values, String> profiles = Collections.synchronizedMap(new WeakHashMap<>());
    private final Supplier<T> fresh;

    public AcrossWarps(Supplier<T> fresh) {
        this.fresh = fresh;
        ALL.add(this);
    }

    /** One instance per running game, so replays and tests stay apart. */
    public T of(Values values) {
        return kept.computeIfAbsent(values, ignored -> fresh.get());
    }

    /** The same, for state of one profile. Asking for another profile starts fresh, as a tracker's session does. */
    public T of(Values values, String profile) {
        String previous = profiles.put(values, profile);
        if (previous != null && !previous.equals(profile)) kept.remove(values);
        return of(values);
    }

    /** The player goes on with another Minecraft account in the same running game: nothing of the last one stays. */
    @Internal
    public static void accountChanged(Values values) {
        synchronized (ALL) {
            ALL.forEach(state -> state.forget(values));
        }
    }

    /** Start over at the next {@code of}, as when the player turns the feature off. */
    public void forget(Values values) {
        kept.remove(values);
        profiles.remove(values);
    }
}
