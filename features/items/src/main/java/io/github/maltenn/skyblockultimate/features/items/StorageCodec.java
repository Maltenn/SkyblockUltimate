package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Details;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class StorageCodec {
    private StorageCodec() {}

    /** Version 2 added three fields a slot: soulbound, price key and fingerprint. Version 1 is still read. */
    static String encode(StoragePage page) { return encode(page, true); }

    private static String encode(StoragePage page, boolean details) {
        StringBuilder out = new StringBuilder(details ? "v2\n" : "v1\n").append(escape(page.title())).append('|')
                .append(page.size()).append('|').append(page.seenMillis());
        for (Slot slot : page.slots()) {
            out.append('\n').append(slot.index()).append('|').append(escape(slot.itemId())).append('|')
                    .append(escape(slot.skyblockId().orElse(""))).append('|').append(slot.count()).append('|')
                    .append(escape(slot.name()));
            if (details) {
                out.append('|').append(slot.soulbound() ? 1 : 0).append('|')
                        .append(escape(slot.details().map(Details::priceKey).orElse(""))).append('|')
                        .append(escape(slot.details().flatMap(Details::fingerprint).orElse("")));
            }
        }
        return out.toString();
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("|", "\\p").replace("\n", "\\n").replace("\r", "\\r");
    }

    private static String read(String text) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\') {
                c = switch (text.charAt(++i)) {
                    case '\\' -> '\\';
                    case 'p' -> '|';
                    case 'n' -> '\n';
                    case 'r' -> '\r';
                    default -> throw new IllegalArgumentException("Unknown storage escape");
                };
            }
            result.append(c);
        }
        return result.toString();
    }

    static Optional<StoragePage> decode(PageId id, String encoded) {
        if (encoded == null) return Optional.empty();
        boolean details = encoded.startsWith("v2\n");
        if (!details && !encoded.startsWith("v1\n")) return Optional.empty();
        try {
            String[] lines = encoded.split("\n", -1);
            String[] meta = lines[1].split("\\|", -1);
            if (meta.length != 3 || meta[0].isBlank()) return Optional.empty();
            int size = Integer.parseInt(meta[1]);
            long seen = Long.parseLong(meta[2]);
            if (!StorageLayout.validSize(size) || seen < 0 || lines.length > size + 2) return Optional.empty();
            List<Slot> slots = new ArrayList<>();
            boolean[] used = new boolean[size];
            for (int i = 2; i < lines.length; i++) {
                String[] fields = lines[i].split("\\|", -1);
                if (fields.length != (details ? 8 : 5) || fields[1].isBlank()) return Optional.empty();
                int index = Integer.parseInt(fields[0]);
                int count = Integer.parseInt(fields[3]);
                if (index < 0 || index >= size || used[index] || count < 1) return Optional.empty();
                used[index] = true;
                Optional<String> skyblock = Optional.of(read(fields[2])).filter(s -> !s.isBlank());
                Optional<Details> more = details && !fields[6].isEmpty() ? Optional.of(new Details(read(fields[6]),
                        Optional.of(read(fields[7])).filter(s -> !s.isEmpty()))) : Optional.empty();
                slots.add(new Slot(index, read(fields[1]), skyblock, count, read(fields[4]),
                        details && fields[5].equals("1"), more));
            }
            StoragePage page = new StoragePage(id, read(meta[0]), size, slots, seen);
            // Reject non-canonical numbers, raw line breaks and overlong fields.
            return encode(page, details).equals(encoded) ? Optional.of(page) : Optional.empty();
        } catch (IllegalArgumentException | IndexOutOfBoundsException malformed) {
            return Optional.empty();
        }
    }
}
