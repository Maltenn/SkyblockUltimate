package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.SoulCatalog.Pos;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Where the wooden buttons of the Dreadfarm's "Buttons" soul are, by the places to stand at. */
final class ButtonSpots {
    /** @param feet where to stand; the buttons are in reach of it, by hand or with the Blowgun */
    record Spot(String house, Vec3 feet, List<Pos> buttons) {
        double distance(Vec3 from) { return feet.distanceTo(from); }
    }

    static final List<Spot> ALL = load();
    static final Set<Pos> BUTTONS = ALL.stream().flatMap(s -> s.buttons().stream()).collect(Collectors.toUnmodifiableSet());

    private ButtonSpots() {}

    private static List<Spot> load() {
        try (var stream = Objects.requireNonNull(ButtonSpots.class.getResourceAsStream("/data/world/rift_buttons.csv"))) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8).lines().filter(line -> !line.startsWith("#"))
                    .skip(1).map(ButtonSpots::read).toList();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read rift_buttons.csv", e);
        }
    }

    private static Spot read(String line) {
        String[] row = SoulCatalog.split(line, ",", 7);
        var feet = new Vec3(Integer.parseInt(row[1]) + .5, Integer.parseInt(row[2]), Integer.parseInt(row[3]) + .5);
        return new Spot(row[0], feet, Arrays.stream(row[4].split(";")).map(at -> Pos.parse(at.replace(' ', ','))).toList());
    }
}
