package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.StringJoiner;

record LassoCard(LassoRun.Outcome result, Long reaction, long elapsed, boolean sessionRow) {
    static final ValueKey<LassoCard> KEY = ValueKey.of("foraging.lasso_card", LassoCard.class);

    static HudWidget widget() {
        return HudWidget.builder("foraging.lasso").name("Lasso").show(Show.WHEN_ACTIVE)
                .activity(LassoHunt.PROGRESS, LassoHunt.READY)
                .happening(r -> r.get(KEY).isPresent())
                .placement(Placement.below(Id.of("foraging.wood_rate"), 4)).content(LassoCard::render)
                .preview(KEY, new LassoCard(null, null, 0, true))
                .preview(LassoHunt.TARGET, "Cinderbat").preview(LassoHunt.PROGRESS, 64L)
                .preview(LassoHunt.SECONDS_LEFT, 1.4).preview(LassoHunt.READY, false)
                .preview(LassoHunt.STAGE, 1L).preview(LassoHunt.LEARNING, false)
                .preview(LassoHunt.CAUGHT_SESSION, 7L).preview(LassoHunt.ATTEMPTS_SESSION, 9L)
                .preview(LassoHunt.EARLY_SESSION, 1L).preview(LassoHunt.CATCH_RATE, 700.0 / 9)
                .preview(LassoHunt.REACTION_MS, 239L).preview(LassoHunt.REACTION_AVG_MS, 264L).build();
    }

    static Element render(ValueReader reader) {
        var card = reader.get(KEY).orElse(null);
        if (card == null) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Target", reader.get(LassoHunt.TARGET).orElse("Unknown")));
        Element trailing;
        if (card.result != null) {
            trailing = switch (card.result) {
                case CAUGHT -> Ui.chip("Caught", Tone.SUCCESS);
                case EARLY -> Ui.chip("Too early", Tone.DANGER);
                case ESCAPED, GONE -> Ui.chip("Escaped", Tone.DANGER);
            };
            if (card.reaction != null) rows.add(Ui.row("Reaction", card.reaction + "ms"));
        } else {
            boolean ready = reader.get(LassoHunt.READY).orElse(false);
            Long progress = reader.get(LassoHunt.PROGRESS).orElse(null);
            Double left = reader.get(LassoHunt.SECONDS_LEFT).orElse(null);
            long stage = reader.get(LassoHunt.STAGE).orElse(1L);
            var hint = new StringJoiner(" · ");
            if (stage > 1) hint.add("Bar " + stage);
            if (progress == null) {
                trailing = Element.EMPTY;
                hint.add("Waiting " + card.elapsed + "s");
            } else {
                Tone tone = ready ? Tone.SUCCESS
                        : progress >= 80 || (left != null && left < 1) ? Tone.WARNING : Tone.NEUTRAL;
                String prefix = reader.get(LassoHunt.LEARNING).orElse(false) ? "~" : "";
                trailing = ready ? Ui.chip("REEL", tone) : Ui.value(prefix + progress + "%", tone);
                rows.add(Ui.meter(progress / 100f, tone == Tone.NEUTRAL ? Tone.ACCENT : tone));
                if (left != null) rows.add(Ui.row("Time left", left + "s"));
            }
            if (hint.length() > 0) rows.add(Ui.hint(hint.toString()));
        }
        long attempts = reader.get(LassoHunt.ATTEMPTS_SESSION).orElse(0L);
        if (card.sessionRow && attempts > 0) {
            long caught = reader.get(LassoHunt.CAUGHT_SESSION).orElse(0L);
            rows.add(Ui.row("This session", WoodCard.number(caught) + "/" + WoodCard.number(attempts) + " caught"
                    + " · " + Math.round(reader.get(LassoHunt.CATCH_RATE).orElse(0.0)) + "%"));
        }
        return Ui.card(Ui.header("Lasso", trailing), rows);
    }
}
