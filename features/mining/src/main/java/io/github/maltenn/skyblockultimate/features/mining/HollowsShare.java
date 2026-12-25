package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextInputs.Hint;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** A local chat draft. Only vanilla chat can submit the replacement. */
public final class HollowsShare {
    record Offer(Hint hint, String place, String channel) {}
    private HollowsShare() {}

    public static String token(String raw) {
        String value = raw.strip();
        return value.isEmpty() || value.equalsIgnoreCase("!here") || value.contains("/")
                || value.length() > 256 || value.contains("§") || value.chars().anyMatch(Character::isWhitespace)
                ? "!ch" : value;
    }

    static HollowsPlace nearest(Map<HollowsPlace, HollowsBook.Spot> spots, Vec3 feet, double limit) {
        if (feet == null) return null;
        HollowsPlace best = null;
        for (var entry : spots.entrySet()) {
            double distance = feet.distanceTo(entry.getValue().pos());
            if (distance <= limit && (best == null || distance < limit)) {
                best = entry.getKey();
                limit = distance;
            }
        }
        return best;
    }

    static Optional<Offer> hint(String text, String setting, String format, HollowsPlace area,
                                Map<HollowsPlace, HollowsBook.Spot> spots, Vec3 feet, String last) {
        String body = text.strip();
        String prefix = "/pc";
        int space = body.indexOf(' ');
        if (body.startsWith("/") && space > 0) {
            prefix = body.substring(0, space).toLowerCase(Locale.ROOT);
            body = body.substring(space).strip();
        }
        String channel = switch (prefix) {
            case "/pc" -> "party";
            case "/gc" -> "guild";
            case "/cc" -> "co-op";
            default -> null;
        };
        String token = token(setting);
        if (channel == null || !(body + " ").regionMatches(true, 0, token + " ", 0, token.length() + 1))
            return Optional.empty();
        String alias = body.substring(token.length()).strip();
        HollowsPlace place = alias.isEmpty() ? area : HollowsPlace.byName(alias).orElse(null);
        if (alias.isEmpty() && place == null) place = nearest(spots, feet, 100);
        if (place == null || !spots.containsKey(place)) {
            String warning = place != null ? place.name + " is not found in this lobby yet"
                    : alias.isEmpty() ? "No place found near you yet" : "No place called \"" + alias + "\"";
            return Optional.of(new Offer(new Hint(warning, Tone.WARNING, Optional.empty()), "", channel));
        }
        Vec3 p = spots.get(place).pos();
        int x = (int) p.x(), y = (int) p.y(), z = (int) p.z();
        String line = prefix + " " + (format.equals("patcher")
                ? "x: " + x + ", y: " + y + ", z: " + z + " | " + place.name
                : place.name + ": " + x + ", " + y + ", " + z);
        boolean repeat = line.equals(last);
        String label = repeat ? "Same as last share: Hypixel may refuse it" : place.name + " · Enter writes the coordinates · " + channel;
        return Optional.of(new Offer(new Hint(label, repeat ? Tone.WARNING : Tone.SUCCESS, Optional.of(line)),
                place.name, channel));
    }
}
