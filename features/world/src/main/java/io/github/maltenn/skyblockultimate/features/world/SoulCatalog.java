package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

final class SoulCatalog {
    private static final Set<String> SOURCES = Set.of("WIKI", "RECORDED", "SKYHANNI_REPO");
    enum Source { BUNDLED, IMPORTED, LEARNED }
    record Result(List<Soul> souls, int skipped) {}

    record Pos(int x, int y, int z) {
        Pos {
            if (x < -10000 || x > 10000 || z < -10000 || z > 10000 || y < -64 || y > 319)
                throw new IllegalArgumentException("Outside import bounds");
        }

        static Pos parse(String text) {
            String[] parts = split(text, ",", 3);
            return new Pos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
        }

        static Pos block(Vec3 feet) {
            return new Pos((int) Math.floor(feet.x()), (int) Math.floor(feet.y()), (int) Math.floor(feet.z()));
        }

        Vec3 center() { return new Vec3(x + .5, y + .5, z + .5); }
        String encode() { return x + "," + y + "," + z; }
    }

    /** @param key the same for one soul in the Rift Guide, our list and an import, however each writes it */
    record Soul(String zone, String name, Optional<Pos> pos, Source source, String key) {
        Soul(String zone, String name, Optional<Pos> pos, Source source) {
            this(clean(zone), clean(name), pos, source, key(clean(zone), clean(name)));
        }

        Soul {
            if (name.isEmpty() && (source != Source.LEARNED || pos.isEmpty()))
                throw new IllegalArgumentException("Missing name");
        }

        static String key(String zone, String name) {
            return GuideBook.fold(zone) + "|" + GuideBook.fold(stem(name)).replace('’', '\'');
        }

        double distance(Vec3 feet) { return pos.orElseThrow().center().distanceTo(feet); }

        String label() {
            String text = name.isEmpty() ? (zone.isEmpty() ? "Soul" : "Soul near " + zone)
                    : stem(name) + " Soul";
            return text.length() <= 31 ? text : text.substring(0, 30) + "…";
        }
    }

    private static final Pattern SOUL = Pattern.compile("(?i)(?: Soul)+$");
    private static final Pattern COLOUR = Pattern.compile("§.");
    private static final Pattern MARKS = Pattern.compile("^[\\s✔✓✖✗✘]+|[\\s✔✓✖✗✘]+$");
    private static final Pattern INVALID = Pattern.compile("[|=;\\p{Cntrl}]");
    static final Result BUNDLED = load(); // after the expressions it needs

    private static String stem(String name) { return SOUL.matcher(name).replaceFirst(""); }

    /** Letters, digits and single words apart: nothing to take off, which is nearly every name. */
    private static boolean plain(String text) {
        if (text.isEmpty()) return true;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == ' ' || c == '\'')) return false;
        }
        return text.charAt(0) != ' ' && text.charAt(text.length() - 1) != ' ';
    }

    static String clean(String text) {
        if (plain(text)) return text;
        String value = MARKS.matcher(COLOUR.matcher(text).replaceAll("")).replaceAll("");
        if (INVALID.matcher(value).find()) throw new IllegalArgumentException("Invalid field");
        return value;
    }

    private static Result load() {
        try (var stream = SoulCatalog.class.getResourceAsStream("/data/world/enigma_souls.csv")) {
            if (stream != null) return csv(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // Imports and personal finds still work without the resource.
        }
        return new Result(List.of(), 1);
    }

    static Result csv(String text) { return parse(text, true); }
    static Result imports(String text) { return parse(text.replace(';', '\n'), false); }

    private static Result parse(String text, boolean csv) {
        List<Soul> souls = new ArrayList<>();
        int skipped = 0;
        for (String line : text.lines().map(String::strip).toList()) {
            if (line.isEmpty() || line.startsWith("#") || csv && line.equals("zone,name,x,y,z,source,note")) continue;
            try {
                if (csv) {
                    String[] p = split(line, ",", 7);
                    if (!SOURCES.contains(p[5])) throw new IllegalArgumentException();
                    String xyz = String.join(",", p[2], p[3], p[4]);
                    souls.add(new Soul(p[0], p[1], xyz.equals(",,") ? Optional.empty() : Optional.of(Pos.parse(xyz)),
                            Source.BUNDLED));
                } else {
                    String[] p = split(line, "=", 2);
                    int slash = p[0].indexOf('/');
                    String zone = slash < 0 ? "" : p[0].substring(0, slash);
                    souls.add(new Soul(zone, p[0].substring(slash + 1), Optional.of(Pos.parse(p[1])), Source.IMPORTED));
                }
            } catch (IllegalArgumentException invalid) {
                skipped++;
            }
        }
        return new Result(List.copyOf(souls), skipped);
    }

    static String[] split(String text, String separator, int size) {
        String[] fields = text.split(separator, -1);
        if (fields.length != size) throw new IllegalArgumentException("Malformed row");
        for (int i = 0; i < fields.length; i++) fields[i] = fields[i].strip();
        return fields;
    }
}
