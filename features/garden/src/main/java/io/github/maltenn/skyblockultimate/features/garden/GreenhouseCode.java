package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.features.garden.GreenhousePlan.Spot;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * Reads a layout from a link or code of the two Greenhouse planners. What is pasted is a stranger's text: none of it is
 * shown, every size in it is checked, and it is refused as a whole when one part of it is wrong.
 */
final class GreenhouseCode {
    private static final int LONGEST = 8192;
    private static final int UNPACKED = 16384;
    private static final int CELLS = GreenhousePlan.SIDE * GreenhousePlan.SIDE;
    private static final Pattern CODE = Pattern.compile("(?:[?&]layout=|/share/)([A-Za-z0-9_=+$-]+)");
    private static final Pattern BARE = Pattern.compile("[A-Za-z0-9_=+$-]+");
    private static final Pattern ENTRY = Pattern.compile(
            "\\s*\\[\\s*(\\d)\\s*,\\s*(\\d)\\s*,\\s*\"([A-Za-z' -]{1,40})\"\\s*,\\s*([01])\\s*]\\s*(?:,|$)");
    private static final String SAFE = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+-$";

    private GreenhouseCode() {}

    /** Throws with a line for the player when there is no layout in it. */
    static GreenhousePlan read(String pasted) {
        String text = pasted.strip();
        if (text.isEmpty()) throw new IllegalArgumentException("Copy a layout's link first");
        if (text.length() > LONGEST) throw new IllegalArgumentException("That is too long for a layout");
        text = text.replace("%2B", "+").replace("%2b", "+").replace("%24", "$").replace("%3D", "=").replace("%3d", "=");
        String code, site = "";
        var link = CODE.matcher(text);
        if (link.find()) {
            code = link.group(1);
            site = text.substring(0, link.start()).toLowerCase(Locale.ROOT);
        } else if (BARE.matcher(text).matches()) {
            code = text;
        } else {
            throw new IllegalArgumentException("No layout there. Copy the link from SkyShards or Sky Mutations");
        }
        String shards = site.contains("skymutations") ? null : inflate(code);
        if (shards != null) return shards(shards);
        String mutations = site.contains("skyshards") ? null : unpack(code);
        if (mutations != null) return mutations(mutations);
        throw broken();
    }

    private static IllegalArgumentException broken() {
        return new IllegalArgumentException("That layout is damaged. Copy the whole link");
    }

    private static IllegalArgumentException unknown() {
        return new IllegalArgumentException("That layout has a crop this version does not know");
    }

    /** SkyShards: what to plant, what should grow, and a grid of letters that point into the two lists. */
    private static GreenhousePlan shards(String text) {
        String[] parts = text.split("\\|", -1);
        if (parts.length != 3 || parts[2].length() != CELLS && parts[2].length() != 2 * CELLS) throw broken();
        var plants = palette(parts[0]);
        var grows = palette(parts[1]);
        int width = parts[2].length() / CELLS;
        var spots = new ArrayList<Spot>();
        for (int cell = 0; cell < CELLS; cell++) {
            String letters = parts[2].substring(cell * width, (cell + 1) * width);
            if (letters.equals(".".repeat(width))) continue;
            boolean upper = letters.matches("[A-Z]+");
            if (!upper && !letters.matches("[a-z]+")) throw broken();
            int index = 0;
            for (char c : letters.toCharArray()) index = index * 26 + c - (upper ? 'A' : 'a');
            var palette = upper ? grows : plants;
            if (index >= palette.size()) throw broken();
            // Its rows run south and its columns east.
            spots.add(new Spot(cell % GreenhousePlan.SIDE, cell / GreenhousePlan.SIDE, palette.get(index), upper));
        }
        return new GreenhousePlan(spots);
    }

    private static List<GreenhouseCrop> palette(String text) {
        var crops = new ArrayList<GreenhouseCrop>();
        if (text.isEmpty()) return crops;
        for (String index : text.split(",", -1)) {
            if (!index.matches("[0-9a-z]{1,3}")) throw broken();
            crops.add(GreenhouseCrop.shards(Integer.parseInt(index, 36)).orElseThrow(GreenhouseCode::unknown));
        }
        return crops;
    }

