package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.ChannelState.Channel;
import java.time.Duration;
import java.time.InstantSource;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "everyday.chat_channel")
public final class ChatChannelTracker implements Feature {
    public static final Setting<String> SHOW = Setting.choice("everyday.chat_channel.show", "typing",
            "typing", "not_all", "always");
    public static final Setting<Boolean> WARN = Setting.toggle("everyday.chat_channel.warn_officer", true);
    public static final Setting<Boolean> TITLE = Setting.toggle("everyday.chat_channel.title_on_risky", false);
    public static final ValueKey<String> CURRENT = ValueKey.of("chat_channel.current", String.class);
    public static final ValueKey<String> LABEL = ValueKey.of("chat_channel.label", String.class);
    public static final ValueKey<Boolean> CONFIRMED = ValueKey.of("chat_channel.confirmed", Boolean.class);
    public static final ValueKey<String> PARTNER = ValueKey.of("chat_channel.private_with", String.class);
    public static final ValueKey<Long> SECONDS = ValueKey.of("chat_channel.private_seconds_left", Long.class);
    public static final ValueKey<Long> SIZE = ValueKey.of("chat_channel.party_size", Long.class);
    public static final ValueKey<Boolean> RISKY = ValueKey.of("chat_channel.risky", Boolean.class);
    private static final ValueKey<String> MODE = ValueKey.of("chat_channel.show", String.class);
    private static final Id CHANGED = Id.of("chat_channel.changed");
    private static final Id EXPIRING = Id.of("chat_channel.private_expiring");

    private ChannelState state;
    private Settings settings;
    private Tracker tracker;
    private Triggers triggers;
    private Alerts alerts;
    private ValuePublisher<String> current;
    private ValuePublisher<String> label;
    private ValuePublisher<Boolean> confirmed;
    private ValuePublisher<String> partner;
    private ValuePublisher<Long> seconds;
    private ValuePublisher<Long> size;
    private ValuePublisher<Boolean> risky;
    private boolean warned;
    private boolean awaitingProfile;

    @Override
    public void activate(FeatureContext context) {
        state = new ChannelState(context.service(InstantSource.class));
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("chat_channel"));
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        Values values = context.service(Values.class);
        current = context.own(values.publish(CURRENT));
        label = context.own(values.publish(LABEL));
        confirmed = context.own(values.publish(CONFIRMED));
        partner = context.own(values.publish(PARTNER));
        seconds = context.own(values.publish(SECONDS));
        size = context.own(values.publish(SIZE));
        risky = context.own(values.publish(RISKY));
        var mode = context.own(values.publish(MODE));
        mode.set(settings.get(SHOW));
        context.own(settings.onChange(SHOW, mode::set));
        context.own(settings.onChange(WARN, enabled -> publish()));

