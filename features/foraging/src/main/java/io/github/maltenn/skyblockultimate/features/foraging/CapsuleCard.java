package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;

record CapsuleCard(String target, int active, int number, CapsuleRun.Outcome outcome, long elapsed,
                   Double left, CapsuleBook.Record stats, Long plain, Long masterful, boolean low) {
    static final ValueKey<CapsuleCard> KEY = ValueKey.of("foraging.capsule_card", CapsuleCard.class);

    static HudWidget widget() {
        return HudWidget.builder("foraging.capsule").name("Capsule").show(Show.WHEN_ACTIVE)
                .activity(KEY).happening(r -> r.get(KEY).isPresent())
                .placement(Placement.below(Id.of("foraging.wood_rate"), 4)).takesTurns("foraging.lasso", 10)
                .content(CapsuleCard::render)
                .preview(KEY, new CapsuleCard("Rockmite", 1, 2, null, 700, 1.4,
                        new CapsuleBook.Record(5, 2, 2, 4, 2100), 12L, 0L, false)).build();
    }

    static Element render(ValueReader reader) {
        boolean details = reader.get(HudWidget.EXPANDED).orElse(false);
        return reader.get(KEY).map(card -> card.draw(details)).orElse(Element.EMPTY);
    }

    private Element draw(boolean details) {
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Target", target));
        Element chip;
        if (outcome != null) {
            chip = outcome == CapsuleRun.Outcome.CAUGHT
                    ? Ui.chip("Caught", Tone.SUCCESS) : Ui.chip("Escaped", Tone.DANGER);
            rows.add(Ui.row("Catch time", Math.round(elapsed / 100.0) / 10.0 + "s"));
        } else {
            chip = Ui.chip(active > 1 ? "Catching " + active : "Catching", Tone.NEUTRAL);
            String timing = "Waiting " + elapsed / 1000 + "s";
            if (left != null) {
                rows.add(Ui.meter(left == 0 ? 1f : (float) (elapsed / stats.meanMillis())));
                timing = left == 0 ? "Any moment" : "About " + left + "s left";
            }
            rows.add(Ui.hint(timing + (number > 1 ? " · throw " + number : "")));
        }
        if (details && stats.thrown() > 1) rows.add(Ui.row("This critter", stats.caught() + "/" + stats.thrown() + " caught"));
        if (plain != null) {
            String count = plain + " left" + (masterful > 0 ? " · " + masterful + " Masterful" : "");
            rows.add(low ? Ui.row("Capsules", count, Tone.WARNING) : Ui.row("Capsules", count));
        }
        return Ui.card(Ui.header("Capsule", chip), rows);
    }
}
