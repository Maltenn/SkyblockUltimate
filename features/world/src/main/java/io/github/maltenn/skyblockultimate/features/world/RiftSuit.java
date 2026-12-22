package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Living Metal suit progress: wakes when a piece moves on and goes for good once the suit is full. */
@RegisterFeature(id = "world.rift_suit", islands = {RiftTime.ISLAND, "the_rift"})
public final class RiftSuit implements Feature {
    private static final String PREFIX = "world.rift_suit.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> FULL_LINE = Setting.toggle(PREFIX + "full_line", true);

    static final ValueKey<Long> PERCENT = ValueKey.of("world.suit_percent", Long.class);
    static final ValueKey<Long> FULL = ValueKey.of("world.suit_full", Long.class);
    static final ValueKey<SuitProgress> CARD = ValueKey.of("world.suit_card", SuitProgress.class);
    static final Id PIECE = Id.of("world.suit_piece_full");

    private static final List<ValueKey<SkyblockItem>> SLOTS = List.of(SkyblockValues.ARMOR_HELMET,
            SkyblockValues.ARMOR_CHESTPLATE, SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS);

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> percent, full;
    private ValuePublisher<SuitProgress> card;
    /** Pieces seen below full, by item id and slot, so putting on a finished piece says nothing. */
    private final Set<String> growing = new HashSet<>();
    private SuitProgress last = new SuitProgress(List.of());

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        percent = context.own(values.publish(PERCENT));
        full = context.own(values.publish(FULL));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(widget()));
        for (var slot : SLOTS) context.own(values.observe(slot, ignored -> read()));
        context.own(settings.onChange(HUD, ignored -> show()));
        read();
    }

    static HudWidget widget() {
        return HudWidget.builder("world.rift_suit").name("Living Metal suit")
                .placement(Placement.below(Id.of("world.rift_time"), 4)).show(Show.WHEN_ACTIVE).rows(1)
                .activity(PERCENT).content(v -> v.get(CARD).map(RiftSuit::render).orElse(Element.EMPTY))
                .preview(CARD, new SuitProgress(List.of(piece("Helmet", 100), piece("Chestplate", 64),
                        piece("Leggings", 12), new SuitProgress.Piece("Boots", Optional.empty())))).build();
    }

    private static SuitProgress.Piece piece(String slot, int percent) {
        return new SuitProgress.Piece(slot, Optional.of(percent));
    }

    static Element render(SuitProgress suit) {
        var rows = new ArrayList<Element>();
        rows.add(Ui.meter(suit.percent() / 100f));
        for (var piece : suit.pieces()) {
            rows.add(piece.percent().isEmpty() ? Ui.hint(piece.slot() + " · not started")
                    : piece.full() ? Ui.row(piece.slot(), "Full", Tone.SUCCESS)
                            : Ui.row(piece.slot(), piece.percent().get() + "%"));
        }
        return Ui.card(Ui.header("Living Metal", Ui.value(suit.percent() + "%", Tone.ACCENT)), rows);
    }

    private void read() {
        List<Optional<SkyblockItem>> worn = new ArrayList<>();
        for (var slot : SLOTS) worn.add(values.get(slot));
        var next = SuitProgress.of(worn);
        if (next.equals(last)) return;
        last = next;
        if (next.started()) {
            percent.set((long) next.percent());
            full.set((long) next.full());
        } else {
            percent.clear();
            full.clear();
        }
        show();
        for (int i = 0; i < SLOTS.size(); i++) {
            var item = worn.get(i).orElse(null);
            if (item == null || item.number(SuitProgress.FIELD).isEmpty()) continue;
            String key = item.uuid().orElse(item.id());
            if (item.number(SuitProgress.FIELD).get().doubleValue() < SuitProgress.FULL) growing.add(key);
            else if (growing.remove(key)) {
                triggers.fire(PIECE, Map.of("item", item.name(), "full", (long) next.full()));
                if (settings.get(FULL_LINE))
                    alerts.line(next.done() ? "Living Metal suit full" : item.name() + " · full Living Metal", 3);
            }
        }
    }

    private void show() {
        if (settings.get(HUD) && last.started() && !last.done()) card.set(last);
        else card.clear();
    }
}