        SkyblockState skyblock = context.service(SkyblockState.class);
        readParty(skyblock.tabList().widget("Party"));
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equalsIgnoreCase("Party")) {
                readParty(event.widget());
                publish();
            }
        });
        restore();
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) {
                // The store still points at the previous profile until the next id arrives.
                awaitingProfile = true;
                change("remembered", () -> state.restore(""));
            }
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(key -> {
            awaitingProfile = false;
            restore();
        })));
        listen(context);
        context.scheduler().every(20, () -> {
            if (state.channel == Channel.PRIVATE) publish();
        });
        context.own(context.service(Hud.class).add(widget()));
    }

    private void readParty(Optional<TabWidget> widget) {
        state.partySize = widget.map(tab -> ChatChannelPatterns.SIZE.compiled().matcher(tab.header()))
                .filter(m -> m.matches()).map(m -> Long.valueOf(m.group("count"))).orElse(null);
        if (state.partySize == null) size.clear();
        else size.set(state.partySize);
    }

    private void restore() {
        change("remembered", () -> state.restore(tracker.label("last").orElse("")));
    }

    private void listen(FeatureContext context) {
        ChatPatterns chat = context.service(ChatPatterns.class);
        Id owner = context.featureId();
        context.own(chat.on(owner, ChatChannelPatterns.SWITCHED,
                m -> change("switched", () -> state.switchTo(m.group("channel")))));
        context.own(chat.on(owner, ChatChannelPatterns.MOVED, m ->
                change(m.group("expired") == null ? "moved_all" : "expired", () -> state.switchTo("ALL"))));
        context.own(chat.on(owner, ChatChannelPatterns.OPEN,
                m -> change("private", () -> state.open(m.group("player")))));
        context.own(chat.on(owner, ChatChannelPatterns.ALREADY, m -> {
            state.confirmed = true;
            publish();
        }));
        context.own(chat.on(owner, ChatChannelPatterns.DM, m -> {
            if (state.message(m.group("player"))) publish();
        }));
        context.own(chat.on(owner, ChatChannelPatterns.GONE, m -> partyGone(true)));
        context.own(chat.on(owner, ChatChannelPatterns.JOINED, m -> partyGone(false)));
    }

    private void partyGone(boolean gone) {
        if (state.channel != Channel.PARTY) return;
        state.partyGone = gone;
        publish();
    }

    private void change(String reason, Runnable update) {
        Channel previous = state.channel;
        String before = state.label;
        update.run();
        boolean changed = previous != state.channel || !before.equalsIgnoreCase(state.label);
        if (changed) warned = false;
        if (!reason.equals("remembered") && !awaitingProfile) tracker.setLabel("last", state.channel.id());
        publish();
        if (changed) triggers.fire(CHANGED, Map.of("channel", state.channel.id(),
                "previous", previous.id(), "reason", reason));
    }

    private void publish() {
        long left = state.secondsLeft();
        boolean danger = state.risky(left, settings.get(WARN));
        current.set(state.channel.id());
        label.set(state.label);
        confirmed.set(state.confirmed);
        partner.set(state.privatePartner);
        if (state.channel == Channel.PRIVATE) seconds.set(left);
        else seconds.clear();
        risky.set(danger);
        if (state.notifyExpiring(left)) {
            triggers.fire(EXPIRING, Map.of("player", state.privatePartner, "seconds", left));
        }
        if (danger && !warned && settings.get(TITLE)) alerts.notice("minecraft:writable_book", warning(left), 2);
        warned = danger;
    }

    private String warning(long left) {
        if (state.channel == Channel.UNKNOWN) return "Chat channel unknown";
        if (!state.confirmed) return "Check chat channel · " + state.label + "?";
        return switch (state.channel) {
            case PARTY -> "Party is gone: you are typing in Party";
            case PRIVATE -> state.label + (left == 0 ? " expired" : " expires in " + left + "s");
            default -> "You are typing in " + state.label;
        };
    }

    static HudWidget widget() {
        return HudWidget.builder("everyday.chat_channel").hiddenByDefault().name("Chat channel")
                .placement(Placement.screen(Anchor.BOTTOM_LEFT, 4, -40)).rows(1).show(Show.WHEN_ACTIVE)
                .activity(CURRENT, LABEL, RISKY).content(ChatChannelTracker::content)
                .happening(v -> switch (v.get(MODE).orElse("typing")) {
                    case "always" -> true;
                    case "not_all" -> !v.get(CURRENT).orElse("unknown").equals("all")
                            || v.get(HudWidget.CHAT_OPEN).orElse(false);
                    default -> v.get(HudWidget.CHAT_OPEN).orElse(false);
                })
                .preview(CURRENT, "private").preview(LABEL, "DM Alex").preview(CONFIRMED, true)
                .preview(PARTNER, "Alex").preview(SECONDS, 192L).preview(SIZE, 3L).preview(RISKY, false)
                .preview(MODE, "typing").preview(HudWidget.CHAT_OPEN, true).build();
    }

    private static Element content(ValueReader v) {
        String channel = v.get(CURRENT).orElse("unknown");
        if (channel.equals("unknown")) {
            return v.get(MODE).orElse("typing").equals("always")
                    ? Ui.card(Ui.hint("Chat channel unknown")) : Element.EMPTY;
        }
        String text = v.get(LABEL).orElse("");
        boolean danger = v.get(RISKY).orElse(false);
        Tone tone = switch (channel) {
            case "party" -> Tone.ACCENT;
            case "guild" -> Tone.SUCCESS;
            case "coop", "private" -> Tone.INFO;
            default -> Tone.NEUTRAL;
        };
        if (!v.get(CONFIRMED).orElse(false)) {
            text += "?";
            tone = Tone.NEUTRAL;
        } else {
            if (danger) tone = Tone.WARNING;
            if (channel.equals("party") && danger) text += " · no party";
            if (channel.equals("private")) {
                long left = v.get(SECONDS).orElse(0L);
                text += left == 0 ? " · expired" : " · " + SkyblockCalendar.countdown(Duration.ofSeconds(left)) + " left";
            }
        }
        Element row = Ui.row("Chat", text, tone);
        if (channel.equals("all")) return Ui.card(row);
        String detail = channel.equals("party") && !danger
                ? v.get(SIZE).map(n -> "Party of " + n).orElse("/chat a to leave") : "/chat a to leave";
        return Ui.card(row, Ui.hint(detail));
    }
}
