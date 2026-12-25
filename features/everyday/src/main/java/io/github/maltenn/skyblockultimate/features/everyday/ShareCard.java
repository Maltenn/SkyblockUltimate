package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Channel;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Next;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.List;

/**
 * SAFE. Shows the exact line the Share key sends, where it goes and which key it is. The key itself
 * lives in the platform and works only while this feature is on.
 */
@RegisterFeature(id = "everyday.share")
public final class ShareCard implements Feature {
    static final int LINE = 46;
    static final ValueKey<String> LABEL = ValueKey.of("share.label", String.class);
    static final ValueKey<String> CHANNEL = ValueKey.of("share.channel", String.class);

    @Override
    public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        var label = context.own(values.publish(LABEL));
        var channel = context.own(values.publish(CHANNEL));
        context.own(context.service(Hud.class).add(widget()));
        context.own(values.observe(ShareOffers.NEXT, next -> {
            next.map(Next::label).ifPresentOrElse(label::set, label::clear);
            next.map(n -> n.channel().id()).ifPresentOrElse(channel::set, channel::clear);
        }));
    }

    static HudWidget widget() {
        return HudWidget.builder("everyday.share").name("Share key").rows(2)
                // Clear of the alert line, which sits right above the action bar.
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.ACTION_BAR),
                        Anchor.TOP_CENTER, Anchor.BOTTOM_CENTER, 0, -26, 1f))
                .happening(reader -> reader.get(ShareOffers.NEXT).isPresent())
                .content(reader -> reader.get(ShareOffers.NEXT).map(ShareCard::card).orElse(Element.EMPTY))
                .preview(ShareOffers.NEXT, new Next(Id.of("combat.vanquisher"), "Vanquisher", Channel.PARTY,
                        "x: -421, y: 98, z: -604 | Vanquisher", "G")).build();
    }

    static Element card(Next next) {
        return Ui.card(Ui.header("Share to " + next.channel().place(),
                Ui.chip(next.key(), next.channel() == Channel.ALL ? Tone.WARNING : Tone.ACCENT)),
                List.of(Element.column(Ui.ROW_GAP, lines(next.text()).stream().map(Ui::line).toList())));
    }

    /** Nothing is cut: a long line wraps, and its parts are one block, so the two-row HUD never drops the end. */
    static List<String> lines(String text) {
        var lines = new ArrayList<String>();
        String rest = text;
        while (rest.length() > LINE) {
            int space = rest.lastIndexOf(' ', LINE);
            int cut = space > 0 ? space : LINE;
            lines.add(rest.substring(0, cut));
            rest = rest.substring(cut).strip();
        }
        lines.add(rest);
        return lines;
    }
}
