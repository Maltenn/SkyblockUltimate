package io.github.maltenn.skyblockultimate.core.keys;

import io.github.maltenn.skyblockultimate.core.custom.Expression;
import java.util.Objects;

/** A single parsed condition and the one command it can select. */
public record KeyVariant(Expression condition, String command) {
    public KeyVariant {
        Objects.requireNonNull(condition);
        command = checked(command);
    }

    static String checked(String raw) {
        if (raw.chars().anyMatch(c -> Character.isISOControl(c) || c == '§' || c == 0x2028 || c == 0x2029)) {
            throw new IllegalArgumentException("commands cannot contain line breaks, control characters or §");
        }
        String text = raw.strip();
        if (text.startsWith("/")) {
            text = text.substring(1).strip();
        }
        if (text.isEmpty()) {
            throw new IllegalArgumentException("the command is empty");
        }
        if (text.startsWith("/")) {
            throw new IllegalArgumentException("use only one leading slash");
        }
        if (text.length() > 256) {
            throw new IllegalArgumentException("commands are at most 256 characters");
        }
        if (KeyTemplate.hasValue(text.split(" ", 2)[0])) {
            throw new IllegalArgumentException("write the command itself, values come after it");
        }
        return text;
    }

    public static KeyVariant parse(String spec) {
        boolean quoted = false;
        for (int i = 0; i < spec.length(); i++) {
            char c = spec.charAt(i);
            if (quoted && c == '\\') {
                i++;
            } else if (c == '"') {
                quoted = !quoted;
            } else if (!quoted && spec.startsWith(" do ", i)) {
                return new KeyVariant(Expression.parse(spec.substring(0, i).strip()), spec.substring(i + 4));
            }
        }
        throw new IllegalArgumentException("write: <condition> do <command>");
    }
}
