package io.github.maltenn.skyblockultimate.core.note;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Which HUD cards came and went lately. A card that popped up when it should not have is often gone
 * again before the player has typed a note about it.
 */
public final class CardLog {
    private static final int LIMIT = 60;

    /**
     * @param text the words on the card when it appeared
     * @param hiddenAt when it left, or 0 while it is on screen
     */
    public record Shown(String card, String text, long shownAt, long hiddenAt) {
    }

    private final Map<String, Shown> visible = new LinkedHashMap<>();
    private final ArrayDeque<Shown> gone = new ArrayDeque<>();

    /** Called every few ticks with the cards on screen now. {@code text} runs only for a new card. */
    public void update(Set<String> now, Function<String, String> text, long millis) {
        if (now.equals(visible.keySet())) {
            return;
        }
        visible.values().removeIf(card -> {
            if (now.contains(card.card())) {
                return false;
            }
            gone.addLast(new Shown(card.card(), card.text(), card.shownAt(), millis));
            if (gone.size() > LIMIT) {
                gone.removeFirst();
            }
            return true;
        });
        for (String id : now) {
            visible.computeIfAbsent(id, key -> new Shown(key, text.apply(key), millis, 0));
        }
    }

    public List<Shown> visible() {
        return List.copyOf(visible.values());
    }

    /** Cards that left the screen at or after a time, the latest first. */
    public List<Shown> goneSince(long millis) {
        var out = new ArrayList<Shown>();
        for (Shown card : gone.reversed()) {
            if (card.hiddenAt() < millis) {
                break;
            }
            out.add(card);
        }
        return out;
    }
}
