package io.github.maltenn.skyblockultimate.features.fishing;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ShareTemplate {
    private static final Pattern SLOT = Pattern.compile("\\{([^{}]*)}");
    private static final Pattern SPACE = Pattern.compile("[\\p{Z}\\p{Cc} ]+");

    private ShareTemplate() {}

    static String fill(String template, Map<String, Object> fields) {
        String line = SLOT.matcher(template).replaceAll(match ->
                Matcher.quoteReplacement(String.valueOf(fields.getOrDefault(match.group(1), ""))));
        return SPACE.matcher(line.replace("§", "")).replaceAll(" ").strip();
    }
}
