package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import java.util.function.IntPredicate;

/**
 * The editing logic of a one-line text field, without any drawing: caret, selection, word jumps,
 * clipboard and limits. Positions are UTF-16 indices that never split a surrogate pair.
 */
public final class TextEditState {
    private final int maxLength;
    private final IntPredicate allowed;
    private String text = "";
    private int caret;
    private int anchor;

    /**
     * @param maxLength most characters allowed
     * @param allowed which code points may be typed or pasted; others are dropped
     */
    public TextEditState(int maxLength, IntPredicate allowed) {
        this.maxLength = maxLength;
        this.allowed = allowed;
    }

    public TextEditState() {
        this(256, cp -> cp >= 32 && cp != 127 && cp != '§');
    }

    public String text() {
        return text;
    }

    public int caret() {
        return caret;
    }

    public int selectionStart() {
        return Math.min(caret, anchor);
    }

    public int selectionEnd() {
        return Math.max(caret, anchor);
    }

    public boolean hasSelection() {
        return caret != anchor;
    }

    public String selectedText() {
        return text.substring(selectionStart(), selectionEnd());
    }

    public void setText(String value) {
        text = filter(value);
        caret = text.length();
        anchor = caret;
    }

    /** Replaces the selection (or inserts at the caret) with the allowed part of {@code input}. */
    public void insert(String input) {
        String clean = filter(input);
        int start = selectionStart();
        int end = selectionEnd();
        // A saved text can be longer than the limit: it can only shrink then.
        int room = Math.max(0, maxLength - (text.length() - (end - start)));
        if (room == 0 && clean.length() > 0) {
            return;
        }
        if (clean.length() > room) {
            int cut = room;
            if (cut > 0 && Character.isHighSurrogate(clean.charAt(cut - 1))) {
                cut--;
            }
            clean = clean.substring(0, cut);
        }
        text = text.substring(0, start) + clean + text.substring(end);
        caret = start + clean.length();
        anchor = caret;
    }

    public void typed(int codePoint) {
        insert(new String(Character.toChars(codePoint)));
    }

    /**
     * Handles an editing key.
     *
     * @return whether the key was used
     */
    public boolean key(KeyEvent event, Clipboard clipboard) {
        boolean extend = event.shift();
        boolean word = event.ctrl();
        switch (event.key()) {
            case LEFT -> move(word ? wordLeft(caret) : prev(caret), extend);
            case RIGHT -> move(word ? wordRight(caret) : next(caret), extend);
            case HOME -> move(0, extend);
            case END -> move(text.length(), extend);
            case BACKSPACE -> {
                if (!hasSelection()) {
                    anchor = word ? wordLeft(caret) : prev(caret);
                }
                insert("");
            }
            case DELETE -> {
                if (!hasSelection()) {
                    anchor = word ? wordRight(caret) : next(caret);
                }
                insert("");
            }
            case A -> {
                if (!word) {
                    return false;
                }
                anchor = 0;
                caret = text.length();
            }
            case C, X -> {
                if (!word) {
                    return false;
                }
                if (hasSelection()) {
                    clipboard.set(selectedText());
                    if (event.key() == Key.X) {
                        insert("");
                    }
                }
            }
            case V -> {
                if (!word) {
                    return false;
                }
                insert(clipboard.get());
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Puts the caret at a position, as a mouse click does. */
    public void moveTo(int index, boolean extend) {
        move(Math.max(0, Math.min(text.length(), index)), extend);
    }

    private void move(int index, boolean extend) {
        caret = index;
        if (!extend) {
            anchor = index;
        }
    }

    private int prev(int i) {
        return i <= 0 ? 0 : text.offsetByCodePoints(i, -1);
    }

    private int next(int i) {
        return i >= text.length() ? text.length() : text.offsetByCodePoints(i, 1);
    }

    private int wordLeft(int i) {
        int p = i;
        while (p > 0 && !Character.isLetterOrDigit(text.codePointBefore(p))) {
            p = prev(p);
        }
        while (p > 0 && Character.isLetterOrDigit(text.codePointBefore(p))) {
            p = prev(p);
        }
        return p;
    }

    private int wordRight(int i) {
        int p = i;
        while (p < text.length() && !Character.isLetterOrDigit(text.codePointAt(p))) {
            p = next(p);
        }
        while (p < text.length() && Character.isLetterOrDigit(text.codePointAt(p))) {
            p = next(p);
        }
        return p;
    }

    private String filter(String input) {
        StringBuilder out = new StringBuilder(input.length());
        input.codePoints().filter(allowed).forEach(out::appendCodePoint);
        return out.toString();
    }
}
