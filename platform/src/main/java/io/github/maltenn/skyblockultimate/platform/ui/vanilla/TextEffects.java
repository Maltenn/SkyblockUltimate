package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.item.LoreSpan;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * The moving colours of enchantments in our tooltips: a smooth rainbow that runs along maxed ones
 * and a foil glint that crosses the ultimate. Characters are marked with an insertion (the click
 * text chat uses, inert in a tooltip), so the marks survive restyling, slicing and wrapping. With
 * ambient motion off the colours stand still.
 */
public final class TextEffects {
    private static final String MARK = "skyblockultimate:lore:";
    /** The rainbow's stops, all near the same lightness so no letter drops out of the line. */
    private static final int[] STOPS = {0xFF7FB0, 0xFFA15E, 0xFFD75A, 0x8CE86B, 0x4FE0B8, 0x58C6FF, 0x8E9DFF, 0xCF8AFF};
    private static final int STEPS = 96;
    private static final int[] RAINBOW = new int[STEPS];
    private static final int FOIL_STEPS = 16;
    private static final int[] FOIL = new int[FOIL_STEPS + 1];
    /** Characters one rainbow spans, and how long it takes to pass. */
    private static final float SPAN = 13;
    private static final float PERIOD_MS = 4000;
    private static final float FOIL_PERIOD_MS = 5200;
    private static final int FOIL_REST = 34;
    private static final Map<Style, Style[]> STYLES = new HashMap<>();

    static {
        for (int i = 0; i < STEPS; i++) {
            float at = (float) i / STEPS * STOPS.length;
            int stop = (int) at;
            RAINBOW[i] = Colors.mix(0xFF000000 | STOPS[stop], 0xFF000000 | STOPS[(stop + 1) % STOPS.length], at - stop)
                    & 0xFFFFFF;
        }
        for (int i = 0; i <= FOIL_STEPS; i++) {
            FOIL[i] = Colors.mix(0xFFFF7FD8, 0xFFFFF0FB, (float) i / FOIL_STEPS) & 0xFFFFFF;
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
     * @param offset where this text starts on the rainbow, in characters, so lines do not repeat
     * @param timeMs the ambient clock
     */
    static FormattedCharSequence animate(FormattedCharSequence text, float offset, float timeMs) {
        return sink -> {
            int[] at = {0};
            return text.accept((index, style, codepoint) -> {
                int i = at[0]++;
                return sink.accept(index, switch (role(style)) {
                    case ENCHANT_MAX -> style(style, rainbowStep(i + offset, timeMs));
                    case ENCHANT_ULTIMATE -> style(style, STEPS + foilStep(i, timeMs));
                    default -> style;
                }, codepoint);
            });
        };
    }

    private static int rainbowStep(float character, float timeMs) {
        float turn = character / SPAN - timeMs / PERIOD_MS;
        return Math.floorMod((int) Math.floor(turn * STEPS), STEPS);
    }

    /** A highlight about four characters wide that crosses the name, then rests. */
    private static int foilStep(int character, float timeMs) {
        float head = timeMs % FOIL_PERIOD_MS / FOIL_PERIOD_MS * FOIL_REST;
        float near = Math.max(0, 1 - Math.abs(character - head) / 3.2f);
        return Math.round(near * near * (3 - 2 * near) * FOIL_STEPS);
    }

    private static Style style(Style base, int step) {
        if (STYLES.size() > 256) {
            STYLES.clear();
        }
        Style[] steps = STYLES.computeIfAbsent(base, ignored -> new Style[STEPS + FOIL_STEPS + 1]);
        if (steps[step] == null) {
            steps[step] = base.withColor(step < STEPS ? RAINBOW[step] : FOIL[step - STEPS]);
        }
        return steps[step];
    }
}
