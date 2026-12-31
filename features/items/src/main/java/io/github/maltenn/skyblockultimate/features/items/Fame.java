package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;

@RegisterFeature(id = "items.fame")
public final class Fame implements Feature, Tooltips.ShiftProvider {
    private static final TitleMatch TITLE = new TitleMatch(FamePatterns.TITLE);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("items.fame.tooltip", true);
    public static final Setting<Boolean> LADDER = Setting.toggle("items.fame.ladder", true).onlyIf(TOOLTIP);
    public static final Setting<Boolean> TRACK = Setting.toggle("items.fame.track_spending", true);
    public static final Setting<Boolean> LINE = Setting.toggle("items.fame.rank_up_line", false);
    static final Setting<String> STATE = Setting.text("items.fame.state", "");

    static final ValueKey<String> RANK = ValueKey.of("items.fame_rank", String.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("items.fame_total", Long.class);
    static final ValueKey<Boolean> ESTIMATED = ValueKey.of("items.fame_estimated", Boolean.class);
    static final ValueKey<String> NEXT_RANK = ValueKey.of("items.fame_next_rank", String.class);
    static final ValueKey<Long> TO_NEXT = ValueKey.of("items.fame_to_next", Long.class);
    static final ValueKey<Double> PROGRESS = ValueKey.of("items.fame_progress", Double.class);
    static final ValueKey<Double> MULTIPLIER = ValueKey.of("items.fame_multiplier", Double.class);
    static final ValueKey<Double> NEXT_MULTIPLIER = ValueKey.of("items.fame_next_multiplier", Double.class);
    static final ValueKey<Long> VOTES = ValueKey.of("items.fame_votes", Long.class);
    static final ValueKey<Long> NEXT_VOTES = ValueKey.of("items.fame_next_votes", Long.class);

    private ValuePublisher<String> rank;
    private ValuePublisher<Long> total;
    private ValuePublisher<Boolean> estimated;
    private ValuePublisher<String> nextRank;
    private ValuePublisher<Long> toNext;
    private ValuePublisher<Double> progress;
    private ValuePublisher<Double> multiplier;
    private ValuePublisher<Double> nextMultiplier;
    private ValuePublisher<Long> votes;
    private ValuePublisher<Long> nextVotes;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private FameState data;
    private String profile;
    private Long previousBits;
    private Long sidebarBits;
    private long pendingDrop;
    private SkyblockState sky;
    private boolean shop;
    private long closedUntil;
    private List<String> lore;
    private List<TooltipLine> normal;
    private List<TooltipLine> shifted;
    private FameState.Rates shown;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        sky = context.service(SkyblockState.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        rank = context.own(values.publish(RANK));
        total = context.own(values.publish(TOTAL));
        estimated = context.own(values.publish(ESTIMATED));
        nextRank = context.own(values.publish(NEXT_RANK));
        toNext = context.own(values.publish(TO_NEXT));
        progress = context.own(values.publish(PROGRESS));
        multiplier = context.own(values.publish(MULTIPLIER));
        nextMultiplier = context.own(values.publish(NEXT_MULTIPLIER));
        votes = context.own(values.publish(VOTES));
        nextVotes = context.own(values.publish(NEXT_VOTES));
        data = FameState.decode(settings.get(STATE));
        profile = values.get(SkyblockValues.PROFILE_ID).orElse("");
        shop = false;
        lore = null;
        sidebarBits = null;
        baseline();
        var triggers = context.service(Triggers.class);
        var alerts = context.service(Alerts.class);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), FamePatterns.UP,
                match -> rankUp(match.group("rank"), triggers, alerts)));
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), this));
        context.on(MenuChanged.class, event -> menu(event.menu().orElse(null)));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            // After a warp the id arrives after the purse. That reading is already this profile's.
            boolean switched = !profile.isEmpty();
            profile = id.orElse("");
            if (switched) baseline();
            refresh();
        }));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> baseline()));
        context.own(values.observe(SkyblockValues.BITS, bits -> purse(bits.orElse(null))));
        // The sidebar publishes Bits before SERVER. Wait for the complete change so a
        // simultaneous server switch can cancel the drop and retain only the new baseline.
        context.on(SidebarChanged.class, ignored -> {
            if (sidebarBits != null) previousBits = sidebarBits;
            sidebarBits = null;
            if (pendingDrop > 0) update(data.spend(pendingDrop));
            pendingDrop = 0;
        });
        refresh();
        menu(sky.menu().orElse(null));
    }

    private void baseline() {
        previousBits = null;
        pendingDrop = 0;
        closedUntil = 0;
    }

    private void menu(Menu menu) {
        boolean open = menu != null && (menu.type().equals("community_shop")
                || TITLE.test(menu.title()));
        if (shop && !open) closedUntil = clock.millis() + 10000;
        shop = open;
        var reading = FameReading.read(menu);
        lore = reading == null ? null : reading.lore();
        if (reading != null) update(data.read(reading, profile, clock.instant().getEpochSecond()));
    }

    private void purse(Long bits) {
        Long before = previousBits;
        sidebarBits = bits;
        previousBits = bits;
        if (before == null || bits == null || bits >= before || !settings.get(TRACK)) return;
        if (shop || values.get(SkyblockValues.MENU).orElse("").equals("community_shop") || clock.millis() < closedUntil) {
            if (sky.sidebar().lines().isEmpty()) update(data.spend(before - bits));
            else pendingDrop = before - bits;
        }
    }

    private void rankUp(String name, Triggers triggers, Alerts alerts) {
        var reading = FameReading.rankOnly(name, List.of());
        // Chat invalidates the total even if a menu already reported the new rank.
        update(new FameState(name, -1, reading.next(), reading.need(), 0, 0, 0, false,
                clock.instant().getEpochSecond(), profile, data.factors()));
        var rates = data.rates(profile);
        var fields = new HashMap<String, Object>();
        fields.put("rank", name);
        if (reading.need() > 0) {
            fields.put("next_rank", reading.next());
            fields.put("to_next", reading.need() - FameLadder.find(name).fame());
        }
        if (rates.current() != null) fields.put("multiplier", rates.current());
        triggers.fire(Id.of("items.fame_rank_up"), fields);
        if (settings.get(LINE)) alerts.asked(FameLines.rankUp(data, rates), 3);
    }

    private void update(FameState next) {
        if (!data.equals(next)) {
            data = next;
            settings.set(STATE, next.encode());
            refresh();
        }
    }

    private static <T> void publish(ValuePublisher<T> owner, T value) {
        if (value == null) owner.clear();
        else owner.set(value);
    }

    private void refresh() {
        var rates = data.rates(profile);
        var base = FameLadder.find(data.rank());
        publish(rank, data.rank().isEmpty() ? null : data.rank());
        publish(total, data.total() < 0 ? null : data.total());
        publish(estimated, data.total() < 0 ? null : data.estimated());
        publish(nextRank, data.next().isEmpty() ? null : data.next());
        publish(toNext, data.left() < 0 ? null : data.left());
        publish(progress, base == null || data.total() < 0 || data.need() <= base.fame() ? null
                : Math.clamp((double) (data.total() - base.fame()) / (data.need() - base.fame()), 0, 1));
        publish(multiplier, rates.current());
        publish(nextMultiplier, rates.next());
        publish(votes, rates.votes() == 0 ? null : rates.votes());
        publish(nextVotes, rates.nextVotes() == 0 ? null : rates.nextVotes());
        shown = rates;
        normal = null;
        shifted = null;
    }

    @Override
    public List<TooltipLine> lines(SkyblockItem item, boolean shiftDown) {
        return iconLines(item.lore(), shiftDown);
    }

    @Override
    public List<TooltipLine> iconLines(List<String> hovered, boolean shiftDown) {
        if (lore == null || !lore.equals(hovered) || !settings.get(TOOLTIP)) return List.of();
        // Written for the first hover after a change.
        if (shiftDown && settings.get(LADDER)) {
            if (shifted == null) shifted = FameLines.build(data, shown, true);
            return shifted;
        }
        if (normal == null) normal = FameLines.build(data, shown, false);
        return normal;
    }
}