    /** Null for anything that is not a SkyShards code. */
    private static String inflate(String code) {
        byte[] packed;
        try {
            packed = Base64.getUrlDecoder().decode(code);
        } catch (IllegalArgumentException other) {
            return null;
        }
        // Packed without the usual header.
        var inflater = new Inflater(true);
        try {
            inflater.setInput(packed);
            byte[] out = new byte[4096];
            int length = 0;
            while (!inflater.finished()) {
                int read = inflater.inflate(out, length, out.length - length);
                if (read == 0 && !inflater.finished()) return null;
                length += read;
            }
            String text = new String(out, 0, length, StandardCharsets.US_ASCII);
            // Another code can unpack to something by chance.
            return text.matches("[0-9a-z,]*\\|[0-9a-z,]*\\|[A-Za-z.]*") ? text : null;
        } catch (DataFormatException other) {
            return null;
        } finally {
            inflater.end();
        }
    }

    /** Sky Mutations: one entry a block, with x counted from the east. */
    private static GreenhousePlan mutations(String json) {
        String text = json.strip();
        if (!text.startsWith("[") || !text.endsWith("]")) throw broken();
        text = text.substring(1, text.length() - 1);
        var blocks = new Spot[CELLS];
        var entry = ENTRY.matcher(text);
        for (int at = 0; at < text.length(); at = entry.end()) {
            entry.region(at, text.length());
            if (!entry.lookingAt()) throw broken();
            var crop = GreenhouseCrop.name(entry.group(3)).orElseThrow(GreenhouseCode::unknown);
            int x = GreenhousePlan.SIDE - 1 - (entry.group(1).charAt(0) - '0');
            int z = entry.group(2).charAt(0) - '0';
            if (blocks[z * GreenhousePlan.SIDE + x] != null) {
                throw new IllegalArgumentException("That layout has two crops in one place");
            }
            blocks[z * GreenhousePlan.SIDE + x] = new Spot(x, z, 1, crop, entry.group(4).equals("0"));
        }
        var spots = new ArrayList<Spot>();
        for (var first : blocks.clone()) {
            // Taken by a bigger crop since.
            if (first == null || blocks[first.z() * GreenhousePlan.SIDE + first.x()] == null) continue;
            // Blocks that do not add up to the whole crop stay single.
            var spot = whole(blocks, first) ? new Spot(first.x(), first.z(), first.crop(), first.grows()) : first;
            spots.add(spot);
            for (int x = spot.x(); x < spot.x() + spot.size(); x++) {
                for (int z = spot.z(); z < spot.z() + spot.size(); z++) blocks[z * GreenhousePlan.SIDE + x] = null;
            }
        }
        return new GreenhousePlan(spots);
    }

    private static boolean whole(Spot[] blocks, Spot first) {
        int size = first.crop().size();
        if (first.x() + size > GreenhousePlan.SIDE || first.z() + size > GreenhousePlan.SIDE) return false;
        for (int x = first.x(); x < first.x() + size; x++) {
            for (int z = first.z(); z < first.z() + size; z++) {
                var block = blocks[z * GreenhousePlan.SIDE + x];
                if (block == null || !block.crop().equals(first.crop()) || block.grows() != first.grows()) return false;
            }
        }
        return true;
    }

    /**
     * The URL-safe form of LZ-string: six bits a character, codes that grow by a bit whenever the dictionary fills them,
     * low bit first. Null when it is not that or grows too large.
     */
    private static String unpack(String code) {
        var bits = new Bits(code);
        var words = new ArrayList<String>(List.of("", "", ""));
        var out = new StringBuilder();
        String last = null;
        int width = 2, room = 0;
        while (out.length() <= UNPACKED) {
            int index = bits.read(width);
            if (index < 0) return null;
            if (index == 2) return out.isEmpty() ? null : out.toString();
            String word;
            if (index < 2) {
                int letter = bits.read(index == 0 ? 8 : 16);
                if (letter < 0) return null;
                word = String.valueOf((char) letter);
                words.add(word);
                if (last == null) {
                    // The first letter comes with a short code and makes no pair.
                    out.append(word);
                    last = word;
                    width = 3;
                    room = 4;
                    continue;
                }
                if (--room == 0) room = 1 << width++;
            } else if (last == null) {
                return null;
            } else if (index < words.size()) {
                word = words.get(index);
            } else if (index == words.size()) {
                word = last + last.charAt(0);
            } else {
                return null;
            }
            out.append(word);
            words.add(last + word.charAt(0));
            last = word;
            if (--room == 0) room = 1 << width++;
        }
        return null;
    }

    private static final class Bits {
        private final String code;
        private int at;

        Bits(String code) { this.code = code; }

        /** -1 past the end or at a letter of another alphabet. */
        int read(int count) {
            int value = 0;
            for (int i = 0; i < count; i++, at++) {
                if (at / 6 >= code.length()) return -1;
                int six = SAFE.indexOf(code.charAt(at / 6));
                if (six < 0) return -1;
                value |= (six >> (5 - at % 6) & 1) << i;
            }
            return value;
        }
    }
}
