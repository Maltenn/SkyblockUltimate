package io.github.maltenn.skyblockultimate.core.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A whole style as one short word to copy and send, such as {@code SBU1-KQ...} (docs/style-builder.md
 * section 9). The {@code code} table in {@code presets/style-builder.json} lists the settings a style
 * holds; every value is written, so a style looks the same after the looks themselves change.
 *
 * <p>The bits, first the highest of each byte: 7 for how many settings follow, 3 for the look, then
 * each setting in the table's order; padded to a byte and closed by a CRC-16 of what came before. The
 * table only ever grows at its end, and so do the values of a setting. So an old code still reads: a
 * setting it does not have keeps the value of its look. The launcher reads and writes the same codes
 * ({@code launcher/ui/style/style.js}).
 *
 * <p>A code is text from a stranger: anything that is not exactly right is refused as a whole.
 */
public final class StyleCode {
    private static final String PREFIX = "SBU1-";
    private static final Pattern ANY = Pattern.compile("SBU(\\d+)-([A-Za-z0-9_-]+)");
    /** Longest text searched for a code, and longest code read. */
    private static final int MAX_TEXT = 4096;
    private static final int MAX_CODE = 256;
    private static final int COUNT_BITS = 7;
    private static final int LOOK_BITS = 3;

    private final List<String> looks;
    private final List<Row> rows;

    /** One setting: with {@code values} their position is written, else the number or switch itself. */
    private record Row(String setting, int bits, List<String> values) {
    }

    /**
     * A style: every setting it holds, by id.
     *
     * @param look the look it was built from
     */
    public record Style(String look, Map<String, JsonElement> values) {
        public Style {
            values = Map.copyOf(values);
        }
    }

    /** Why a text is no usable code, in words for the player. */
    public static final class BadCode extends Exception {
        private static final long serialVersionUID = 1L;

        BadCode(String message) {
            super(message);
        }
    }

    private StyleCode(List<String> looks, List<Row> rows) {
        this.looks = List.copyOf(looks);
        this.rows = List.copyOf(rows);
    }

    /** @throws IllegalArgumentException when the file has no such table */
    public static StyleCode parse(String json) {
        try {
            JsonObject code = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("code");
            List<Row> rows = new ArrayList<>();
            for (JsonElement element : code.getAsJsonArray("settings")) {
                JsonObject row = element.getAsJsonObject();
                rows.add(new Row(row.get("setting").getAsString(), row.get("bits").getAsInt(), row.has("values")
                        ? row.getAsJsonArray("values").asList().stream().map(JsonElement::getAsString).toList() : List.of()));
            }
            return new StyleCode(code.getAsJsonArray("looks").asList().stream().map(JsonElement::getAsString).toList(), rows);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("no style code table: " + e.getMessage(), e);
        }
    }

    /** The ids of the settings a style holds, in the table's order. */
    public List<String> settings() {
        return rows.stream().map(Row::setting).toList();
    }

    /** One line per row that does not fit its setting; empty when the table is fine. */
    public List<String> check(Map<String, Setting<?>> known) {
        List<String> problems = new ArrayList<>();
        if (rows.size() >= 1 << COUNT_BITS || looks.size() > 1 << LOOK_BITS) {
            problems.add("the table is too long");
        }
        for (Row row : rows) {
            Setting<?> setting = known.get(row.setting());
            long room = 1L << row.bits();
            if (setting == null) {
                problems.add("unknown setting " + row.setting());
                continue;
            }
            boolean fits = switch (setting.kind()) {
                case TOGGLE -> row.values().isEmpty() && row.bits() == 1;
                case CHOICE -> row.values().containsAll(setting.choices()) && row.values().size() <= room;
                case WHOLE_NUMBER -> row.values().isEmpty() && setting.min() >= 0 && setting.max() < room;
                case NUMBER, TEXT, COLOR -> false;
            };
            if (!fits) {
                problems.add(row.setting() + " does not fit its row");
            }
        }
        return problems;
    }

    /**
     * The code of a style. A value the table has no place for (one of a newer version, or of a hand-edited file) is
     * written as the first of its row, a number as the nearest that fits: copying a style must never fail for it.
     *
     * @throws IllegalArgumentException when a value is missing
     */
    public String write(Style style) {
        Bits bits = new Bits();
        bits.add(rows.size(), COUNT_BITS);
        bits.add(place(looks, style.look()), LOOK_BITS);
        for (Row row : rows) {
            JsonElement value = style.values().get(row.setting());
            if (value == null) {
                throw new IllegalArgumentException("a style needs " + row.setting());
            }
            long number = !row.values().isEmpty() ? place(row.values(), value.getAsString())
                    : value.getAsJsonPrimitive().isBoolean() ? value.getAsBoolean() ? 1 : 0 : value.getAsLong();
            bits.add(Math.clamp(number, 0, (1L << row.bits()) - 1), row.bits());
        }
        byte[] body = bits.bytes();
        int crc = crc(body, body.length);
        byte[] all = java.util.Arrays.copyOf(body, body.length + 2);
        all[body.length] = (byte) (crc >> 8);
        all[body.length + 1] = (byte) crc;
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(all);
    }

