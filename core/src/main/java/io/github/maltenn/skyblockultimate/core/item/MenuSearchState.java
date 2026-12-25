package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.MenuSearch;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.UnaryOperator;

/**
 * The text and focus of the menu search box, kept between menus. The platform feeds it typed
 * characters and keys while the box has focus; {@link #menuOpen} and {@link #menuClosed} keep the
 * query while the player moves between menus and drop it once no menu has been open for the keep
 * time.
 */
public final class MenuSearchState implements MenuSearch {
    public static final int MAX_LENGTH = 48;
    /** How long shown words wait for their menu, also when the player keeps none between menus. */
    private static final long AWAIT_SECONDS = 5;

    private final StringBuilder text = new StringBuilder();
    private boolean focused;
    private long closedAtNanos = -1;
    /** Words that wait for the menu a command just asked for. */
    private boolean awaited;
    /** The player's own words for an item id, from the feature that keeps them. */
    private UnaryOperator<String> tags = id -> "";
    private ItemSearch search = ItemSearch.parse("", this::tagsOf);
    private BooleanSupplier shown = () -> true;
    private Runnable listener = () -> { };

    /** @param change runs when the words change */
    public void onChange(Runnable change) {
        listener = change;
    }

    /** @param on whether the box is on, else features read no words */
    public void shownWhile(BooleanSupplier on) {
        shown = on;
    }

    @Override
    public String query() {
        return shown.getAsBoolean() ? search.text() : "";
    }

    @Override
    public void show(String words) {
        closedAtNanos = -1;
        awaited = true;
        set(words);
    }

    @Override
    public Filter filter(String words) {
        return ItemSearch.parse(words, this::tagsOf);
    }

    private String tagsOf(String id) {
        return tags.apply(id);
    }

    @Override
    public Subscription tags(Id owner, UnaryOperator<String> words) {
        tags = words;
        listener.run();
        return () -> {
            if (tags == words) {
                tags = id -> "";
                listener.run();
            }
        };
    }

    @Override
    public Text text(String name, String id, List<String> lore) {
        return new SearchText(name, id, lore);
    }

    public String text() {
        return text.toString();
    }

    public ItemSearch search() {
        return search;
    }

    public boolean focused() {
        return focused;
    }

    public void focus(boolean value) {
        focused = value;
    }

    /** A typed character; returns whether it was taken. */
    public boolean type(int codepoint) {
        if (!focused || Character.isISOControl(codepoint) || text.length() >= MAX_LENGTH) {
            return false;
        }
        text.appendCodePoint(codepoint);
        changed();
        return true;
    }

    /** Deletes the last character, or with {@code word} the last word. */
    public void backspace(boolean word) {
        if (text.isEmpty()) {
            return;
        }
        if (word) {
            int end = text.length();
            while (end > 0 && text.charAt(end - 1) == ' ') {
                end--;
            }
            int start = text.lastIndexOf(" ", end - 1) + 1;
            text.setLength(start);
        } else {
            text.setLength(text.offsetByCodePoints(text.length(), -1));
        }
        changed();
    }

    public void set(String value) {
        text.setLength(0);
        text.append(value, 0, Math.min(value.length(), MAX_LENGTH));
        changed();
    }

    public void clear() {
        set("");
    }

    /** A menu is open now; the query is kept. */
    public void menuOpen() {
        closedAtNanos = -1;
        awaited = false;
    }

    /** No menu is open (call each tick); after {@code keepSeconds} the query is cleared. */
    public void menuClosed(long nowNanos, long keepSeconds) {
        focused = false;
        if (closedAtNanos < 0) {
            closedAtNanos = nowNanos;
        }
        long keep = awaited ? Math.max(keepSeconds, AWAIT_SECONDS) : keepSeconds;
        if (!text.isEmpty() && nowNanos - closedAtNanos >= keep * 1_000_000_000L) {
            clear();
        }
    }

    private void changed() {
        String before = search.text();
        search = ItemSearch.parse(text.toString(), this::tagsOf);
        if (!search.text().equals(before)) listener.run();
    }
}
