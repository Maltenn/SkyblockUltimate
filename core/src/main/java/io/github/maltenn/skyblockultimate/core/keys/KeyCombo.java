package io.github.maltenn.skyblockultimate.core.keys;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * A key with modifiers ({@code ctrl+g}), or up to three presses in order ({@code g h}). Key names are
 * the game's own without their prefix, mouse buttons keep {@code mouse.}. One plain key is left to the
 * game's Controls, which can bind it already.
 */
public record KeyCombo(List<Step> steps) {
    public static final int MAX_STEPS = 3;
    private static final Pattern NAME = Pattern.compile("[a-z0-9_.]{1,40}");
    /** The buttons the game cannot be played without. */
    private static final List<String> TAKEN = List.of("mouse.left", "mouse.right", "escape");

    public record Step(boolean ctrl, boolean shift, boolean alt, String key) {
        public Step {
            if (!NAME.matcher(key).matches()) throw new IllegalArgumentException("unknown key '" + key + "'");
            if (TAKEN.contains(key)) throw new IllegalArgumentException("the game needs that key");
        }

        /** More held modifiers than asked for still match: players sneak and sprint. */
        boolean matches(Step pressed) {
            return key.equals(pressed.key) && (!ctrl || pressed.ctrl) && (!shift || pressed.shift) && (!alt || pressed.alt);
        }

        int modifiers() {
            return (ctrl ? 1 : 0) + (shift ? 1 : 0) + (alt ? 1 : 0);
        }

        private String text() {
            return (ctrl ? "ctrl+" : "") + (shift ? "shift+" : "") + (alt ? "alt+" : "") + key;
        }

        private String label(UnaryOperator<String> names) {
            return (ctrl ? "Ctrl + " : "") + (shift ? "Shift + " : "") + (alt ? "Alt + " : "") + names.apply(key);
        }
    }

    public KeyCombo {
        steps = List.copyOf(steps);
        if (steps.isEmpty() || steps.size() > MAX_STEPS) throw new IllegalArgumentException("press 1 to 3 keys");
        if (steps.size() == 1 && steps.getFirst().modifiers() == 0) {
            throw new IllegalArgumentException("add Ctrl, Shift or Alt, or a second key");
        }
    }

    /** Whether this key is only held together with others, so it is never a step of its own. */
    public static boolean modifier(String key) {
        return key.matches("(left|right)\\.(control|shift|alt|win)");
    }

    public static KeyCombo parse(String text) {
        List<Step> steps = new ArrayList<>();
        for (String word : text.strip().toLowerCase(Locale.ROOT).split("\\s+")) {
            boolean ctrl = false, shift = false, alt = false;
            while (true) {
                if (word.startsWith("ctrl+")) ctrl = true;
                else if (word.startsWith("shift+")) shift = true;
                else if (word.startsWith("alt+")) alt = true;
                else break;
                word = word.substring(word.indexOf('+') + 1);
            }
            steps.add(new Step(ctrl, shift, alt, word));
        }
        return new KeyCombo(steps);
    }

    /** The saved form, which {@link #parse} reads. */
    public String text() {
        StringJoiner out = new StringJoiner(" ");
        for (Step step : steps) out.add(step.text());
        return out.toString();
    }

    /** As the player reads it, with the key names of their keyboard. */
    public String label(UnaryOperator<String> names) {
        return label(steps, names);
    }

    static String label(List<Step> steps, UnaryOperator<String> names) {
        StringJoiner out = new StringJoiner(", ");
        for (Step step : steps) out.add(step.label(names));
        return out.toString();
    }

    /** Whether this one is always complete before {@code other} can be. */
    public boolean blocks(KeyCombo other) {
        return steps.size() <= other.steps.size() && steps.equals(other.steps.subList(0, steps.size()));
    }
}
