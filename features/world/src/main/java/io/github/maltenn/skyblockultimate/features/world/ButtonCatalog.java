package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The bundled wooden buttons. One wrong row empties the list, since its number is what a profile saves. */
final class ButtonCatalog {
    static final int COUNT = 56;
    static final List<Button> BUNDLED = load();
    static final List<Stand> STANDS = stands(BUNDLED);

    /** @param block the button's integer corner, as the game reports a click on it */
    record Button(int index, String house, Vec3 stand, Vec3 block) {}

    /** Where to stand, and the buttons in reach from there. None for the soul at the end. */
    record Stand(String name, Vec3 place, List<Button> buttons) {
        double distance(Vec3 feet) { return place.distanceTo(feet); }
    }

    private ButtonCatalog() {}

    private static List<Button> load() {
        try (var stream = ButtonCatalog.class.getResourceAsStream("/data/world/wooden_buttons.csv")) {
            return stream == null ? List.of() : parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException unreadable) {
            return List.of();
        }
    }

    static List<Button> parse(String text) {
        List<Button> buttons = new ArrayList<>();
        try {
            for (String line : text.lines().map(String::strip).toList()) {
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("index,")) continue;
                String[] row = line.split(",", -1);
                if (row.length != 10 || row[1].isBlank() || row[8].isBlank()
                        || Integer.parseInt(row[0]) != buttons.size() + 1) return List.of();
                buttons.add(new Button(buttons.size() + 1, row[1], at(row, 2).add(.5, 0, .5), at(row, 5)));
            }
        } catch (NumberFormatException malformed) {
            return List.of();
        }
        boolean distinct = buttons.stream().map(Button::block).distinct().count() == COUNT;
        return buttons.size() == COUNT && distinct ? List.copyOf(buttons) : List.of();
    }

    private static Vec3 at(String[] row, int from) {
        return new Vec3(Integer.parseInt(row[from]), Integer.parseInt(row[from + 1]), Integer.parseInt(row[from + 2]));
    }

    private static List<Stand> stands(List<Button> buttons) {
        Map<Vec3, List<Button>> places = new LinkedHashMap<>();
        for (Button button : buttons) places.computeIfAbsent(button.stand, ignored -> new ArrayList<>()).add(button);
        return places.entrySet().stream()
                .map(e -> new Stand(e.getValue().getFirst().house, e.getKey(), List.copyOf(e.getValue()))).toList();
    }
}
