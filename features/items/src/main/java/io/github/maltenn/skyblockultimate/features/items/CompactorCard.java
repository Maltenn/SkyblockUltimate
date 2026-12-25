package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CompactorReading.*;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;
import java.util.function.Function;

final class CompactorCard {
    private CompactorCard() {}

    record Contents(List<Device> devices, int rows) {}

    static Contents preview() {
        return new Contents(List.of(new Device(Kind.COMPACTOR, 7000,
                List.of(new Entry(0, "ENCHANTED_COAL")), Status.ON, OptionalInt.empty()),
                new Device(Kind.DELETOR, 5000, List.of(), Status.OFF, OptionalInt.empty())), 8);
    }

    static Element content(Contents contents, Function<String, String> names) {
        var rows = new ArrayList<Element>();
        for (Device device : contents.devices()) {
            Tone tone = switch (device.status()) {
                case ON -> Tone.SUCCESS;
                case OFF -> Tone.DANGER;
                case UNKNOWN -> Tone.INFO;
            };
            // The compactor of a skill has no switch of its own that anybody has seen.
            rows.add(device.ofSkill() ? Ui.header(device.id(), device.title(), Element.EMPTY)
                    : Ui.header(device.id(), device.title(), Ui.chip(words(device.status().name()), tone)));
            if (device.entries().isEmpty() && device.hint().isEmpty()) rows.add(Ui.hint("No items set"));
            device.entries().stream().limit(contents.rows())
                    .forEach(e -> rows.add(Ui.itemRow(e.skyblockId(), names.apply(e.skyblockId()), "")));
            if (!device.hint().isEmpty()) rows.add(Ui.hint(device.hint()));
        }
        if (rows.isEmpty()) rows.add(Ui.hint("No Compactor or Deletor with you"));
        return Ui.card(Ui.header("Compactors"), rows);
    }
}
