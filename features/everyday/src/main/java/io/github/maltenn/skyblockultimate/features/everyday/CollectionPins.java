package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The drops the player pinned in the collection log that can come from where the player is now. */
record CollectionPins(List<Pin> pins) {
    static final ValueKey<CollectionPins> VIEW = ValueKey.of("collection.pins", CollectionPins.class);

    /**
     * @param kcLabel what is counted ("Kills"), empty where nothing is
     * @param since how many since the last one, or in all while it has not dropped
     * @param oneIn the drop table's rate, 0 when unknown
     */
    record Pin(String itemId, String name, String kcLabel, long since, long oneIn) {
        /** How likely it was to drop by now, in percent, or -1 when that is not known. */
        int chance() {
            if (oneIn <= 1 || kcLabel.isEmpty()) return -1;
            return (int) Math.round(100 * (1 - Math.pow(1 - 1.0 / oneIn, since)));
        }
    }

    Element content() {
        var rows = new ArrayList<Element>();
        for (Pin pin : pins) {
            String rate = pin.oneIn() > 0 ? "1 in " + CollectionBanner.number(pin.oneIn()) : "";
            if (pin.kcLabel().isEmpty()) {
                rows.add(Ui.itemRow(pin.itemId(), pin.name(), rate));
                continue;
            }
            rows.add(Ui.itemRow(pin.itemId(), pin.name(),
                    CollectionBanner.number(pin.since()) + " " + pin.kcLabel().toLowerCase(Locale.ROOT)));
            if (!rate.isEmpty()) rows.add(Ui.hint(rate + (pin.chance() < 0 ? "" : " · " + pin.chance() + "% by now")));
        }
        return Ui.card(Ui.header("Hunting for"), rows);
    }

    static HudWidget widget() {
        var example = new CollectionPins(List.of(new Pin("SCYTHE_BLADE", "Scythe Blade", "Kills", 340, 500)));
        return HudWidget.builder("everyday.collection_pins").name("Pinned drops")
                .settings("everyday.collection_log").rows(2)
                .placement(Placement.screen(Anchor.TOP_LEFT, 6, 120))
                .content(v -> v.get(VIEW).map(CollectionPins::content).orElse(Element.EMPTY))
                .preview(VIEW, example).build();
    }
}
