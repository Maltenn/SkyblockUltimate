package io.github.maltenn.skyblockultimate.features.items;

import java.util.List;
import static io.github.maltenn.skyblockultimate.features.items.SearchPatterns.*;

record SignLayout(boolean isSearch, int queryLines, String query) {
    static final int LINE_CHARS = 15;
    record Split(String first, String rest, boolean shortened) {}

    static SignLayout read(List<String> lines) {
        if (lines.size() != 4) return new SignLayout(false, 0, "");
        boolean search = lines.subList(1, 4).stream().anyMatch(s -> PROMPT.compiled().matcher(s).matches());
        String second = lines.get(1);
        boolean one = MARKS.compiled().matcher(second).matches() || PROMPT.compiled().matcher(second).matches();
        String query = lines.getFirst().strip() + (one ? "" : " " + second.strip());
        return new SignLayout(search, one ? 1 : 2, query.strip());
    }

    Split split(String text, int maxChars) {
        String first = part(text.strip(), maxChars);
        String tail = text.strip().substring(first.length()).stripLeading();
        String rest = queryLines == 2 ? part(tail, maxChars) : "";
        return new Split(first, rest, rest.length() < tail.length());
    }

    private static String part(String text, int limit) {
        if (text.length() <= limit) return text;
        int space = text.lastIndexOf(' ', limit);
        return text.substring(0, space > 0 ? space : limit).stripTrailing();
    }
}
