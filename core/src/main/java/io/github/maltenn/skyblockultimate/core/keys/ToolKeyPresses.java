package io.github.maltenn.skyblockultimate.core.keys;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Which physical keys count as a tool key right now. A key gets its meaning at a new press and keeps it until it is let
 * go: the keyboard's own repeats, taking up the tool or putting it away never give a held key a second meaning.
 *
 * @param <K> a physical key or mouse button
 */
public final class ToolKeyPresses<K> {
    /** One of the game's own actions. Using an item is left out: it is neither moving nor breaking. */
    public enum Action {
        FORWARD("forward", "walks forward"),
        BACK("back", "walks back"),
        LEFT("left", "walks left"),
        RIGHT("right", "walks right"),
        JUMP("jump", "jumps"),
        SNEAK("sneak", "sneaks"),
        BREAK("break", "breaks");

        /** The last word of the key's name in Controls ({@code key.skyblockultimate.farm_<id>}). */
        public final String id;
        /** What the key does, in a sentence that begins with the key. */
        public final String does;

        Action(String id, String does) {
            this.id = id;
            this.does = does;
        }
    }

    /** Keys that count, each for its one action. */
    private final Map<K, Action> held = new HashMap<>();
    /** Keys kept from the game until they are let go, also after they stopped counting. */
    private final Set<K> taken = new HashSet<>();
    /** The key whose new press nobody has decided about yet. */
    private K fresh;
    private int clicks;

    /** The player pressed a key that was up. Whatever was believed about it before is over. */
    public void pressed(K key) {
        forget(key);
        fresh = key;
    }

    /** The keyboard repeats a held key: that is no press. */
    public void repeated() {
        fresh = null;
    }

    /** The player let go. The game always hears that too, so none of its own keys can stay down. */
    public void released(K key) {
        forget(key);
        fresh = null;
    }

    private void forget(K key) {
        held.remove(key);
        taken.remove(key);
    }

    /**
     * The game is about to count this key. Only here a new press becomes a tool key, so that a press used up earlier, by a
     * key combination for example, never acts a second time.
     *
     * @return true when the game must not count it
     */
    public boolean take(K key, Map<K, Action> bound, BooleanSupplier open) {
        if (key.equals(fresh)) {
            fresh = null;
            Action action = bound.get(key);
            if (action != null && open.getAsBoolean()) {
                held.put(key, action);
                taken.add(key);
                if (action == Action.BREAK) clicks++;
            }
        }
        return taken.contains(key);
    }

    public boolean taken(K key) {
        return taken.contains(key);
    }

    /** Keys kept from the game, for undoing what the game read from the keyboard itself. */
    public Set<K> taken() {
        return Set.copyOf(taken);
    }

    public boolean down(Action action) {
        return held.containsValue(action);
    }

    /** One press of the break key is one click, handed out once. */
    public boolean click() {
        if (clicks == 0) return false;
        clicks--;
        return true;
    }

    /** Nothing counts any more. The keys stay with us until the player lets go, so none starts its usual job now. */
    public void end() {
        held.clear();
        clicks = 0;
    }

    /** Drops what is not physically down any more, in case another mod kept the release from us. */
    public void check(Predicate<K> down) {
        held.keySet().removeIf(down.negate());
        taken.removeIf(down.negate());
    }

    public boolean idle() {
        return held.isEmpty() && taken.isEmpty() && clicks == 0;
    }
}
