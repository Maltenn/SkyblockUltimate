package io.github.maltenn.skyblockultimate.core.ui;

import java.util.ArrayList;
import java.util.List;

/** Breaks a text into lines of a given width. */
public final class TextLines {
    private TextLines() {
    }

    /** At spaces, and inside a word that is wider than the room. */
    public static List<String> wrap(TextMeasurer measurer, String text, TextStyle style, float width) {
        var out = new ArrayList<String>();
        String left = text;
        while (measurer.width(left, style) > width) {
            int fits = 1;
            while (fits < left.length() && measurer.width(left.substring(0, fits + 1), style) <= width) fits++;
            int space = left.lastIndexOf(' ', fits);
            int cut = space > fits / 2 ? space + 1 : fits;
            if (cut < left.length() && Character.isLowSurrogate(left.charAt(cut)) && cut > 1) cut--;
            out.add(left.substring(0, cut));
            left = left.substring(cut);
        }
        out.add(left);
        return out;
    }
}
