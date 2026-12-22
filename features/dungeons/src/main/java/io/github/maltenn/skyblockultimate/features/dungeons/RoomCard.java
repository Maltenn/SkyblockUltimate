package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.*;

final class RoomCard {
    static Element render(String name, String shape, int secrets) {
        String suffix = secrets <= 0 ? "" : " · " + secrets + (secrets == 1 ? " secret" : " secrets");
        return Ui.card(Ui.row(name, shape + suffix));
    }
}
