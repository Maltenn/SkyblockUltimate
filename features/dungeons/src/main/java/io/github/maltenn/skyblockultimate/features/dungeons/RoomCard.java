package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.*;

final class RoomCard {
    static Element render(String name, String shape, int secrets) {
        String form = shape.equals("L") ? "L shape" : shape;
        return Ui.card(Ui.row(name, secrets <= 0 ? form : secrets + (secrets == 1 ? " secret · " : " secrets · ") + form));
    }
}
