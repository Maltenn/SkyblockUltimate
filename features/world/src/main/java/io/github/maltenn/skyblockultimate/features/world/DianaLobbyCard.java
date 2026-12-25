package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;

record DianaLobbyCard(int players, int party, int count, long window, long threshold, boolean known) {
    static final ValueKey<DianaLobbyCard> CARD = ValueKey.of("diana.lobby_card", DianaLobbyCard.class);

    static HudWidget widget() {
        return HudWidget.builder("world.diana_lobby").hiddenByDefault().name("Diana lobby")
                .placement(Placement.below(Id.of("world.diana_times"), 4)).rows(2)
                .happening(r -> r.get(CARD).isPresent())
                .content(r -> r.get(CARD).map(DianaLobbyCard::render).orElse(Element.EMPTY))
                .preview(CARD, new DianaLobbyCard(18, 3, 5, 60, 4, true)).build();
    }

    private Element render() {
        Tone tone = count >= threshold ? Tone.WARNING : Tone.ACCENT;
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Players", Integer.toString(players), Tone.ACCENT));
        rows.add(known ? Ui.row("Party", Integer.toString(party), Tone.ACCENT) : Ui.hint("Party not known"));
        rows.add(Ui.row("Just joined", count + " in " + window + "s", tone));
        return Ui.card(Ui.header("Diana lobby", Ui.chip(Integer.toString(count), tone)), rows);
    }
}
