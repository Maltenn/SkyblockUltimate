package io.github.maltenn.skyblockultimate.features.items;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.CRC32;

final class SackCodec {
    private SackCodec() {}

    record Saved(SackBook.Sack sack, List<SackBook.Entry> entries) {}
    record Meta(String index, String timestamp) {}
    record Index(List<String> slugs, long lastUnaccountedMillis) {}

    static Meta encodeMeta(Collection<String> slugs, long lastUnaccountedMillis) {
        return new Meta(String.join(",", new TreeSet<>(slugs)), Long.toString(lastUnaccountedMillis));
    }

    static Optional<Index> decodeMeta(String index, String timestamp) {
        if (index == null || timestamp == null) return Optional.empty();
        try {
            List<String> slugs = index.isEmpty() ? List.of() : List.of(index.split(",", -1));
            long time = Long.parseLong(timestamp);
            if (time < 0 || slugs.stream().anyMatch(s -> !s.matches("[a-z0-9_]+"))
                    || !encodeMeta(slugs, time).equals(new Meta(index, timestamp))) return Optional.empty();
            return Optional.of(new Index(slugs, time));
        } catch (NumberFormatException invalid) {
            return Optional.empty();
        }
    }

    private static String escape(String field) {
        return field.replace("%", "%25").replace("\\", "%5C").replace("|", "%7C").replace("\n", "%0A").replace("\r", "%0D");
    }

    private static String unescape(String field) {
        return field.replace("%0D", "\r").replace("%0A", "\n").replace("%7C", "|").replace("%5C", "\\").replace("%25", "%");
    }

    static String encode(String slug, SackBook.Sack sack, Collection<SackBook.Entry> entries) {
        StringBuilder text = new StringBuilder("v1\n").append(slug).append('|').append(escape(sack.name()))
                .append('|').append(sack.readMillis());
        entries.stream().filter(e -> slug.equals(e.slug())).sorted(Comparator.comparing(SackBook.Entry::key))
                .forEach(e -> text.append('\n').append(escape(e.name())).append('|').append(escape(e.id().orElse("")))
                        .append('|').append(e.amount()).append('|').append(e.capacity().orElse(0)).append('|')
                        .append(e.approx()).append('|').append(e.certainty()).append('|').append(e.changedMillis()));
        CRC32 checksum = new CRC32();
        checksum.update(text.toString().getBytes(StandardCharsets.UTF_8));
        return text.append('\n').append(checksum.getValue()).toString();
    }

    static Optional<Saved> decode(String slug, String text) {
        if (text == null || !text.startsWith("v1\n")) return Optional.empty();
        try {
            String[] lines = text.split("\n", -1);
            String[] header = lines[1].split("\\|", -1);
            var sack = new SackBook.Sack(unescape(header[1]), Long.parseLong(header[2]));
            if (!header[0].equals(slug) || sack.name().isBlank() || sack.readMillis() < SackBook.Sack.UNREAD)
                return Optional.empty();
            List<SackBook.Entry> entries = new ArrayList<>();
            Set<String> keys = new HashSet<>();
            for (int i = 2; i < lines.length - 1; i++) {
                String[] fields = lines[i].split("\\|", -1);
                String name = unescape(fields[0]);
                Optional<String> id = Optional.of(unescape(fields[1])).filter(s -> !s.isBlank());
                String key = SackReading.key(name, id);
                long amount = Long.parseLong(fields[2]);
                long cap = Long.parseLong(fields[3]);
                boolean approx = Boolean.parseBoolean(fields[4]);
                long changed = Long.parseLong(fields[6]);
                if (name.isBlank() || amount < 0 || cap < 0 || (approx && cap == 0) || changed < 0
                        || !keys.add(key)) return Optional.empty();
                entries.add(new SackBook.Entry(key, name, id, slug, amount,
                        cap == 0 ? OptionalLong.empty() : OptionalLong.of(cap), approx,
                        SackBook.Certainty.valueOf(fields[5]), changed));
            }
            if (!encode(slug, sack, entries).equals(text)) return Optional.empty();
            return Optional.of(new Saved(sack, List.copyOf(entries)));
        } catch (IllegalArgumentException | IndexOutOfBoundsException corrupt) {
            return Optional.empty();
        }
    }
}
