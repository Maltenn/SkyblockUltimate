package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.StreamerPatterns.*;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.*;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;

record StreamerMasks(StreamerIds ids, Style style) implements DisplayMasks.Masker {
    record Style(String lobby, boolean chatCoords, boolean chatServers) {}

    @Override
    public List<Mask> masks(Surface surface, String line) {
        boolean servers = !style.lobby.equals("off");
        if (!servers && surface != Surface.CHAT) return List.of();
        int offset = line.length() - line.stripLeading().length();
        String text = line.strip();
        return switch (surface) {
            case SIDEBAR -> sidebar(text, offset);
            case TAB_LIST -> text.startsWith("Server:") ? server(TAB, text, offset) : List.of();
            case COMMAND_OUTPUT -> search(text, offset, true, false);
            case CHAT -> chat(text, offset, servers && style.chatServers);
        };
    }

    // Team owner fillers can occur even in the middle of an ID. Match clean text, then
    // project the result back onto the original offsets, leaving fillers untouched.
    private List<Mask> sidebar(String text, int offset) {
        TextPattern pattern = text.contains("/") ? SIDEBAR : text.contains("closing") ? CLOSING : null;
        if (pattern == null) return List.of();
        StringBuilder clean = new StringBuilder();
        int[] positions = new int[text.length()];
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int type = Character.getType(c);
            if (Character.isSurrogate(c) || type == Character.FORMAT || type == Character.PRIVATE_USE
                    || type == Character.CONTROL) continue;
            positions[clean.length()] = i;
            clean.append(Character.isSpaceChar(c) ? ' ' : c);
        }
        int leading = clean.length() - clean.toString().stripLeading().length();
        Matcher m = pattern.compiled().matcher(clean.toString().strip());
        if (!m.matches()) return List.of();
        Mask mask = id(m, leading);
        int start = positions[mask.start()];
        int end = positions[mask.end() - 1] + 1;
        var replacement = new StringBuilder(text.substring(start, end));
        for (int i = mask.start(); i < mask.end(); i++)
            replacement.setCharAt(positions[i] - start, mask.with().charAt(i - mask.start()));
        return List.of(new Mask(offset + start, offset + end, replacement.toString()));
    }

    private List<Mask> server(TextPattern pattern, String text, int offset) {
        Matcher m = pattern.compiled().matcher(text);
        return m.matches() && m.start("server") >= 0 ? List.of(id(m, offset)) : List.of();
    }

    private Mask id(Matcher m, int offset) {
        String real = m.group("server");
        return new Mask(offset + m.start("server"), offset + m.end("server"),
                style.lobby.equals("hide") ? ids.dots(real) : ids.fake(real));
    }

    private List<Mask> chat(String text, int offset, boolean servers) {
        int repeat = text.lastIndexOf("  ×");
        if (repeat > 0) text = text.substring(0, repeat);
        if (servers && text.startsWith("Sending ")) return server(SENDING, text, offset);
        if (servers && text.startsWith("Request ")) return server(REQUEST, text, offset);
        if (!text.contains(": ") || !servers && !style.chatCoords) return List.of();
        Matcher m = CHANNEL.compiled().matcher(text);
        if (!m.matches() && !m.usePattern(PRIVATE.compiled()).matches()
                && !m.usePattern(PUBLIC.compiled()).matches()) return List.of();
        return search(m.group("message"), offset + m.start("message"), servers, style.chatCoords);
    }

    private List<Mask> search(String body, int offset, boolean servers, boolean coords) {
        var out = new ArrayList<Mask>();
        if (servers) {
            Matcher m = TOKEN.compiled().matcher(body);
            while (out.size() < 16 && m.find()) out.add(id(m, offset));
        }
        if (coords) {
            Matcher m = COORDS.compiled().matcher(body);
            while (out.size() <= 13 && m.find()) {
                for (String axis : List.of("x", "y", "z")) {
                    char[] chars = m.group(axis).toCharArray();
                    for (int i = 0; i < chars.length; i++)
                        if (Character.isDigit(chars[i])) chars[i] = '•';
                    out.add(new Mask(offset + m.start(axis), offset + m.end(axis), new String(chars)));
                }
            }
        }
        return out;
    }
}
