package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;

/** A row that shows crops as their icons instead of a list of names. */
final class CropIcons {
    private CropIcons() {}

    /** The label, the crops' icons and, when given, a value. A crop without an icon turns the row into words. */
    static Element row(String label, List<String> crops, String value) {
        if (!FeastRead.ICONS.keySet().containsAll(crops)) {
            return Ui.row(label, String.join(", ", crops) + (value == null ? "" : " " + value));
        }
        var parts = new ArrayList<Element>();
        parts.add(Ui.flat(Span.of(label, ThemeTokens.HUD_LABEL)));
        parts.add(new Element.Flex(new Element.Spacer(8, 0), 1));
        for (int i = 0; i < crops.size(); i++) {
            if (i > 0) parts.add(new Element.Spacer(2, 0));
            parts.add(new Element.ItemIcon(FeastRead.ICONS.get(crops.get(i)), 8));
        }
        if (value != null) {
            parts.add(new Element.Spacer(4, 0));
            parts.add(Ui.value(value));
        }
        return new Element.Flow(true, parts, 0, Align.CENTER);
    }
}
