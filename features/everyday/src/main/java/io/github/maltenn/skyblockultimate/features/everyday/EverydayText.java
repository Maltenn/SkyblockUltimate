package io.github.maltenn.skyblockultimate.features.everyday;

/** Menu and pet names are normally plain, but legacy formatted stacks can retain colour codes. */
final class EverydayText {
    private EverydayText() {}

    static String clean(String line) {
        int code = line.indexOf('§');
        if (code < 0) return line.strip();
        var plain = new StringBuilder(line.length());
        int start = 0;
        while (code >= 0 && code + 1 < line.length()) {
            plain.append(line, start, code);
            start = code + 2;
            code = line.indexOf('§', start);
        }
        return plain.append(line, start, line.length()).toString().strip();
    }
}
