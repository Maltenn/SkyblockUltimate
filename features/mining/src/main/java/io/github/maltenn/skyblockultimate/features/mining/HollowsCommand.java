package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Parses local Hollows edits and requests to open a draft. */
public final class HollowsCommand {
    private HollowsCommand() {}

    public record Result(String message, Map<String, Object> edit) {}

    private static Result message(String text) { return new Result(text, Map.of()); }

    public static Result run(String details, Optional<Vec3> feet, String args) {
        if (args.isBlank()) return message(details.isBlank() ? "No places found in this lobby yet. Walk into one, or add where you stand: /sbu hollows add divan" : details);
        String[] words = args.strip().split("\\s+");
        String action = words[0].toLowerCase(Locale.ROOT);
        Result usage = message("Try /sbu hollows add divan, /sbu hollows share divan, or just /sbu hollows for the list");
        if (action.equals("reset")) return words.length == 1
                ? new Result("Forgot every place in this lobby", Map.of("action", action)) : usage;
        if (!action.equals("add") && !action.equals("remove") && !action.equals("share")) return usage;
        if (words.length == 1) return action.equals("share")
                ? new Result("", Map.of("action", action, "place", ""))
                : message("Which place? For example /sbu hollows " + action + " divan");
        String name = String.join(" ", Arrays.copyOfRange(words, 1, words.length));
        Vec3 pos = feet.orElse(null);
        if (action.equals("add") && words.length >= 5 && HollowsPlace.byName(name).isEmpty()) {
            int i = words.length - 3;
            try {
                pos = new Vec3(Integer.parseInt(words[i]), Integer.parseInt(words[i + 1]), Integer.parseInt(words[i + 2]));
                name = String.join(" ", Arrays.copyOfRange(words, 1, i));
            } catch (NumberFormatException ignored) {
                if (HollowsPlace.byName(String.join(" ", Arrays.copyOfRange(words, 1, i))).isPresent())
                    return message("Coordinates are three whole numbers: /sbu hollows add divan 600 100 400");
            }
        }
        HollowsPlace place = HollowsPlace.byName(name).orElse(null);
        if (place == null) return message("No place called \"" + name + "\". There is " + Arrays.stream(HollowsPlace.values())
                .map(p -> p.name).collect(Collectors.joining(", ")));
        if (action.equals("remove") && details.lines().noneMatch(line -> line.startsWith(place.name + " · ")))
            return message(place.name + " is not marked in this lobby");
        if (!action.equals("add")) return new Result(action.equals("share") ? "" : "Removed " + place.name,
                Map.of("action", action, "place", place.name));
        if (pos == null || !StructureLocations.inside(pos)) return message("That spot is outside the Crystal Hollows");
        return new Result("Marked " + place.name, Map.of("action", action, "place", place.name,
                "x", (int) pos.x(), "y", (int) pos.y(), "z", (int) pos.z()));
    }
}
