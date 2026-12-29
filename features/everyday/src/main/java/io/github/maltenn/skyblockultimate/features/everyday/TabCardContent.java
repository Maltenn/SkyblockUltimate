package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.TabSectionPatterns.*;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

final class TabCardContent {
    private TabCardContent() {}

    static Element build(TabSections.Section section, List<String> choice, int max, boolean meters,
                         boolean hideNone, boolean icons, boolean expanded, List<String> hints) {
        boolean empty = section.empty(hideNone);
        if (empty && hints.isEmpty()) return Element.EMPTY;
        String title = section.title();
        String icon = icons ? TabIcons.of(section.key()) : null;
        Element header = section.value().isEmpty() ? Ui.header(icon, title, Element.EMPTY)
                : Ui.header(icon, title, Ui.chip(section.value(), Tone.NEUTRAL));
        List<Element> rows = new ArrayList<>();
        if (!empty) {
            for (String line : TabLinePicks.select(section.lines(), choice, max, expanded)) {
                var pair = KEY_VALUE.compiled().matcher(line);
                boolean split = pair.matches();
                String value = split ? pair.group("value") : line;
                rows.add(split ? (icons ? Ui.symbolRow(pair.group("label"), value) : Ui.row(pair.group("label"), value)) : Ui.line(line));
                if (meters) meter(value, rows);
            }
        }
        hints.forEach(hint -> rows.add(Ui.hint(hint)));
        // An explicit selection is one block. The standard two-row fold applies to automatic picks.
        if ((!choice.isEmpty() || !hints.isEmpty()) && !rows.isEmpty()) {
            return Ui.card(header, List.of(new Element.Flow(false, rows, Ui.ROW_GAP, Align.STRETCH)));
        }
        return Ui.card(header, rows);
    }

    private static void meter(String value, List<Element> rows) {
        var progress = PROGRESS.compiled().matcher(value);
        if (!progress.matches()) return;
        String percent = progress.group("percent");
        double ratio = percent != null ? Double.parseDouble(percent) / 100
                : Double.parseDouble(progress.group("done").replace(",", ""))
                / Double.parseDouble(progress.group("total").replace(",", ""));
        if (Double.isFinite(ratio)) rows.add(Ui.meter((float) ratio));
    }
}
