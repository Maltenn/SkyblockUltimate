package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Sack flows only. A transfer out of a sack debits its value. */
@RegisterFeature(id = "items.sack_changes")
public final class SackChanges implements Feature {
    private static final String ID = "items.sack_changes";
    public static final Setting<String> CHAT = Setting.choice(ID + ".chat", "compact", "compact", "value", "hide", "off");
    public static final Setting<String> PRICE = Setting.choice(ID + ".price", "market", "market", "npc");
    public static final Setting<Long> MIN_VALUE = Setting.wholeNumber(ID + ".min_value", 0, 0, 1_000_000_000);
    public static final Setting<Long> MERGE_SECONDS = Setting.wholeNumber(ID + ".merge_seconds", 0, 0, 300);
    public static final Setting<Long> WINDOW_MINUTES = Setting.wholeNumber(ID + ".window_minutes", 10, 1, 60);
    public static final Setting<Long> HUD_ROWS = Setting.wholeNumber(ID + ".hud_rows", 4, 0, 8);

    static final ValueKey<Double> LAST_NET = ValueKey.of("sacks.last_net", Double.class);
    static final ValueKey<String> LAST_CHANGE = ValueKey.of("sacks.last_change", String.class);
    static final ValueKey<Double> WINDOW_NET = ValueKey.of("sacks.window_net", Double.class);
    static final ValueKey<Double> SESSION_NET = ValueKey.of("sacks.session_net", Double.class);
    static final ValueKey<Double> RATE = ValueKey.of("sacks.net_per_hour", Double.class);
    static final ValueKey<String> TOP = ValueKey.of("sacks.top_items", String.class);
    static final ValueKey<SackDisplay.Panel> PANEL = ValueKey.of("sacks.panel", SackDisplay.Panel.class);
    private static final Id CHANGED = Id.of("sacks.changed");
    private static final Id ITEM_CHANGED = Id.of("sacks.item_changed");

