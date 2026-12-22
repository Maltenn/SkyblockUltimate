package io.github.maltenn.skyblockultimate.core.item;

/**
 * The text and focus of the menu search box, kept between menus. The platform feeds it typed
 * characters and keys while the box has focus; {@link #menuOpen} and {@link #menuClosed} keep the
 * query while the player moves between menus and drop it once no menu has been open for the keep
 * time.
 */
public final class MenuSearchState implements io.github.maltenn.skyblockultimate.api.item.MenuSearch {
    private java.util.function.BooleanSupplier enabled = () -> true;
    private Runnable invalidate = () -> {};

    public void bind(java.util.function.BooleanSupplier enabled, Runnable invalidate) {
        this.enabled = enabled;
        this.invalidate = invalidate;
    }

    @Override public String query() { return enabled.getAsBoolean() ? search.text() : ""; }
    @Override public ItemSearch forQuery(String words) { return ItemSearch.parse(words); }
    @Override public boolean matches(String name, java.util.Optional<String> id, java.util.List<String> lore,
                                     java.util.OptionalDouble value) {
        return !enabled.getAsBoolean() || search.matches(name, id, lore, value);
    }

    public static final int MAX_LENGTH = 48;

    private final StringBuilder text = new StringBuilder();
    private boolean focused;
    private long closedAtNanos = -1;
    private ItemSearch search = ItemSearch.parse("");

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
    }

    /** No menu is open (call each tick); after {@code keepSeconds} the query is cleared. */
    public void menuClosed(long nowNanos, long keepSeconds) {
        focused = false;
        if (closedAtNanos < 0) {
            closedAtNanos = nowNanos;
        }
        if (!text.isEmpty() && nowNanos - closedAtNanos >= keepSeconds * 1_000_000_000L) {
            clear();
        }
    }

    private void changed() {
        search = ItemSearch.parse(text.toString());
        invalidate.run();
    }
}
