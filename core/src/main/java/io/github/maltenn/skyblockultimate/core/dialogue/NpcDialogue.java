package io.github.maltenn.skyblockultimate.core.dialogue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The NPC dialogue box's state (issue #179): what one NPC has said in a row as one running text, how much of it is
 * typed, how far the player has read it, and when the box goes. Pure state over a millisecond clock the caller passes
 * in; the platform feeds it chat lines and keys and draws it.
 *
 * <p>Marc, 2026-12-30: one longer text instead of one box after the other, never in the way, never slowing anything
 * down. So a further line is written on behind the last one, there is nothing to click through, and the box goes by
 * itself when there was time to read. One press of the key closes it at any moment. {@link #stepAside} takes it away
 * when the player does something else.
 *
 * <p>Some NPCs say a line and open their menu (Maddox, shops). In the recordings the menu opens in the same tick as the
 * line. So a first line waits {@link #HOLD_MS} before the box opens, {@link #menuOpened} drops the dialogue the menu
 * answers, and an NPC who did that gets no box from then on, until a whole visit of theirs brings no menu. Nothing here
 * sends anything anywhere; every line also stays in chat.
 */
public final class NpcDialogue {
    /** A line from the same NPC within this time of the last one continues the dialogue. */
    public static final double CONTINUE_MS = 8_000;
    /** How long a first line waits for a menu before the box opens. */
    public static final double HOLD_MS = 300;
    /** The same over the phone: a drill mechanic says two lines in 1.25 s and then opens the menu (recorded 2026-12-29). */
    public static final double CALL_HOLD_MS = 2_000;
    static final String PHONE = "✆";
    /** A menu this soon after a line is what the NPC was talking about. */
    public static final double MENU_MS = 3_000;
    /** Typing speed, characters per second: quicker than anybody reads, so nobody waits for a letter. */
    public static final double CHARS_PER_SECOND = 120;
    /** Reading speed, characters per second. */
    public static final double READ_PER_SECOND = 25;
    /** How long the box stays after everything is read: the next line of a talk often comes in this time. */
    public static final double LINGER_MS = 1_800;
    /** The same after the player gave an answer: only long enough for what the NPC says to it. */
    static final double ANSWERED_MS = 700;

    /** What a press of the key did. */
    public enum Step {
        /** No dialogue on screen: the key is passed on. */
        NONE,
        /** There was more than fits the box; now the next part shows. */
        MORE,
        /** The box closed. */
        CLOSED
    }

    /**
     * One of the answers the player can give.
     *
     * @param key the key that gives it, or empty when only a click does
     * @param again its first of two presses was made
     */
    public record Answer(String key, String label, boolean again) {
    }

    /** The last visit to an NPC who opens a menu: when they spoke last, and whether the menu came. */
    private record Visit(double at, boolean menu) {
    }

    private final List<String> lines = new ArrayList<>();
    /** Where each line ends in the text. */
    private final List<Integer> ends = new ArrayList<>();
    /** The lines as one text. */
    private String text = "";
    private String speaker;
    private boolean open;
    private double typed;
    private double read;
    private double tickedAt;
    /** When everything was read, or NaN. */
    private double readAt = Double.NaN;
    /** Characters that fit the box: text beyond them waits until the first of them are read. */
    private int room = Integer.MAX_VALUE;
    private double lastLineAt = Double.NEGATIVE_INFINITY;
    private double openedAt = Double.NEGATIVE_INFINITY;
    private double closedAt = Double.NEGATIVE_INFINITY;
    private boolean instant;
    private final double hold;
    /** A first line is waiting to see whether a menu follows. */
    private boolean waiting;
    private double waitingSince;
    private final Map<String, Visit> menuNpcs = new HashMap<>();
    private final List<String> heard = new ArrayList<>();
    private List<Answer> answers = List.of();
    /** The player gave an answer: what comes next is a new text. */
    private boolean replied;

    /** Opens the box as soon as a line arrives. */
    public NpcDialogue() {
        this(0);
    }

    /** @param hold how long a first line waits for a menu before the box opens, in milliseconds */
    public NpcDialogue(double hold) {
        this.hold = hold;
    }

    /** Reduce motion: text shows at once. */
    public void setInstant(boolean value) {
        instant = value;
    }

    /** How many characters the box holds. */
    public void setRoom(int characters) {
        room = Math.max(1, characters);
    }

    /** One NPC chat line. Returns true when it is (or will be) shown in the box. */
    public boolean offer(String who, String said, double now) {
        return offer(who, said, said, now);
    }

    /** @param words what the box shows of it, such as {@code said} in another language */
    public boolean offer(String who, String said, String words, double now) {
        Objects.requireNonNull(who);
        String line = said.strip();
        String shown = words.strip();
        if (line.isEmpty()) {
            return false;
        }
        Visit visit = menuNpcs.get(who);
        if (visit != null) {
            boolean goesOn = now - visit.at <= CONTINUE_MS;
            if (goesOn || visit.menu) {
                menuNpcs.put(who, new Visit(now, goesOn && visit.menu));
                return false;
            }
            menuNpcs.remove(who); // last time they only talked
        }
        boolean goesOn = !replied && who.equals(speaker) && (now - lastLineAt <= CONTINUE_MS || asking()) && (open || waiting);
        if (goesOn) {
            String more = shown.startsWith(PHONE) ? shown.substring(PHONE.length()).strip() : shown; // one call, one sign
            text += (sentence(text) ? " " : "\n") + more;
            lines.add(line);
            readAt = Double.NaN;
        } else {
            settle();
            lines.clear();
            ends.clear();
            lines.add(line);
            answers = List.of();
            replied = false;
            speaker = who;
            text = shown;
            typed = read = 0;
            readAt = Double.NaN;
            if (open || hold <= 0) {
                show(now);
            } else {
                waiting = true;
                waitingSince = now;
            }
        }
        ends.add(text.length());
        lastLineAt = now;
        return true;
    }

    /**
     * The game asks the player to pick an answer. The box opens for it, or goes on with it below what the NPC said, and
     * stays while the answers do.
     *
     * @param question what was asked, for a box that does not show the words of {@code who} yet
     */
    public void ask(String who, String question, List<Answer> choices, double now) {
        if (!(open || waiting) || replied || !who.equals(speaker)) {
            settle();
            lines.clear();
            ends.clear();
            speaker = who;
            text = question.strip();
            typed = read = text.length(); // only what was read before, or a few words
            readAt = now;
            replied = false;
        } else if (!question.isBlank() && !text.contains(question.strip())) {
            text += (sentence(text) ? " " : "\n") + question.strip();
            readAt = Double.NaN;
        }
        answers = List.copyOf(choices);
        show(now);
    }

    /** The same answers with other keys, or one of them pressed once. */
    public void answers(List<Answer> choices) {
        if (asking() && !answers.equals(choices)) {
            answers = List.copyOf(choices);
        }
    }

    /** An answer was given, or its time is over. The box goes soon, unless the NPC says something to it. */
    public void answered(double now) {
        if (asking()) {
            answers = List.of();
            replied = true;
            read = typed = text.length();
            readAt = now - LINGER_MS + ANSWERED_MS;
        }
    }

    public boolean asking() {
        return open && !answers.isEmpty();
    }

    public List<Answer> answers() {
        return answers;
    }

    /** Whether another sentence can follow in the same row. */
    private static boolean sentence(String text) {
        return ".!?…,;:-)\"'*~".indexOf(text.charAt(text.length() - 1)) >= 0;
    }

    private void show(double now) {
        waiting = false;
        tickedAt = now;
        if (!open) {
            openedAt = now;
        }
        open = true;
    }

    /** A menu opened from the world. When an NPC spoke just before, the menu is their answer: their next visits get no box. */
    public void menuOpened(double now) {
        menuNpcs.replaceAll((who, visit) -> now - visit.at <= MENU_MS ? new Visit(visit.at, true) : visit);
        if (speaker != null && now - lastLineAt <= MENU_MS && !menuNpcs.containsKey(speaker)) {
            menuNpcs.put(speaker, new Visit(lastLineAt, true));
            heard.addAll(lines); // tomorrow too, these words only announce a menu
        }
    }

    /** Types on, and closes the box when everything was read. */
    public void tick(double now) {
        if (waiting && now - waitingSince >= (text.startsWith(PHONE) ? CALL_HOLD_MS : hold)) {
            show(now);
        }
        if (!open) {
            return;
        }
        double passed = Math.max(0, now - tickedAt) / 1000;
        typed = typedAt(now);
        read = Math.min(typed, read + passed * READ_PER_SECOND);
        tickedAt = now;
        if (read < text.length()) {
            return;
        }
        if (Double.isNaN(readAt)) {
            readAt = now;
        } else if (now - readAt >= LINGER_MS && !asking()) {
            finish(now);
        }
    }

    private double typedAt(double now) {
        double most = Math.min(text.length(), read + room);
        return instant ? most : Math.max(typed, Math.min(most, typed + Math.max(0, now - tickedAt) * CHARS_PER_SECOND / 1000));
    }

    /** The key: closes the box, or shows the rest first when there is more than fits. */
    public Step advance(double now) {
        if (!open) {
            return Step.NONE;
        }
        tick(now);
        if (open && text.length() - read > room) {
            read = Math.min(text.length(), read + room);
            typed = Math.max(typed, read);
            return Step.MORE;
        }
        close(now);
        return Step.CLOSED;
    }

    /** The player closes the box: they know what it says. */
    public boolean close(double now) {
        if (!open) {
            return false;
        }
        read = text.length();
        finish(now);
        return true;
    }

    /** The player does something else: the box goes at once. Lines there was no time to read are not counted as heard. */
    public void stepAside(double now) {
        waiting = false;
        if (open) {
            finish(now);
        }
    }

    /** Hides the box at once (leaving SkyBlock, the setting switched off). */
    public void reset() {
        open = waiting = replied = false;
        answers = List.of();
        lines.clear();
        ends.clear();
        text = "";
        speaker = null;
        closedAt = Double.NEGATIVE_INFINITY;
    }

    private void finish(double now) {
        open = replied = false;
        closedAt = now;
        settle();
    }

    /** What was read in this text is no news from now on. */
    private void settle() {
        for (int i = 0; i < lines.size() && ends.get(i) <= read; i++) {
            heard.add(lines.get(i));
        }
        lines.clear();
        ends.clear();
    }

    /** The lines the player has read since the last call. */
    public List<String> takeHeard() {
        if (heard.isEmpty()) {
            return List.of();
        }
        List<String> out = List.copyOf(heard);
        heard.clear();
        return out;
    }

    public boolean open() {
        return open;
    }

    public String speaker() {
        return speaker == null ? "" : speaker;
    }

    /** Lines in the box. */
    public int count() {
        return lines.size();
    }

    /** Everything said in this dialogue, as one text. A line break where a line ended without a full stop. */
    public String text() {
        return text;
    }

    /** Characters of the text shown at {@code now}. */
    public int typedChars(double now) {
        return (int) typedAt(now);
    }

    public boolean typedOut(double now) {
        return typedChars(now) >= text.length();
    }

    /** When the box opened (for its fade in) and closed (for its fade out). */
    public double openedAt() {
        return openedAt;
    }

    public double closedAt() {
        return closedAt;
    }
}
