package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "combat.sacrifice", islands = {"combat_3", "the_end"})
public final class Sacrifice implements Feature {
    public static final Setting<Boolean> CARD_ON = Setting.toggle("combat.sacrifice.card", true);
    public static final Setting<Boolean> SHOW_NET = Setting.toggle("combat.sacrifice.show_net", true).onlyIf(CARD_ON);
    public static final ValueKey<Long> COUNT = ValueKey.of("combat.sacrifice_count", Long.class);
    public static final ValueKey<Long> ESSENCE = ValueKey.of("combat.sacrifice_essence", Long.class);
    public static final ValueKey<Long> NET = ValueKey.of("combat.sacrifice_net", Long.class);
    public static final ValueKey<Long> LAST = ValueKey.of("combat.sacrifice_last_net", Long.class);
    static final ValueKey<SacrificeCard> CARD = ValueKey.of("combat.sacrifice_card", SacrificeCard.class);
    static final ValueKey<Boolean> RECENT = ValueKey.of("combat.sacrifice_recent", Boolean.class);

    private SacrificeBook book;
    private Settings settings;
    private Triggers triggers;
    private InstantSource clock;
    private Instant burned;
    private ValuePublisher<Long> count, essence, net, last;
    private ValuePublisher<Boolean> recent;
    private ValuePublisher<SacrificeCard> card;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        var tracker = context.service(Trackers.class).tracker(context.featureId());
        book = new SacrificeBook(tracker, context.service(Prices.class));
        context.own(tracker.onReset(this::publish));
        var values = context.service(Values.class);
        count = context.own(values.publish(COUNT));
        essence = context.own(values.publish(ESSENCE));
        net = context.own(values.publish(NET));
        last = context.own(values.publish(LAST));
        card = context.own(values.publish(CARD));
        recent = context.own(values.publish(RECENT));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.sacrifice")
                .takesTurns("combat.dragon_profit", 10).name("hud.combat.sacrifice")
                .placement(Placement.below(Id.of("combat.end_protector"), 4))
                .show(Show.WHEN_ACTIVE).activity(RECENT).happening(v -> v.get(RECENT).orElse(false))
                .content(v -> v.get(CARD).map(c -> v.get(HudWidget.EXPANDED).orElse(false)
                        ? c.details() : v.get(RECENT).orElse(false) ? c.content() : Element.EMPTY).orElse(Element.EMPTY))
                .preview(CARD, SacrificeCard.preview()).preview(RECENT, true).build()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SacrificePatterns.OWN, this::sacrifice));
        context.own(chat.on(context.featureId(), SacrificePatterns.BONUS, this::bonus));
        context.own(settings.onChange(CARD_ON, ignored -> publish()));
        context.own(settings.onChange(SHOW_NET, ignored -> publish()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        WarpMemory.onProfile(context, this::publish, this::reset);
        context.scheduler().every(20, () -> {
            if (burned != null && !clock.instant().isBefore(burned.plusSeconds(60))) {
                burned = null;
                recent.clear();
            }
        });
        reset();
    }

    private void reset() {
        burned = null;
        recent.clear();
        publish();
    }

    private void sacrifice(TextMatch match) {
        String item = match.group("item").strip();
        long amount = match.number("amount");
        burned = clock.instant();
        book.sacrifice(item, amount);
        publish();
        recent.set(true);
        var fields = new HashMap<String, Object>();
        fields.put("item", item);
        fields.put("essence", amount);
        book.lastNet().ifPresent(n -> fields.put("net", Math.round(n)));
        triggers.fire(Id.of("combat.sacrifice"), fields);
    }

    private void bonus(TextMatch match) {
        String item = match.group("item").strip();
        long amount = match.group("amount") == null ? 1 : match.number("amount");
        Instant now = clock.instant();
        book.bonus(item, amount, burned != null && !now.isBefore(burned) && now.isBefore(burned.plusSeconds(5)));
        publish();
        triggers.fire(Id.of("combat.sacrifice_bonus"), Map.of("item", item, "amount", amount));
    }

    private void publish() {
        var session = book.stats("", true);
        if (session.count() > 0) {
            count.set(session.count());
            essence.set(session.essence());
        } else {
            count.clear();
            essence.clear();
        }
        session.net().ifPresentOrElse(n -> net.set(Math.round(n)), net::clear);
        book.lastNet().ifPresentOrElse(n -> last.set(Math.round(n)), last::clear);
        if (settings.get(CARD_ON) && book.lastEssence() > 0)
            card.set(SacrificeCard.build(book, settings.get(SHOW_NET)));
        else card.clear();
    }
}
