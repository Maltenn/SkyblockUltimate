package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * How loud one sound plays.
 *
 * @param pitch one pitch, or empty for every pitch
 * @param island one island's id, or empty for everywhere
 * @param percent one of {@link #LEVELS}, 100 for a sound that is left alone
 */
record SoundRule(String id, OptionalDouble pitch, String island, int percent) {
    static final List<Integer> LEVELS = List.of(0, 10, 25, 50, 100);
    static final int MOST = 60;

    static List<SoundRule> parse(String saved) {
        var rules = new ArrayList<SoundRule>();
        for (String entry : saved.split(";")) {
            String[] part = entry.strip().split("\\|", -1);
            if (part.length != 4 || rules.size() == MOST) continue;
            try {
                int percent = Integer.parseInt(part[3]);
                var pitch = part[1].isEmpty() ? OptionalDouble.empty() : OptionalDouble.of(Double.parseDouble(part[1]));
                if (LEVELS.contains(percent) && percent < 100 && part[2].matches("[a-z0-9_]*")
                        && (pitch.isEmpty() || Double.isFinite(pitch.getAsDouble()))) {
                    rules.add(new SoundRule(sound(part[0]), pitch, part[2], percent));
                }
            } catch (IllegalArgumentException damaged) {
                // One bad entry does not take the others with it.
            }
        }
        return rules;
    }

    static String save(List<SoundRule> rules) {
        return rules.stream().filter(r -> r.percent < 100).distinct()
                .map(r -> r.id + "|" + (r.pitch.isEmpty() ? "" : r.pitch.getAsDouble()) + "|" + r.island + "|" + r.percent)
                .collect(Collectors.joining(";"));
    }

    /** A full sound id from what was typed. */
    static String sound(String typed) {
        String id = typed.strip().toLowerCase(Locale.ROOT);
        if (!id.contains(":")) id = "minecraft:" + id;
        if (!id.matches("[a-z0-9_.-]{1,64}:[a-z0-9_./-]{1,128}")) {
            throw new IllegalArgumentException("a sound looks like entity.bat.ambient");
        }
        return id;
    }

    boolean on(String here) {
        return percent < 100 && (island.isEmpty() || island.equals(here));
    }

    Sounds.Level level() {
        return new Sounds.Level(Set.of(id), OptionalDouble.empty(), pitch, percent);
    }

    /** {@code minecraft:entity.bat.ambient} as "Bat ambient". */
    static String name(String id) {
        String path = id.substring(id.indexOf(':') + 1);
        for (String kind : List.of("entity.", "block.", "item.")) {
            if (path.startsWith(kind) && path.length() > kind.length()) {
                path = path.substring(kind.length());
                break;
            }
        }
        return words(path);
    }

    /** An id as words, such as {@code crystal_hollows} as "Crystal hollows". */
    static String words(String id) {
        String text = id.replaceAll("[._/]+", " ").strip();
        return text.isEmpty() ? id : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    static String loudness(int percent) {
        return percent == 0 ? "Muted" : percent == 100 ? "Normal" : percent + "%";
    }
}
