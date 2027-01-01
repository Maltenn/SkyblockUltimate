package io.github.maltenn.skyblockultimate.features.items;

import static java.nio.charset.StandardCharsets.UTF_8;

import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Details;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeValue;
import java.util.List;
import java.util.Optional;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

final class StorageCodec {
    private StorageCodec() {}

    /** A page is far below this; a damaged file must not fill the memory. */
    private static final int MOST_BYTES = 1 << 20;

    /**
     * Version 2 added three fields a slot: soulbound, price key and fingerprint. Version 3 adds the tooltip
     * and is deflated, since 45 tooltips repeat themselves. Version 4 adds what was put into gear, before the
     * tooltip, for a page that has any. Version 5 adds the resale share and missing part count. All older versions are still read.
     */
    static String encode(StoragePage page) {
        if (page.slots().stream().anyMatch(slot -> !upgrades(slot).equals(UpgradeValue.NONE))) {
            return "v5\n" + pack(body(page, 5));
        }
        boolean facts = page.slots().stream().anyMatch(slot -> !facts(slot).isEmpty());
        return facts ? "v4\n" + pack(body(page, 4)) : "v3\n" + pack(body(page, 3));
    }

    private static UpgradeValue upgrades(Slot slot) {
        return slot.details().map(Details::upgrades).orElse(UpgradeValue.NONE);
    }

    private static String facts(Slot slot) {
        return slot.details().map(Details::facts).orElse("");
    }

    private static String body(StoragePage page, int version) {
        StringBuilder out = new StringBuilder(escape(page.title())).append('|')
                .append(page.size()).append('|').append(page.seenMillis());
        for (Slot slot : page.slots()) {
            out.append('\n').append(slot.index()).append('|').append(escape(slot.itemId())).append('|')
                    .append(escape(slot.skyblockId().orElse(""))).append('|').append(slot.count()).append('|')
                    .append(escape(slot.name()));
            if (version >= 2) {
                out.append('|').append((slot.soulbound() ? 1 : 0) | (slot.glint() ? 2 : 0)).append('|')
                        .append(escape(slot.details().map(Details::priceKey).orElse(""))).append('|')
                        .append(escape(slot.details().flatMap(Details::fingerprint).orElse("")));
            }
            if (version >= 4) out.append('|').append(escape(facts(slot)));
            if (version >= 5) out.append('|').append(upgrades(slot).coins()).append('|').append(upgrades(slot).missing());
            if (version >= 3) {
                for (String line : slot.tip()) out.append('|').append(escape(line));
            }
        }
        return out.toString();
    }

    private static String pack(String text) {
        var out = new ByteArrayOutputStream();
        try (var deflate = new DeflaterOutputStream(out)) {
            deflate.write(text.getBytes(UTF_8));
        } catch (IOException impossible) {
            throw new UncheckedIOException(impossible);
        }
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }

    private static String unpack(String packed) throws IOException {
        try (var inflate = new InflaterInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(packed)))) {
            byte[] bytes = inflate.readNBytes(MOST_BYTES + 1);
            if (bytes.length > MOST_BYTES) throw new IOException("Storage page too long");
            return new String(bytes, UTF_8);
        }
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
        int version = encoded.startsWith("v5\n") ? 5 : encoded.startsWith("v4\n") ? 4 : encoded.startsWith("v3\n") ? 3 : encoded.startsWith("v2\n") ? 2 : encoded.startsWith("v1\n") ? 1 : 0;
        if (version == 0) return Optional.empty();
        boolean details = version >= 2;
        int tip = version >= 5 ? 11 : version >= 4 ? 9 : 8;
        try {
            String body = version >= 3 ? unpack(encoded.substring(3)) : encoded.substring(3);
            String[] lines = body.split("\n", -1);
            String[] meta = lines[0].split("\\|", -1);
            if (meta.length != 3 || meta[0].isBlank()) return Optional.empty();
            int size = Integer.parseInt(meta[1]);
            long seen = Long.parseLong(meta[2]);
            if (!StorageLayout.validSize(size) || seen < 0 || lines.length > size + 1) return Optional.empty();
            List<Slot> slots = new ArrayList<>();
            boolean[] used = new boolean[size];
            for (int i = 1; i < lines.length; i++) {
                String[] fields = lines[i].split("\\|", -1);
                if (version >= 3 ? fields.length < tip : fields.length != (details ? 8 : 5)) return Optional.empty();
                if (fields[1].isBlank()) return Optional.empty();
                int index = Integer.parseInt(fields[0]);
                int count = Integer.parseInt(fields[3]);
                if (index < 0 || index >= size || used[index] || count < 1) return Optional.empty();
                used[index] = true;
                Optional<String> skyblock = Optional.of(read(fields[2])).filter(s -> !s.isBlank());
                Optional<Details> more = details && !fields[6].isEmpty() ? Optional.of(new Details(read(fields[6]),
                        Optional.of(read(fields[7])).filter(s -> !s.isEmpty()), version >= 4 ? read(fields[8]) : "",
                        version >= 5 ? new UpgradeValue(Double.parseDouble(fields[9]), Integer.parseInt(fields[10]))
                                : UpgradeValue.NONE)) : Optional.empty();
                // 1 is soulbound, 2 the enchantment glint; files from before the glint hold 0 or 1.
                int marks = details ? Integer.parseInt(fields[5]) : 0;
                if (marks < 0 || marks > 3) return Optional.empty();
                slots.add(new Slot(index, read(fields[1]), skyblock, count, read(fields[4]),
                        (marks & 1) != 0, (marks & 2) != 0, more,
                        Arrays.stream(fields).skip(tip).map(StorageCodec::read).toList()));
            }
            StoragePage page = new StoragePage(id, read(meta[0]), size, slots, seen);
            // Reject non-canonical numbers, raw line breaks and overlong fields.
            return body(page, version).equals(body) ? Optional.of(page) : Optional.empty();
        } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException malformed) {
            return Optional.empty();
        }
    }
}
