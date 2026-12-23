package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;

/** The {@code brewing_stand} menu: nothing while idle. Slots as in SkyHanni BrewingStandOverlay.kt. */
final class BrewingStand {
    private static final int INGREDIENT = 13;
    private static final int PROGRESS = 21;
    private static final int OUTPUT = 42;
    /** Letters on one line, so the panel stays within 120 pixels. */
    private static final int LINE = 18;

    private BrewingStand() {
    }

    /** The time left on the progress slot, when its name or lore says it. */
    static Optional<SlotDecoration> label(MenuItem slot) {
        if (slot.slot() != PROGRESS || name(slot).isEmpty()) return Optional.empty();
        return time(slot).map(left -> SlotDecoration.text(left, SlotText.AQUA));
    }

    static Element panel(Menu menu) {
        if (!menu.type().equals("brewing_stand")) return Element.EMPTY;
        MenuItem progress = menu.item(PROGRESS).orElse(null);
        if (progress == null || name(progress).isEmpty()) return Element.EMPTY;
        Optional<String> time = time(progress);
        List<Element> rows = new ArrayList<>();
        menu.item(INGREDIENT).ifPresent(slot -> lines(name(slot)).forEach(line -> rows.add(Ui.hint(line))));
        if (time.isEmpty()) lines(name(progress)).forEach(line -> rows.add(Ui.line(line)));
        menu.item(OUTPUT).ifPresent(slot -> lines(name(slot)).forEach(line -> rows.add(Ui.line(line))));
        if (rows.isEmpty()) return Element.EMPTY;
        return Ui.card(time.map(left -> Ui.header("Brewing", Ui.value(left))).orElseGet(() -> Ui.header("Brewing")), rows);
    }

    /** Empty for a blank pane and for the instruction an idle slot shows. */
    private static String name(MenuItem slot) {
        String name = slot.name().strip();
        return SlotLabels.match(SlotLabelPatterns.BREW_IDLE, name) != null ? "" : name;
    }

    private static Optional<String> time(MenuItem slot) {
        Matcher time = SlotLabels.match(SlotLabelPatterns.BREW_TIME, slot.name());
        for (int i = 0; time == null && i < slot.lore().size(); i++) {
            time = SlotLabels.match(SlotLabelPatterns.BREW_TIME, slot.lore().get(i));
        }
        if (time == null) return Optional.empty();
        boolean clock = time.group("clock") != null;
        String minutes = time.group(clock ? "clock" : "minutes");
        int seconds = Integer.parseInt(time.group(clock ? "rest" : "seconds"))
                + (minutes == null ? 0 : 60 * Integer.parseInt(minutes));
        if (seconds == 0) return Optional.empty();
        return Optional.of(seconds < 60 ? seconds + "s"
                : seconds / 60 + (seconds % 60 < 10 ? ":0" : ":") + seconds % 60);
    }

    /** Broken between words; only a single word longer than a line is cut. */
    private static List<String> lines(String name) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : name.split(" +")) {
            if (word.length() > LINE) word = word.substring(0, LINE - 1) + "\u2026";
            if (!line.isEmpty() && line.length() + 1 + word.length() > LINE) {
                lines.add(line);
                line = "";
            }
            line = line.isEmpty() ? word : line + " " + word;
        }
        if (!line.isEmpty()) lines.add(line);
        return lines;
    }
}
