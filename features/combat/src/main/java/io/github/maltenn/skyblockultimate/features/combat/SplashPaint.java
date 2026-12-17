package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag;
import io.github.maltenn.skyblockultimate.features.combat.DamageSplash.Splash;
import java.util.ArrayList;
import java.util.List;

final class SplashPaint {
    static List<Span> paint(Tag tag, Splash splash, String number, boolean plain, int count) {
        int first = splash.frame().length();
        int end = tag.plain().length() - splash.close().length() - splash.suffix().length();
        List<Span> result = new ArrayList<>();
        if (!splash.frame().isEmpty()) {
            append(result, splash.frame(), style(tag, 0));
        }
        Span digit = style(tag, first);
        for (int i = 0; i < number.length(); i++) {
            int offset = Math.round((float) i * (end - first - 1) / Math.max(1, number.length() - 1));
            Span sample = style(tag, first + offset);
            append(result, number.substring(i, i + 1), plain ? digit : sample);
        }
        if (!splash.close().isEmpty()) {
            append(result, splash.close(), style(tag, end));
        }
        Span tail = digit;
        for (int i = end + splash.close().length(); i < tag.plain().length(); i++) {
            tail = style(tag, i);
            append(result, tag.plain().substring(i, i + 1), tail);
        }
        if (count > 1) {
            append(result, " ×" + count, tail);
        }
        return result.size() > 16 && !plain ? paint(tag, splash, number, true, count) : result;
    }

    private static Span style(Tag tag, int index) {
        for (Span span : tag.spans()) {
            index -= span.text().length();
            if (index < 0) {
                return span;
            }
        }
        throw new IllegalArgumentException("Missing digit style");
    }

    private static void append(List<Span> result, String text, Span style) {
        if (!result.isEmpty()) {
            Span last = result.getLast();
            if (last.rgb() == style.rgb() && last.bold() == style.bold()) {
                result.removeLast();
                text = last.text() + text;
            }
        }
        result.add(new Span(text, style.rgb(), style.bold()));
    }
}
