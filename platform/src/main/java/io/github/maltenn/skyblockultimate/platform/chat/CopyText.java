package io.github.maltenn.skyblockultimate.platform.chat;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Clipboard text only. The game supplies the wrapping and legacy formatting. */
final class CopyText {
    enum Variant { MESSAGE, LINE, FORMATTED, WITH_HOVER }

    // ChatStyle adds two spaces and a count. GameTexts may reset the preceding style first.
    private static final Pattern CHIP = Pattern.compile("  ×\\d+\\z");
    private static final Pattern FORMATTED_CHIP = Pattern.compile("(?:§r)?  ×\\d+\\z");
    private static final Pattern SEPARATOR = Pattern.compile("[-▬=]{10,}");
    private static final Pattern CODE = Pattern.compile("§.");

    private CopyText() {
    }

    static Variant variant(boolean shift, boolean ctrl, boolean alt) {
        if (shift) return Variant.FORMATTED;
        if (ctrl) return Variant.LINE;
        return alt ? Variant.WITH_HOVER : Variant.MESSAGE;
    }

    static Variant variant(boolean modifiers, boolean shift, boolean ctrl, boolean alt) {
        return modifiers ? variant(shift, ctrl, alt) : Variant.MESSAGE;
    }

    static String build(Variant variant, String plainMessage, String formattedMessage, String plainLine,
            List<String> hovers) {
        if (variant == Variant.LINE) return plainLine.stripTrailing();
        if (variant == Variant.FORMATTED) {
            String text = FORMATTED_CHIP.matcher(formattedMessage.stripTrailing()).replaceFirst("").stripTrailing();
            return CODE.matcher(text).replaceAll("").isBlank() ? "" : text;
        }

        String message = clean(CHIP.matcher(plainMessage.stripTrailing()).replaceFirst(""));
        if (variant == Variant.MESSAGE) return message;
        Stream<String> details = hovers.stream().map(text -> clean(CODE.matcher(text).replaceAll(""))).distinct();
        return Stream.concat(Stream.of(message), details).filter(text -> !text.isBlank())
                .collect(Collectors.joining("\n\n"));
    }

    private static String clean(String text) {
        return text.lines().map(String::stripTrailing)
                .filter(line -> !SEPARATOR.matcher(line.stripLeading()).matches())
                .collect(Collectors.joining("\n")).stripTrailing();
    }
}
