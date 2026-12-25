package io.github.maltenn.skyblockultimate.api.alert;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/** A local alert source and its relative level and pitch. */
@Experimental
public record SoundChoice(Kind kind, String name, double volume, double pitch) {
    @Experimental
    public enum Kind { CUE, GAME, FILE, NONE }

    private static final Pattern FILE = Pattern.compile("[A-Za-z0-9 _.()-]{1,64}");
    private static final Pattern GAME = Pattern.compile("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+");
    private static final Pattern SPEC = Pattern.compile(
            "(?i)(file:\\s*\"[^\"]+\"|(?:file:|game:)\\s*\\S+|\\S+)(?:\\s+(\\S+))?(?:\\s+(\\S+))?");

    public SoundChoice {
        Objects.requireNonNull(name);
        switch (kind) {
            case CUE -> name = Alerts.Sound.valueOf(name.toUpperCase(Locale.ROOT)).name().toLowerCase(Locale.ROOT);
            case GAME -> {
                if (!GAME.matcher(name).matches()) throw new IllegalArgumentException("Invalid sound id");
                if (!name.contains(":")) name = "minecraft:" + name;
            }
            case FILE -> {
                if (!name.contains(".")) name += ".ogg";
                String lower = name.toLowerCase(Locale.ROOT);
                if (!FILE.matcher(name).matches() || name.stripLeading().startsWith(".") || name.contains("..")
                        || !(lower.endsWith(".ogg") || lower.endsWith(".wav") || lower.endsWith(".mp3"))) {
                    throw new IllegalArgumentException("Invalid sound file");
                }
            }
            case NONE -> name = "none";
        }
        if (!Double.isFinite(volume) || !Double.isFinite(pitch)) throw new IllegalArgumentException("Nonfinite");
        volume = Math.clamp(volume, 0, 1);
        pitch = Math.clamp(pitch, 0.5, 2);
    }

    public static SoundChoice of(Alerts.Sound sound) {
        return new SoundChoice(Kind.CUE, sound.name(), 1, 1);
    }

    public Optional<Alerts.Sound> cue() {
        return kind == Kind.CUE ? Optional.of(Alerts.Sound.valueOf(name.toUpperCase(Locale.ROOT))) : Optional.empty();
    }

    public static Optional<SoundChoice> parse(String spec) {
        if (spec == null) return Optional.empty();
        var match = SPEC.matcher(spec.strip());
        if (!match.matches()) return Optional.empty();
        String what = match.group(1);
        int colon = what.indexOf(':');
        try {
            Kind kind = colon < 0 ? (what.equalsIgnoreCase("none") ? Kind.NONE : Kind.CUE)
                    : switch (what.substring(0, colon).toLowerCase(Locale.ROOT)) {
                        case "file" -> Kind.FILE;
                        case "game" -> Kind.GAME;
                        default -> throw new IllegalArgumentException();
                    };
            String name = what.substring(colon + 1).strip();
            if (kind == Kind.FILE && name.startsWith("\"") && name.endsWith("\"") && name.length() >= 2) {
                name = name.substring(1, name.length() - 1);
            }
            String level = match.group(2);
            double volume = level != null && level.endsWith("%")
                    ? number(level.substring(0, level.length() - 1)) / 100 : number(level);
            return Optional.of(new SoundChoice(kind, name, volume, number(match.group(3))));
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }

    private static double number(String text) {
        if (text == null) return 1;
        return new java.math.BigDecimal(text).doubleValue();
    }

    public String spec() {
        String source = switch (kind) {
            case CUE, NONE -> name;
            case GAME -> "game:" + name;
            case FILE -> "file:" + (name.contains(" ") ? "\"" + name + "\"" : name);
        };
        return source + (volume == 1 && pitch == 1 ? "" : " " + volume) + (pitch == 1 ? "" : " " + pitch);
    }

    public static String grammar() {
        return "ping|level_up|bell|rare|warning|game:<id>|file:<name>|none [volume or %] [pitch] (quote file names with spaces)";
    }
}
