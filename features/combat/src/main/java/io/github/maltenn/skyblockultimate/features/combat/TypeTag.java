package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.NameTagText.Edit;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class TypeTag {
    /** @param open types this player has not collected yet, marked as new */
    record Options(boolean shortNames, boolean keepIcon, Map<MobType, Integer> colours, Set<MobType> open) {
        Options(boolean shortNames, boolean keepIcon, Map<MobType, Integer> colours) {
            this(shortNames, keepIcon, colours, Set.of());
        }
    }

    static List<MobType> types(String plainLine) {
        return read(plainLine, null).orElse(List.of());
    }

    /** The types of the first line that has any: "MINIBOSS", "BOSS" or a speech bubble can float above the name. */
    static List<MobType> types(List<String> lines) {
        for (String line : lines) {
            var types = types(line);
            if (!types.isEmpty()) return types;
        }
        return List.of();
    }

    // A present but empty list means the icon run was entirely unknown.
    static Optional<List<MobType>> read(String line, Set<Integer> unknown) {
        var match = MobTypePatterns.TAG.compiled().matcher(line);
        if (!match.matches()) return Optional.empty();
        List<MobType> types = new ArrayList<>();
        match.group("icons").codePoints().forEach(cp -> {
            var type = MobType.of(cp);
            if (type.isPresent()) types.add(type.get());
            else if (unknown != null) unknown.add(cp);
        });
        return Optional.of(types);
    }

    static Optional<Edit> rewrite(Tag tag, Options options, Set<Integer> unknownOut) {
        var match = MobTypePatterns.TAG.compiled().matcher(tag.plain());
        if (!match.matches()) return Optional.empty();
        int start = match.start("icons");
        int end = match.end("icons");
        boolean known = false;
        // All accepted glyphs occupy one UTF-16 unit.
        for (int i = start; i < end; i++) {
            int cp = tag.plain().charAt(i);
            if (MobType.of(cp).isEmpty()) unknownOut.add(cp);
            else known = true;
        }
        if (!known || tag.plain().length() > 64
                || SpecialPatterns.CORRUPTED.compiled().matcher(tag.plain()).matches()) {
            return Optional.empty();
        }
        var result = fitted(tag, start, end, options);
        // The mark must never cost a tag its type names: without room for it, the tag is as it was before.
        if (result.isEmpty() && !options.open().isEmpty()) {
            result = fitted(tag, start, end, new Options(options.shortNames(), options.keepIcon(), options.colours()));
        }
        return result;
    }

    private static Optional<Edit> fitted(Tag tag, int start, int end, Options options) {
        var result = render(tag, start, end, options);
        if (result.isEmpty() && !options.shortNames()) {
            result = render(tag, start, end, new Options(true, options.keepIcon(), options.colours(), options.open()));
        }
        if (result.isEmpty() && options.keepIcon()) {
            result = render(tag, start, end, new Options(true, false, options.colours(), options.open()));
        }
        return result;
    }

    private static Optional<Edit> render(Tag tag, int start, int end, Options options) {
        List<Span> out = new ArrayList<>();
        slice(out, tag, 0, start);
        Span space = at(tag, end);
        for (int i = start; i < end; i++) {
            if (i > start) append(out, " ", space);
            Span style = at(tag, i);
            String glyph = tag.plain().substring(i, i + 1);
            MobType type = MobType.of(glyph.charAt(0)).orElse(null);
            if (type == null) {
                append(out, glyph, style);
            } else {
                String name = options.shortNames() ? type.shortName() : type.longName();
                if (options.open().contains(type)) name += " (new)";
                int rgb = options.colours().getOrDefault(type, style.rgb());
                append(out, new Span(options.keepIcon() ? glyph + name : name, rgb, style.bold()));
            }
        }
        slice(out, tag, end, tag.plain().length());
        if (out.size() > 16 || out.stream().mapToInt(span -> span.text().length()).sum() > 64) {
            return Optional.empty();
        }
        return Optional.of(Edit.text(out));
    }

    private static Span at(Tag tag, int offset) {
        for (Span span : tag.spans()) {
            offset -= span.text().length();
            if (offset < 0) return span;
        }
        throw new IndexOutOfBoundsException();
    }

    private static void slice(List<Span> out, Tag tag, int start, int end) {
        int offset = 0;
        for (Span span : tag.spans()) {
            int next = offset + span.text().length();
            int left = Math.max(offset, start);
            int right = Math.min(next, end);
            if (left < right) append(out, tag.plain().substring(left, right), span);
            if (next >= end) break;
            offset = next;
        }
    }

    private static void append(List<Span> out, String text, Span style) {
        append(out, new Span(text, style.rgb(), style.bold()));
    }

    private static void append(List<Span> out, Span span) {
        if (!out.isEmpty() && out.getLast().rgb() == span.rgb() && out.getLast().bold() == span.bold()) {
            span = new Span(out.removeLast().text() + span.text(), span.rgb(), span.bold());
        }
        out.add(span);
    }
}
