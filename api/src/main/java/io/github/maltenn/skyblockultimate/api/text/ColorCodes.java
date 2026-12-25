package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Colours as players type them in names and replacements: {@code &a}, {@code &#FF8800}, a fade over the
 * text that follows ({@code &#FF5555-#5555FFName}, up to six colours) and the styles {@code &l &m &n &o}.
 * A colour ends the styles before it, as in the game, and {@code &r} ends everything. A code that is
 * none of these stays in the text.
 */
@Experimental
public final class ColorCodes {
    private static final Pattern HEX = Pattern.compile("&(#[0-9a-fA-F]{6}(?:-#[0-9a-fA-F]{6}){0,5})");
    private static final int[] LEGACY = {
        0x000000, 0x0000aa, 0x00aa00, 0x00aaaa, 0xaa0000, 0xaa00aa, 0xffaa00, 0xaaaaaa,
        0x555555, 0x5555ff, 0x55ff55, 0x55ffff, 0xff5555, 0xff55ff, 0xffff55, 0xffffff
    };

    private ColorCodes() {
    }

    /** One run of text. A negative colour is the one the text would have without codes. */
    @Experimental
    public record Span(String text, int rgb, boolean bold, boolean italic, boolean underline, boolean strike) {
    }

    /** The visible runs in order; empty when the codes leave no text. */
    public static List<Span> parse(String text) {
        List<Span> spans = new ArrayList<>();
        List<Span> run = new ArrayList<>(); // everything under one colour choice
        int[] colors = {-1};
        boolean bold = false;
        boolean italic = false;
        boolean underline = false;
        boolean strike = false;
        Matcher hex = HEX.matcher(text);
        int start = 0;
        for (int i = text.indexOf('&'); i >= 0; i = text.indexOf('&', i)) {
            boolean custom = hex.region(i, text.length()).lookingAt();
            char code = custom || i + 1 == text.length() ? 0 : Character.toLowerCase(text.charAt(i + 1));
            if (!custom && (code == 0 || "0123456789abcdeflmnor".indexOf(code) < 0)) {
                i++;
                continue;
            }
            if (i > start) {
                run.add(new Span(text.substring(start, i), -1, bold, italic, underline, strike));
            }
            switch (code) {
                case 'l' -> bold = true;
                case 'o' -> italic = true;
                case 'n' -> underline = true;
                case 'm' -> strike = true;
                default -> {
                    color(run, colors, spans);
                    colors = custom ? stops(hex.group(1))
                            : new int[] {code == 'r' ? -1 : LEGACY[Character.digit(code, 16)]};
                    bold = italic = underline = strike = false;
                }
            }
            i = start = custom ? hex.end() : i + 2;
        }
        if (start < text.length()) {
            run.add(new Span(text.substring(start), -1, bold, italic, underline, strike));
        }
        color(run, colors, spans);
        return List.copyOf(spans);
    }

    /** The code of the game's own colour closest to this one, for places that know no others. */
    public static char nearest(int rgb) {
        int best = 0;
        int least = Integer.MAX_VALUE;
        for (int i = 0; i < LEGACY.length; i++) {
            int distance = 0;
            for (int shift = 16; shift >= 0; shift -= 8) {
                int gap = (LEGACY[i] >> shift & 255) - (rgb >> shift & 255);
                distance += gap * gap;
            }
            if (distance < least) {
                least = distance;
                best = i;
            }
        }
        return Character.forDigit(best, 16);
    }

    private static int[] stops(String codes) {
        String[] parts = codes.split("-");
        int[] colors = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            colors[i] = Integer.parseInt(parts[i].substring(1), 16);
        }
        return colors;
    }

    /** Moves the run to the result: in one colour as it is, in a fade character by character. */
    private static void color(List<Span> run, int[] colors, List<Span> result) {
        int length = run.stream().mapToInt(span -> span.text().codePointCount(0, span.text().length())).sum();
        int at = 0;
        for (Span span : run) {
            if (colors.length == 1) {
                result.add(colored(span, span.text(), colors[0]));
                continue;
            }
            for (int point : span.text().codePoints().toArray()) {
                result.add(colored(span, Character.toString(point), fade(colors, at++, length - 1)));
            }
        }
        run.clear();
    }

    private static Span colored(Span style, String text, int rgb) {
        return new Span(text, rgb, style.bold(), style.italic(), style.underline(), style.strike());
    }

    private static int fade(int[] colors, int at, int last) {
        double place = last == 0 ? 0 : (double) at * (colors.length - 1) / last;
        int index = Math.min((int) place, colors.length - 2);
        double part = place - index;
        int rgb = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int from = colors[index] >> shift & 255;
            int to = colors[index + 1] >> shift & 255;
            rgb |= (int) Math.round(from + (to - from) * part) << shift;
        }
        return rgb;
    }
}
