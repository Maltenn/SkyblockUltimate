package io.github.maltenn.skyblockultimate.core.dialogue;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The NPC dialogue box's state (issue #179): the lines one NPC has said in a row, which one is on
 * screen, how much of it has been typed, and when it moves on. Pure state over a millisecond
 * clock the caller passes in; the platform feeds it chat lines and keys and draws it.
 *
 * <p>Rules (the "Key safety" comment on #179): lines advance on their own, so the key is only a
 * shortcut; the last line closes itself. {@link #advance} first finishes the typing, then goes to
 * the next line, and on the last line closes. {@link #close} (Escape) closes the whole dialogue:
 * the rest of what that NPC is saying is not shown until they pause. Nothing here sends anything
 * anywhere; every line also stays in chat.
 */
public final class NpcDialogue {
    /** A line from the same NPC within this time of the last one continues the dialogue. */
    public static final double CONTINUE_MS = 8_000;
    /** After Escape, that NPC's lines stay in chat only until they pause this long. */
    public static final double MUTE_MS = 4_000;
    /** Typing speed, characters per second. */
    public static final double CHARS_PER_SECOND = 45;

    /** What a press of the next-line key did. */
    public enum Step {
        /** No dialogue on screen: the key is passed on. */
        NONE,
        /** The line was still typing; now it shows in full. */
        TYPED,
        /** The next line. */
        NEXT,
        /** The last line was read: the box closed. */
        CLOSED
    }

    private final List<String> lines = new ArrayList<>();
    private String speaker;
    private int index;
    private boolean open;
    private double lineStart;
    /** When the current line finished typing, or NaN while it types. */
    private double typedAt = Double.NaN;
    private double lastLineAt = Double.NEGATIVE_INFINITY;
    private double openedAt = Double.NEGATIVE_INFINITY;
    private double closedAt = Double.NEGATIVE_INFINITY;
    private String muted;
    private double mutedUntil = Double.NEGATIVE_INFINITY;
    private boolean instant;

    /** Reduce motion: lines show in full at once. */
    public void setInstant(boolean value) {
        instant = value;
    }

    /**
     * One NPC chat line. Returns true when it is (or will be) shown in the box; false when the
     * player closed this NPC's dialogue with Escape and the NPC has not paused since.
     */
    public boolean offer(String who, String text, double now) {
        Objects.requireNonNull(who);
        Objects.requireNonNull(text);
        String line = text.strip();
        if (line.isEmpty()) {
            return false;
        }
        if (who.equals(muted) && now < mutedUntil) {
            mutedUntil = now + MUTE_MS;
            return false;
        }
        muted = null;
        boolean continues = who.equals(speaker) && now - lastLineAt <= CONTINUE_MS && !lines.isEmpty();
        if (!continues) {
            lines.clear();
            speaker = who;
            index = 0;
            lines.add(line);
            startLine(now);
            if (!open) {
                openedAt = now;
            }
            open = true;
        } else {
            lines.add(line);
            if (!open) {
                // It had closed itself after the last line; the NPC carries on.
                index = lines.size() - 1;
                startLine(now);
                open = true;
                openedAt = now;
            }
        }
        lastLineAt = now;
        return true;
    }

    /** Moves on by itself: a fully typed line waits its reading time, then the next one or the end. */
    public void tick(double now) {
        if (!open) {
            return;
        }
        if (Double.isNaN(typedAt) && typedChars(now) >= line().length()) {
            typedAt = lineStart + typingMillis(line());
        }
        if (!Double.isNaN(typedAt) && now - typedAt >= readMillis(line())) {
            if (index < lines.size() - 1) {
                index++;
                startLine(now);
            } else {
                finish(now);
            }
        }
    }

    /** The next-line key. */
    public Step advance(double now) {
        if (!open) {
            return Step.NONE;
        }
        if (!typedOut(now)) {
            typedAt = now;
            return Step.TYPED;
        }
        if (index < lines.size() - 1) {
            index++;
            startLine(now);
            return Step.NEXT;
        }
        finish(now);
        return Step.CLOSED;
    }

    /** Escape: closes the whole dialogue; the rest of what this NPC says now stays in chat only. */
    public boolean close(double now) {
        if (!open) {
            return false;
        }
        muted = speaker;
        mutedUntil = now + MUTE_MS;
        finish(now);
        lines.clear();
        return true;
    }

    /** Hides the box at once (leaving SkyBlock, the setting switched off). */
    public void reset() {
        open = false;
        lines.clear();
        speaker = null;
        muted = null;
        closedAt = Double.NEGATIVE_INFINITY;
    }

    private void finish(double now) {
        open = false;
        closedAt = now;
    }

    private void startLine(double now) {
        lineStart = now;
        typedAt = instant ? now : Double.NaN;
    }

    public boolean open() {
        return open;
    }

    public String speaker() {
        return speaker == null ? "" : speaker;
    }

    /** The line on screen, counted from 1. */
    public int number() {
        return index + 1;
    }

    /** Lines said so far in this dialogue. */
    public int count() {
        return lines.size();
    }

    public boolean last() {
        return index >= lines.size() - 1;
    }

    public String line() {
        return lines.isEmpty() ? "" : lines.get(Math.min(index, lines.size() - 1));
    }

    /** Characters of the current line shown at {@code now}. */
    public int typedChars(double now) {
        String line = line();
        if (instant || !Double.isNaN(typedAt)) {
            return line.length();
        }
        return (int) Math.min(line.length(), Math.max(0, (now - lineStart) * CHARS_PER_SECOND / 1000));
    }

    public boolean typedOut(double now) {
        return typedChars(now) >= line().length();
    }

    /** When the box opened (for its fade in) and closed (for its fade out). */
    public double openedAt() {
        return openedAt;
    }

    public double closedAt() {
        return closedAt;
    }

    static double typingMillis(String line) {
        return line.length() * 1000 / CHARS_PER_SECOND;
    }

    /** How long a typed line stays before the next: 1.6 s plus 45 ms a character, at most 7 s. */
    static double readMillis(String line) {
        return Math.min(7_000, 1_600 + 45.0 * line.length());
    }
}
