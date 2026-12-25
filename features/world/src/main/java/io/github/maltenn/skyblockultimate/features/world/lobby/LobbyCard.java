package io.github.maltenn.skyblockultimate.features.world.lobby;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;

/**
 * @param nearest metres to the present the marks lead to, or null
 * @param lobby another lobby with presents, shown when none is left here, or empty
 */
record LobbyCard(int left, Long nearest, String lobby, int there) {
    static final ValueKey<LobbyCard> CARD = ValueKey.of("world.lobby_card", LobbyCard.class);

    static HudWidget widget() {
        return HudWidget.builder("world.lobby_hunt").name("Lobby presents").show(Show.WHEN_ACTIVE)
                .happening(reader -> reader.get(CARD).isPresent())
                .preview(CARD, new LobbyCard(12, 24L, "", 0))
                .content(reader -> reader.get(CARD).map(LobbyCard::render).orElse(Element.EMPTY)).build();
    }

    private Element render() {
        if (left == 0) return Ui.card("Presents", Ui.row("Next lobby", lobby, Tone.ACCENT), Ui.row("Left there", "" + there));
        if (nearest == null) return Ui.card("Presents", Ui.row("Left here", "" + left, Tone.ACCENT));
        return Ui.card("Presents", Ui.row("Left here", "" + left, Tone.ACCENT), Ui.row("Next", nearest + " m"));
    }
}