    private FeatureContext context;
    private Settings settings;
    private Triggers triggers;
    private Tracker tracker;
    private static final class Kept { SackLedger ledger; boolean hoverSeen; }
    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private Kept kept = new Kept();
    private TextMatch summary;
    private SackLedger.Batch pending;
    private Subscription timer;
    private ValuePublisher<Double> lastNet;
    private ValuePublisher<String> lastChange;
    private ValuePublisher<Double> windowNet;
    private ValuePublisher<Double> sessionNet;
    private ValuePublisher<Double> rate;
    private ValuePublisher<String> top;
    private ValuePublisher<SackDisplay.Panel> panel;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        settings.get(CHAT);
        settings.get(PRICE);
        settings.get(MIN_VALUE);
        settings.get(MERGE_SECONDS);
        settings.get(WINDOW_MINUTES);
        settings.get(HUD_ROWS);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        Values values = context.service(Values.class);
        lastNet = context.own(values.publish(LAST_NET));
        lastChange = context.own(values.publish(LAST_CHANGE));
        windowNet = context.own(values.publish(WINDOW_NET));
        sessionNet = context.own(values.publish(SESSION_NET));
        rate = context.own(values.publish(RATE));
        top = context.own(values.publish(TOP));
        panel = context.own(values.publish(PANEL));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            Kept next = id.map(profile -> KEPT.of(values, profile)).orElseGet(Kept::new);
            // The first id after a warp is the same profile again: what came before it still counts.
            if (next != kept) reset();
            kept = next;
            refresh();
        }));
        kept = values.get(SkyblockValues.PROFILE_ID).map(id -> KEPT.of(values, id)).orElseGet(() -> KEPT.of(values));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), SackPatterns.SUMMARY, m -> summary = m));
        context.on(ChatReceived.class, this::receive);
        var state = context.service(SkyblockState.class);
        context.own(context.service(ChatFilter.class).add(context.featureId(), new ChatFilter.Filter() {
            @Override
            public ChatFilter.Decision decide(String line) {
                return SackChanges.decide(line, settings, kept.hoverSeen, state.compiled(SackPatterns.SUMMARY));
            }

            @Override
            public ChatFilter.Decision decide(String line, List<String> hover) {
                return decide(line).hide() && SackMessage.readable(hover)
                        ? ChatFilter.Decision.HIDE : ChatFilter.Decision.KEEP;
            }
        }));
        context.scheduler().every(20, this::refresh);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault()
                .name("Sacks").placement(Placement.below(Id.of("everyday.bits"), 4))
                .content(SackDisplay::content)
                .preview(WINDOW_NET, 2310000.0).preview(RATE, 13860000.0)
                .preview(PANEL, new SackDisplay.Panel(10, List.of(
                        new SackLedger.Item("Enchanted Diamond", 1200, 2290000, true),
                        new SackLedger.Item("Coal", 4000, 20000, true)), false, false))
                .build()));
    }

    static ChatFilter.Decision decide(String line, Settings settings, boolean hoverSeen) {
        return decide(line, settings, hoverSeen, SackPatterns.SUMMARY.compiled());
    }

    private static ChatFilter.Decision decide(String line, Settings settings, boolean hoverSeen, Pattern pattern) {
        if (!hoverSeen || !pattern.matcher(line).matches()) return ChatFilter.Decision.KEEP;
        return switch (settings.get(CHAT)) {
            case "compact", "hide" -> ChatFilter.Decision.HIDE;
            default -> ChatFilter.Decision.KEEP;
        };
    }

    private void reset() {
        if (timer != null) timer.close();
        timer = null;
        pending = null;
        summary = null;
        lastNet.clear();
        lastChange.clear();
        windowNet.clear();
        sessionNet.clear();
        rate.clear();
        top.clear();
        panel.clear();
    }

    private void receive(ChatReceived event) {
        TextMatch match = summary;
        summary = null;
        if (match == null || !match.text().equals(event.text())) return;
        String mode = npc() ? "npc" : "market";
        SackMessage message = SackMessage.parse(match, event.hover(), context.service(Prices.class), settings.get(PRICE));
        kept.hoverSeen |= !message.rows().isEmpty();
        tracker.count("messages", 1);
        tracker.count("added_value", message.addedValue());
        tracker.count("removed_value", message.removedValue());
        tracker.count("net_value", message.netValue());
        if (kept.ledger == null) kept.ledger = new SackLedger(context.service(InstantSource.class));
        kept.ledger.add(message);
        refresh();
        for (var row : message.rows()) {
            triggers.fire(ITEM_CHANGED, Map.of("item_id", row.id(), "item", row.name(), "delta", row.delta(),
                    "value", row.value(), "sacks", row.sacks()));
        }
        if (pending == null) {
            pending = new SackLedger.Batch();
            int seconds = settings.get(MERGE_SECONDS).intValue();
            if (seconds > 0) timer = context.scheduler().after(seconds * 20, () -> finish(seconds, mode));
        }
        pending.add(message);
        if (timer == null) finish(0, mode);
    }

    private void finish(int seconds, String mode) {
        SackLedger.Batch batch = pending;
        pending = null;
        timer = null;
        String items = SackDisplay.changes(batch);
        lastNet.set(batch.net());
        lastChange.set(items);
        triggers.fire(CHANGED, Map.of("added", batch.added, "removed", batch.removed,
                "added_value", batch.addedValue, "removed_value", batch.removedValue,
                "net_value", batch.net(), "items", items, "unpriced", batch.unpriced));
        if (batch.size() == 0 || Math.abs(batch.net()) < settings.get(MIN_VALUE)) return;
        String chat = settings.get(CHAT);
        if (chat.equals("compact") || (chat.equals("value") && batch.priced)) {
            context.service(Alerts.class).chat(SackDisplay.line(batch), SackDisplay.hover(batch, seconds, mode));
        }
    }

    private boolean npc() {
        return settings.get(PRICE).equals("npc") || context.service(Prices.class).valuation() == Valuation.NPC;
    }

    private void refresh() {
        if (kept.ledger == null) return;
        long minutes = settings.get(WINDOW_MINUTES);
        var window = kept.ledger.window(minutes);
        windowNet.set(window.net());
        sessionNet.set(tracker.session("net_value"));
        rate.set(tracker.perHour("net_value"));
        var items = window.top(settings.get(HUD_ROWS).intValue());
        top.set(SackDisplay.top(items));
        panel.set(new SackDisplay.Panel(minutes, items, window.incomplete, npc()));
    }
}
