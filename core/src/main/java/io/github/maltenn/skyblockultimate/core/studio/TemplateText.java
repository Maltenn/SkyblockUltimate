package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.core.custom.Template;
import java.util.ArrayList;
import java.util.List;

/**
 * A template as the player edits it: a value is one character of its own, so nobody has to know the braces.
 * {@link #source()} gives back exactly the text it was made from until something is edited.
 */
final class TemplateText {
    /** Characters nobody can type. */
    private static final int FIRST = 0xF0000;
    private static final int LAST = 0xFFFFD;
    private final List<String> values = new ArrayList<>();

    static boolean isValue(int codePoint) {
        return codePoint >= FIRST && codePoint <= LAST;
    }

    /** The field's text for a valid template. */
    String read(String source) {
        var out = new StringBuilder();
        int i = 0;
        while (i < source.length()) {
            if (source.startsWith("{{}", i)) {
                out.append('{');
                i += 3;
            } else if (source.charAt(i) == '{' && source.indexOf('}', i) > 0) {
                int end = source.indexOf('}', i) + 1;
                out.append(add(source.substring(i, end)));
                i = end;
            } else {
                i = plain(source, i, out);
            }
        }
        return out.toString();
    }

    /** One character as it is. One of ours that stood in the text already becomes a value that says itself. */
    private int plain(String text, int i, StringBuilder out) {
        int c = text.codePointAt(i);
        String same = Character.toString(c);
        out.append(isValue(c) ? add(same) : same);
        return i + same.length();
    }

    /** The character that stands for {@code {name:format}}. */
    String add(String placeholder) {
        values.add(placeholder);
        return Character.toString(FIRST + values.size() - 1);
    }

    /** The template for the field's text. */
    String source(String text) {
        var out = new StringBuilder();
        text.codePoints().forEach(c -> {
            if (isValue(c)) out.append(placeholder(c));
            else if (c == '{') out.append("{{}");
            else out.appendCodePoint(c);
        });
        return out.toString();
    }

    String placeholder(int codePoint) {
        int at = codePoint - FIRST;
        return at < values.size() ? values.get(at) : "";
    }

    /** The value's name inside the placeholder. */
    String name(int codePoint) {
        var names = Template.parse(placeholder(codePoint)).names();
        return names.isEmpty() ? "" : names.getFirst();
    }

    /** Text from outside, where {@code {skyblock.purse}} is a value and any other brace is a brace. */
    String paste(String text) {
        var out = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            int end = text.charAt(i) == '{' ? text.indexOf('}', i) + 1 : 0;
            if (text.startsWith("{{}", i)) {
                out.append('{');
                i += 3;
            } else if (end > 0 && valid(text.substring(i, end))) {
                out.append(add(text.substring(i, end)));
                i = end;
            } else {
                i = plain(text, i, out);
            }
        }
        return out.toString();
    }

    private static boolean valid(String placeholder) {
        try {
            return Template.parse(placeholder).names().getFirst().matches("[a-z0-9_.]*[a-z0-9][a-z0-9_.]*");
        } catch (IllegalArgumentException wrong) {
            return false;
        }
    }
}
