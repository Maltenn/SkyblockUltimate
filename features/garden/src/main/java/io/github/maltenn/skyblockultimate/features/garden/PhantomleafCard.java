package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

final class PhantomleafCard {
    private PhantomleafCard() {}

    static Element draw(long count, long cap, double distance, boolean restart) {
        var rows = new ArrayList<Element>();
        Element found = Element.EMPTY;
        if (count == 1) {
            found = Ui.value((distance < 0.5 ? "<1" : Math.round(distance)) + " blocks away", Tone.SUCCESS);
        } else if (count > 1) {
            found = Ui.value((count > cap ? cap + "+" : Long.toString(count)) + " spots");
            rows.add(Ui.hint("Walk, then stop"));
        }
        if (restart) rows.add(Ui.hint("The leaf moved, starting over"));
        return rows.isEmpty() && found == Element.EMPTY ? Element.EMPTY
                : Ui.card(Ui.header("Phantomleaf", found), rows);
    }
}
