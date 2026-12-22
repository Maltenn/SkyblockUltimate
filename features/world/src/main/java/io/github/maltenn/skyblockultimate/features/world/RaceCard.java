package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;

record RaceCard(String name, long millis, int stop, int count, long best, Long delta,
                int layer, String area, String next, boolean recording, int runs, int splits, String source) {
    static final ValueKey<RaceCard> KEY = ValueKey.of("world.races_card", RaceCard.class);

    static HudWidget widget() {
        return HudWidget.builder("world.races").name("Races").show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(KEY).isPresent())
                .content(v -> v.get(KEY).map(c -> c.render(v.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY))
                .preview(KEY, new RaceCard("Precursor Ruins", 65400, 12, 40, 72443, -800L,
                        0, "", "", false, 3, 40, "learned")).build();
    }

    static String time(long ms) {
        return ms / 60000 + ":" + (ms / 1000 % 60 < 10 ? "0" : "") + ms / 1000 % 60;
    }

    static String exact(long ms) {
        return time(ms) + "." + fraction(ms);
    }

    static String fraction(long ms) {
        return Long.toString(1000 + ms % 1000).substring(1);
    }

    private Element render(boolean details) {
        var rows = new ArrayList<Element>();
        if (layer > 0) {
            Element current = Ui.row("Layer " + layer + "/6", area);
            rows.add(next.isEmpty() ? current : Element.row(5, current, Ui.hint("next " + next)));
        }
        if (count > 0) {
            Element progress = Ui.row("Stop", stop + "/" + count);
            if (delta != null && layer == 0) {
                long tenths = (Math.abs(delta) + 50) / 100;
                String label = delta < 0 ? "Ahead −" : delta > 0 ? "Behind +" : "Even +";
                var chip = Ui.chip(label + tenths / 10 + "." + tenths % 10 + "s",
                        delta > 0 ? Tone.WARNING : Tone.SUCCESS);
                progress = Element.row(5, progress, chip);
            }
            rows.add(progress);
            rows.add(Ui.meter((float) stop / count));
        }
        if (best > 0 || details) {
            String session = details ? "Runs " + runs : "";
            String value = best > 0 ? "Best " + (layer == 0 ? exact(best) : time(best)) : "";
            rows.add(Ui.line(value + (best > 0 && details ? " · " : "") + session));
        }
        if (recording) rows.add(Ui.hint("Recording route"));
        if (details && count > 0) {
            rows.add(Ui.line(count + " points · " + source + (splits > 0 ? " · Best splits " + splits : "")));
        }
        return Ui.card(Ui.header(name, Ui.value(time(millis) + "." + millis / 100 % 10)), rows);
    }
}
