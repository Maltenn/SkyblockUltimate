package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Effect;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Inline;
import java.util.ArrayList;
import java.util.List;

/** Plain message offsets. A delimiter can be open only once, so nesting depth is bounded. */
record Markdown(boolean underscore, boolean underline, boolean spoilers) {
    private enum Mark {
        STAR(Effect.ITALIC, 1), BOLD(Effect.BOLD, 2), BOTH(Effect.BOLD, 3), STRIKE(Effect.STRIKE, 2),
        UNDER(Effect.UNDERLINE, 2), SINGLE(Effect.ITALIC, 1), SPOILER(Effect.SPOILER, 2);

        final Effect effect;
        final int width;

        Mark(Effect effect, int width) {
            this.effect = effect;
            this.width = width;
        }
    }

    private record Open(Mark mark, int start) {
        Inline close(int end, int base) {
            return new Inline(base + start, base + end, mark.width, mark.effect);
        }
    }

    boolean candidate(String text) {
        return text.indexOf('*') >= 0 || text.indexOf('~') >= 0
                || (underline || underscore) && text.indexOf('_') >= 0 || spoilers && text.indexOf('|') >= 0;
    }

    List<Inline> parse(String text, int base) {
        if (!candidate(text)) return List.of();
        var runs = new ArrayList<Inline>();
        var stack = new ArrayList<Open>(6);
        int length = text.length();
        for (int i = 0; i < length;) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c)) {
                if (c == '\n' || c == '\r') stack.clear();
                i++;
                continue;
            }
            if (i == 0 || Character.isWhitespace(text.charAt(i - 1))) {
                int end = i + 1;
                while (end < length && !Character.isWhitespace(text.charAt(end))) end++;
                if (link(text.substring(i, end))) {
                    stack.clear();
                    i = end;
                    continue;
                }
            }
            int start = i++;
            if (c == '\\' && i < length && "*_~|".indexOf(text.charAt(i)) >= 0) {
                char escaped = text.charAt(i);
                while (i < length && text.charAt(i) == escaped) i++;
                // A shrug contains a literal backslash before its arm.
                if (mark(escaped, i - start - 1) != null && !text.startsWith("\\_(", start))
                    runs.add(new Inline(base + start, base + start + 1, 0, Effect.REMOVE));
                continue;
            }
            if ("*_~|".indexOf(c) < 0) continue;
            while (i < length && text.charAt(i) == c) i++;
            int width = i - start;
            boolean close = start > 0 && !Character.isWhitespace(text.charAt(start - 1))
                    && (i == length || edge(text.charAt(i)));
            // Adjacent closing delimiters in **bold *italic*** or *italic **bold***.
            if (close && c == '*' && width == 3 && stack.size() >= 2) {
                Open inner = stack.getLast();
                Open outer = stack.get(stack.size() - 2);
                if (stars(inner.mark) && stars(outer.mark) && inner.start + inner.mark.width < start) {
                    runs.add(stack.removeLast().close(start + inner.mark.width, base));
                    runs.add(stack.removeLast().close(i, base));
                    continue;
                }
            }
            Mark mark = mark(c, width);
            if (mark == null) continue;
            if (close && !stack.isEmpty() && stack.getLast().mark == mark) {
                Open open = stack.removeLast();
                if (mark != Mark.SINGLE || !looksLikeName(text, open.start + 1, start))
                    runs.add(open.close(i, base));
                if (mark == Mark.BOTH) runs.add(new Inline(base + open.start, base + i, 3, Effect.ITALIC));
            } else if (i < length && !Character.isWhitespace(text.charAt(i))
                    && (start == 0 || edge(text.charAt(start - 1)))) {
                // A later opener of the same kind supersedes a dangling one.
                for (int j = 0; j < stack.size(); j++) {
                    if (stack.get(j).mark == mark) {
                        stack.subList(j, stack.size()).clear();
                        break;
                    }
                }
                stack.add(new Open(mark, start));
            }
        }
        return runs;
    }

    private Mark mark(char c, int width) {
        if (width == 1) return c == '*' ? Mark.STAR : c == '_' && underscore ? Mark.SINGLE : null;
        if (width == 3 && c == '*') return Mark.BOTH;
        if (width != 2) return null;
        return switch (c) {
            case '*' -> Mark.BOLD;
            case '~' -> Mark.STRIKE;
            case '_' -> underline ? Mark.UNDER : null;
            case '|' -> spoilers ? Mark.SPOILER : null;
            default -> null;
        };
    }

    private static boolean stars(Mark mark) {
        return mark == Mark.STAR || mark == Mark.BOLD;
    }

    private static boolean edge(char c) {
        return !Character.isLetterOrDigit(c) && c != '_' && c != '\\' && c != '/';
    }

    private static boolean link(String token) {
        if (token.contains("://") || token.contains("www.")) return true;
        int dot = token.indexOf('.');
        return dot > 0 && token.indexOf('/', dot) > dot;
    }

    // With underscore italics opted in, keep handles such as _Steve_ and _player42_.
    private static boolean looksLikeName(String text, int start, int end) {
        if (end - start > 14 || end - start < 2) return false;
        boolean handle = false;
        for (int i = start; i < end; i++) {
            char c = text.charAt(i);
            if (!Character.isLetterOrDigit(c) && c != '_') return false;
            if (!Character.isLowerCase(c)) handle = true;
        }
        return handle;
    }
}
