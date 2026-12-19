package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.item.LoreSpan;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * The moving colours of enchantments in our tooltips: calm gold on maxed ones and
 * pink on the ultimate, each crossed by a short glint now and then (round 9, Marc: the rainbow was
 * "too much"). Characters are marked with an insertion (the click
 * text chat uses, inert in a tooltip), so the marks survive restyling, slicing and wrapping. With
 * ambient motion off the colours stand still.
 */
public final class TextEffects {
    private static final String MARK = "skyblockultimate:lore:";
    private static final int FOIL_STEPS = 16;
    private static final int STEPS = FOIL_STEPS + 1;
    private static final int[] FOIL = new int[STEPS];
    private static final int[] GOLD = new int[STEPS];
    /** How long a maxed enchantment rests between glints; the glint crosses at the foil's pace. */
    private static final float GOLD_PERIOD_MS = 9000;
    private static final float FOIL_PERIOD_MS = 5200;
    private static final int FOIL_REST = 34;
    private static final Map<Style, Style[]> STYLES = new HashMap<>();

    static {
        for (int i = 0; i <= FOIL_STEPS; i++) {
            FOIL[i] = Colors.mix(0xFFFF7FD8, 0xFFFFF0FB, (float) i / FOIL_STEPS) & 0xFFFFFF;
            GOLD[i] = Colors.mix(0xFFEFC368, 0xFFFFF4D6, (float) i / FOIL_STEPS) & 0xFFFFFF;
        }
    }

    private TextEffects() {
    }

    /** The insertion that marks a run of lore, or {@code null} for plain text. */
    public static String mark(LoreSpan.Role role) {
        return role == LoreSpan.Role.TEXT ? null : MARK + role.name().toLowerCase(Locale.ROOT);
    }

    static LoreSpan.Role role(Style style) {
        String mark = style.getInsertion();
        if (mark == null || !mark.startsWith(MARK)) {
            return LoreSpan.Role.TEXT;
        }
        return switch (mark.substring(MARK.length())) {
            case "enchant" -> LoreSpan.Role.ENCHANT;
            case "enchant_max" -> LoreSpan.Role.ENCHANT_MAX;
            case "enchant_ultimate" -> LoreSpan.Role.ENCHANT_ULTIMATE;
            case "enchant_count" -> LoreSpan.Role.ENCHANT_COUNT;
            default -> LoreSpan.Role.TEXT;
        };
    }

    /** Whether any character of {@code text} is marked as part of an enchantment. */
    static boolean marked(FormattedCharSequence text) {
        boolean[] found = {false};
        text.accept((index, style, codepoint) -> {
            found[0] = role(style) != LoreSpan.Role.TEXT;
            return !found[0];
        });
        return found[0];
    }

    /**
     * {@code text} with marked characters in their moving colours.
     *
     * @param offset where this text starts in the glint, in characters, so lines do not light up together
     * @param timeMs the ambient clock
     */
    static FormattedCharSequence animate(FormattedCharSequence text, float offset, float timeMs) {
        return sink -> {
            int[] at = {0};
            return text.accept((index, style, codepoint) -> {
                int i = at[0]++;
                return sink.accept(index, switch (role(style)) {
                    case ENCHANT_MAX -> style(style, glint(i + offset, timeMs, GOLD_PERIOD_MS));
                    case ENCHANT_ULTIMATE -> style(style, STEPS + glint(i, timeMs, FOIL_PERIOD_MS));
                    default -> style;
                }, codepoint);
            });
        };
    }

    /** A highlight about four characters wide that crosses the name, then rests. */
    private static int glint(float character, float timeMs, float periodMs) {
        float head = timeMs % periodMs / FOIL_PERIOD_MS * FOIL_REST;
        float near = Math.max(0, 1 - Math.abs(character - head) / 3.2f);
        return Math.round(near * near * (3 - 2 * near) * FOIL_STEPS);
    }

    private static Style style(Style base, int step) {
        if (STYLES.size() > 256) {
            STYLES.clear();
        }
        Style[] steps = STYLES.computeIfAbsent(base, ignored -> new Style[2 * STEPS]);
        if (steps[step] == null) {
            steps[step] = base.withColor(step < STEPS ? GOLD[step] : FOIL[step - STEPS]);
        }
        return steps[step];
    }
}
