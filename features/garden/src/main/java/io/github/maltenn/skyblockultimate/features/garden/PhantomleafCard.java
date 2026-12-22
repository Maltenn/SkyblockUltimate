package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

final class PhantomleafCard {
    private PhantomleafCard() {}

    static Element draw(long count, long cap, double distance, boolean restart) {
        var rows = new ArrayList<Element>();
        if (count == 1) {
            rows.add(Ui.value("1 spot \u00b7 " + (distance < 0.5 ? "<1" : Math.round(distance)) + " m", Tone.SUCCESS));
        } else if (count > 1) {
            rows.add(Ui.value((count > cap ? cap + "+" : Long.toString(count)) + " spots \u00b7 walk to narrow"));
        }
        if (restart) rows.add(Ui.hint("Moved spot? Starting over"));
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Phantomleaf"), rows);
    }
}