    private static int place(List<String> values, String value) {
        return Math.max(0, values.indexOf(value));
    }

    /**
     * Reads the first code in {@code text}, which may be a whole chat message.
     *
     * @param known the settings by id, which have the last word on every value
     * @param start all values of a look, for settings an older code does not have
     */
    public Style read(String text, Map<String, Setting<?>> known,
            java.util.function.Function<String, Map<String, JsonElement>> start) throws BadCode {
        Matcher code = ANY.matcher(text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text);
        if (!code.find()) {
            throw new BadCode("No style code there");
        }
        if (!code.group(1).equals("1")) {
            throw new BadCode("Made with a newer version");
        }
        byte[] all;
        try {
            all = code.group(2).length() > MAX_CODE ? new byte[0] : Base64.getUrlDecoder().decode(code.group(2));
        } catch (IllegalArgumentException e) {
            all = new byte[0];
        }
        // The last letter can hold bits that count for nothing: only the code as it was written is right.
        if (!Base64.getUrlEncoder().withoutPadding().encodeToString(all).equals(code.group(2))) {
            all = new byte[0];
        }
        int body = all.length - 2;
        if (body < 2 || crc(all, body) != ((all[body] & 0xFF) << 8 | all[body + 1] & 0xFF)) {
            throw new BadCode("That code is not complete");
        }
        Reader bits = new Reader(all, body);
        int count = (int) bits.take(COUNT_BITS);
        int look = (int) bits.take(LOOK_BITS);
        if (count > rows.size() || look >= looks.size()) {
            throw new BadCode("Made with a newer version");
        }
        Map<String, JsonElement> values = new LinkedHashMap<>();
        Map<String, JsonElement> from = start.apply(looks.get(look));
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            JsonElement value = i < count ? value(row, bits.take(row.bits()), known.get(row.setting())) : from.get(row.setting());
            if (value != null) {
                values.put(row.setting(), value);
            }
        }
        if (!bits.finished()) {
            throw new BadCode("That code is not complete");
        }
        return new Style(looks.get(look), values);
    }

    private static JsonElement value(Row row, long number, Setting<?> setting) throws BadCode {
        if (number < 0) {
            throw new BadCode("That code is not complete");
        }
        if (!row.values().isEmpty() && number >= row.values().size()) {
            throw new BadCode("Made with a newer version");
        }
        JsonPrimitive value = !row.values().isEmpty() ? new JsonPrimitive(row.values().get((int) number))
                : setting != null && setting.kind() == Setting.Kind.TOGGLE ? new JsonPrimitive(number == 1)
                        : new JsonPrimitive(number);
        if (setting == null || LookPreset.decode(setting, value).isEmpty()) {
            throw new BadCode("That code is not complete");
        }
        return value;
    }

    /** CRC-16/CCITT-FALSE. */
    private static int crc(byte[] bytes, int length) {
        int crc = 0xFFFF;
        for (int i = 0; i < length; i++) {
            crc ^= (bytes[i] & 0xFF) << 8;
            for (int bit = 0; bit < 8; bit++) {
                crc = (crc & 0x8000) != 0 ? crc << 1 ^ 0x1021 : crc << 1;
            }
            crc &= 0xFFFF;
        }
        return crc;
    }

    private static final class Bits {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private int open;
        private int held;

        void add(long value, int count) {
            for (int i = count - 1; i >= 0; i--) {
                open = open << 1 | (int) (value >> i & 1);
                if (++held == 8) {
                    out.write(open);
                    open = 0;
                    held = 0;
                }
            }
        }

        byte[] bytes() {
            if (held > 0) {
                add(0, 8 - held);
            }
            return out.toByteArray();
        }
    }

    private static final class Reader {
        private final byte[] bytes;
        private final int end;
        private int at;

        Reader(byte[] bytes, int length) {
            this.bytes = bytes;
            this.end = length * 8;
        }

        /** The next bits as a number, or -1 past the end. */
        long take(int count) {
            if (at + count > end) {
                at = end + 1;
                return -1;
            }
            long value = 0;
            for (int i = 0; i < count; i++, at++) {
                value = value << 1 | bytes[at >> 3] >> 7 - (at & 7) & 1;
            }
            return value;
        }

        /** Whether only the padding of the last byte is left, and it is empty. */
        boolean finished() {
            return at <= end && end - at < 8 && take(end - at) == 0;
        }
    }
}
