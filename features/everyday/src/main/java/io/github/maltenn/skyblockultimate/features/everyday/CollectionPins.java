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
import java.util.StringJoiner;

/** The drops the player pinned in the collection log that can come from where the player is now. */
record CollectionPins(List<Pin> pins) {
    static final ValueKey<CollectionPins> VIEW = ValueKey.of("collection.pins", CollectionPins.class);

    /**
     * @param kcLabel what is counted ("Kills"), empty where nothing is
     * @param since how many since the last one, or in all while it has not dropped
     * @param rate {@code 1 in 500}, or the player's own chance, empty when unknown
     * @param byNow how many players in a hundred would have it by now, -1 when nobody can say
     */
    record Pin(String itemId, String name, String kcLabel, long since, String rate, int byNow) {}

    Element content() {
        var rows = new ArrayList<Element>();
        for (Pin pin : pins) {
            if (pin.kcLabel().isEmpty() && pin.byNow() < 0) {
                rows.add(Ui.itemRow(pin.itemId(), pin.name(), pin.rate()));
                continue;
            }
            rows.add(Ui.itemRow(pin.itemId(), pin.name(), pin.kcLabel().isEmpty() ? pin.rate()
                    : CollectionBanner.number(pin.since()) + " " + pin.kcLabel().toLowerCase(Locale.ROOT)));
            var under = new StringJoiner(" · ");
            if (!pin.kcLabel().isEmpty() && !pin.rate().isEmpty()) under.add(pin.rate());
            if (pin.byNow() >= 0) under.add("about " + pin.byNow() + "% would have it");
            if (under.length() > 0) rows.add(Ui.hint(under.toString()));
        }
        return Ui.card(Ui.header("Hunting for"), rows);
    }

    static HudWidget widget() {
        var example = new CollectionPins(List.of(new Pin("SCYTHE_BLADE", "Scythe Blade", "Kills", 340, "About 1 in 195", -1)));
        return HudWidget.builder("everyday.collection_pins").name("Pinned drops")
                .settings("everyday.collection_log").rows(2)
                .placement(Placement.screen(Anchor.TOP_LEFT, 6, 120))
                .content(v -> v.get(VIEW).map(CollectionPins::content).orElse(Element.EMPTY))
                .preview(VIEW, example).build();
    }
}
