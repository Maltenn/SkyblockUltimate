package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.DraconicAltar;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "combat.sacrifice", islands = {"combat_3", "the_end"})
public final class Sacrifice implements Feature {
    public static final Setting<Boolean> CARD_ON = Setting.toggle("combat.sacrifice.card", true);
    public static final Setting<Boolean> SHOW_NET = Setting.toggle("combat.sacrifice.show_net", true);
    public static final Setting<Boolean> ESTIMATE = Setting.toggle("combat.sacrifice.estimate", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("combat.sacrifice.tooltip", true);
    /** The middle of the Void Slate's floor. Source: SkyHanni DraconicSacrificeTracker.kt. */
    private static final Vec3 ALTAR = new Vec3(-593.5, 5, -275.5);
    private static final double NEAR = 12;
    public static final ValueKey<Long> COUNT = ValueKey.of("combat.sacrifice_count", Long.class);
    public static final ValueKey<Long> ESSENCE = ValueKey.of("combat.sacrifice_essence", Long.class);
    public static final ValueKey<Long> NET = ValueKey.of("combat.sacrifice_net", Long.class);
    public static final ValueKey<Long> LAST = ValueKey.of("combat.sacrifice_last_net", Long.class);
    static final ValueKey<SacrificeCard> CARD = ValueKey.of("combat.sacrifice_card", SacrificeCard.class);
    static final ValueKey<Element> BEFORE = ValueKey.of("combat.sacrifice_before", Element.class);
    static final ValueKey<Boolean> RECENT = ValueKey.of("combat.sacrifice_recent", Boolean.class);

    private SacrificeBook book;
    private Settings settings;
    private Triggers triggers;
    private InstantSource clock;
    private Instant burned;
    private ValuePublisher<Long> count, essence, net, last;
    private ValuePublisher<Boolean> recent;
    private ValuePublisher<SacrificeCard> card;
    private ValuePublisher<Element> before;
    private Prices prices;
    private Values values;
    private PlayerPosition position;
    private SkyblockItem hovered;
    private List<TooltipLine> lines = List.of();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        prices = context.service(Prices.class);
        position = context.service(PlayerPosition.class);
        hovered = null;
        var tracker = context.service(Trackers.class).tracker(context.featureId());
        book = new SacrificeBook(tracker, prices);
        context.own(tracker.onReset(this::publish));
        values = context.service(Values.class);
        count = context.own(values.publish(COUNT));
        essence = context.own(values.publish(ESSENCE));
        net = context.own(values.publish(NET));
        last = context.own(values.publish(LAST));
        card = context.own(values.publish(CARD));
        recent = context.own(values.publish(RECENT));
        before = context.own(values.publish(BEFORE));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.sacrifice").hiddenByDefault()
                .takesTurns("combat.dragon_profit", 10).name("hud.combat.sacrifice")
                .placement(Placement.below(Id.of("combat.end_protector"), 4))
                .show(Show.WHEN_ACTIVE).activity(RECENT).happening(v -> v.get(RECENT).orElse(false))
                .content(v -> v.get(BEFORE).isPresent() ? v.get(BEFORE).orElseThrow() : v.get(CARD).map(c -> v.get(HudWidget.EXPANDED).orElse(false)
                        ? c.details() : v.get(RECENT).orElse(false) ? c.content() : Element.EMPTY).orElse(Element.EMPTY))
                .preview(CARD, SacrificeCard.preview()).preview(RECENT, true).build()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SacrificePatterns.OWN, this::sacrifice));
        context.own(chat.on(context.featureId(), SacrificePatterns.BONUS, this::bonus));
        context.own(settings.onChange(CARD_ON, ignored -> publish()));
        context.own(settings.onChange(SHOW_NET, ignored -> publish()));
        context.own(settings.onChange(ESTIMATE, ignored -> before()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> before()));
        context.own(context.service(Tooltips.class).add(context.featureId(), this::tooltip));
        context.on(PricesUpdated.class, ignored -> {
            hovered = null;
            before();
        });
        context.own(values.observe(BazaarTax.PERCENT, ignored -> {
            hovered = null;
            before();
        }));
        var tooltip = context.own(values.publish(DraconicAltar.TOOLTIP));
        tooltip.set(settings.get(TOOLTIP));
        context.own(settings.onChange(TOOLTIP, enabled -> {
            hovered = null;
            tooltip.set(enabled);
        }));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        WarpMemory.onProfile(context, this::publish, this::reset);
        context.scheduler().every(20, () -> {
            if (burned != null && !clock.instant().isBefore(burned.plusSeconds(60))) {
                burned = null;
            }
            before();
        });
        reset();
    }

    private void reset() {
        burned = null;
        publish();
        before();
    }

    private Optional<AltarEstimate> estimate(SkyblockItem item) {
        return Optional.ofNullable(AltarEstimate.of(item, book.average(item.name().strip()), prices, SaleFees.of(values)));
    }

    /** The piece in the hand beside the altar. */
    private void before() {
        var held = settings.get(ESTIMATE) && position.feet().filter(at -> at.distanceTo(ALTAR) <= NEAR).isPresent()
                ? values.get(SkyblockValues.HELD_ITEM) : Optional.<SkyblockItem>empty();
        var next = held.flatMap(item -> estimate(item).map(known ->
                SacrificeCard.before(item.name().strip(), known, settings.get(SHOW_NET)))).orElse(null);
        if (next == null) before.clear();
        else if (!next.equals(values.get(BEFORE).orElse(null))) before.set(next);
        if (burned != null || next != null) recent.set(true);
        else recent.clear();
    }

    /** Asked in every frame: the same item gives the same lines. */
    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (item == hovered || item.equals(hovered)) return lines;
        hovered = item;
        lines = settings.get(TOOLTIP) ? estimate(item).map(known -> {
            var all = new ArrayList<TooltipLine>();
            all.add(new TooltipLine("Draconic Altar: " + ShortNumber.grouped(known.essence()) + " essence"
                    + (known.net().isPresent() ? " · " + SacrificeCard.signed(known.net().getAsDouble()) : ""),
                    TooltipLine.GRAY));
            known.average().ifPresent(coins -> all.add(new TooltipLine("With an average bonus: "
                    + SacrificeCard.signed(coins), coins < 0 ? TooltipLine.RED : TooltipLine.GREEN)));
            return List.copyOf(all);
        }).orElse(List.of()) : List.of();
        return lines;
    }

    private void sacrifice(TextMatch match) {
        String item = match.group("item").strip();
        long amount = match.number("amount");
        burned = clock.instant();
        book.sacrifice(item, amount);
        publish();
        hovered = null;
        before();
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
