package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Insert;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import java.time.InstantSource;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedSet;
import java.util.concurrent.atomic.AtomicReference;

@RegisterFeature(id = "everyday.profile_icons")
public final class ProfileIcons implements Feature {
    private static final String PREFIX = "everyday.profile_icons.";
    public static final Setting<Boolean> IRONMAN = Setting.toggle(PREFIX + "ironman", true);
    public static final Setting<Boolean> BINGO = Setting.toggle(PREFIX + "bingo", true);
    public static final Setting<Boolean> STRANDED = Setting.toggle(PREFIX + "stranded", true);
    public static final Setting<Boolean> PUBLIC = Setting.toggle(PREFIX + "public", true).more();
    public static final Setting<Boolean> PARTY = Setting.toggle(PREFIX + "party", true).more();
    public static final Setting<Boolean> GUILD = Setting.toggle(PREFIX + "guild", true).more();
    public static final Setting<Boolean> COOP = Setting.toggle(PREFIX + "coop", true).more();
    public static final Setting<Boolean> PRIVATE = Setting.toggle(PREFIX + "private", true).more();
    public static final Setting<Boolean> HOVER = Setting.toggle(PREFIX + "hover", true);
    public static final Setting<Long> REMEMBER = Setting.wholeNumber(PREFIX + "remember_minutes", 60, 0, 240);

    public static final ValueKey<Long> IRONMAN_COUNT = ValueKey.of("chat.profile_icons_ironman", Long.class);
    public static final ValueKey<Long> BINGO_COUNT = ValueKey.of("chat.profile_icons_bingo", Long.class);
    public static final ValueKey<Long> STRANDED_COUNT = ValueKey.of("chat.profile_icons_stranded", Long.class);
    public static final ValueKey<Long> DECORATED = ValueKey.of("chat.profile_icons_decorated", Long.class);
    public static final Id SEEN = Id.of("chat.profile_mode_seen");

    /** What the player has met since the game started. Every warp starts the feature again. */
    private static final class Met {
        private final ProfileBook book;
        /** Names the trigger has told already, the oldest first. */
        private final SequencedSet<String> seen = new LinkedHashSet<>();
        private long total;
        /** A copy: this outlives the session, whose settings it must not hold on to. */
        private long minutes;

        Met() {
            book = new ProfileBook(() -> minutes);
        }
    }

    private static final int NAMES = 10_000;
    private static final AcrossWarps<AtomicReference<Met>> MET = new AcrossWarps<>(AtomicReference::new);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var time = context.service(InstantSource.class);
        var state = context.service(SkyblockState.class);
        var triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        var ironman = context.own(values.publish(IRONMAN_COUNT));
        var bingo = context.own(values.publish(BINGO_COUNT));
        var stranded = context.own(values.publish(STRANDED_COUNT));
        var decorated = context.own(values.publish(DECORATED));
        var met = MET.of(values).updateAndGet(kept -> kept == null ? new Met() : kept);
        met.minutes = settings.get(REMEMBER);
        context.own(settings.onChange(REMEMBER, minutes -> met.minutes = minutes));
        decorated.set(met.total);
        var book = met.book;

        class Session implements ChatFilter.Filter {
            private TabList last;

            void refresh() {
                var tab = state.tabList();
                if (tab == last) return;
                last = tab;
                book.update(tab.players(), time.millis());
                ironman.set(book.count(ProfileMode.IRONMAN));
                bingo.set(book.count(ProfileMode.BINGO));
                stranded.set(book.count(ProfileMode.STRANDED));
                book.lobby().forEach((name, mode) -> {
                    if (met.seen.add(name.toLowerCase(Locale.ROOT))) {
                        if (met.seen.size() > NAMES) met.seen.removeFirst();
                        triggers.fire(SEEN, Map.of("name", name, "mode", mode.name().toLowerCase(Locale.ROOT)));
                    }
                });
            }

            @Override
            public Decision decide(String line) {
                int colon = line.indexOf(": ");
                if (colon < 0) return Decision.KEEP;
                var match = ProfileIconPatterns.CHANNEL.compiled().matcher(line);
                Setting<Boolean> channel;
                if (match.matches()) {
                    channel = switch (match.group("channel")) {
                        case "Party" -> PARTY;
                        case "Co-op" -> COOP;
                        default -> GUILD;
                    };
                } else {
                    match = ProfileIconPatterns.PRIVATE.compiled().matcher(line);
                    if (match.matches()) channel = PRIVATE;
                    else {
                        match = ProfileIconPatterns.PUBLIC.compiled().matcher(line);
                        if (!match.matches()) return Decision.KEEP;
                        channel = PUBLIC;
                    }
                }
                if (!settings.get(channel)) return Decision.KEEP;
                var mode = book.mode(match.group("name"), time.millis());
                if (mode == null || !settings.get(switch (mode) {
                    case IRONMAN -> IRONMAN;
                    case BINGO -> BINGO;
                    case STRANDED -> STRANDED;
                })) return Decision.KEEP;
                int end = match.end("name");
                for (var existing : ProfileMode.values()) {
                    int at = line.indexOf(existing.icon, end);
                    if (at >= 0 && at < colon) return Decision.KEEP;
                }
                var span = new Span(" " + mode.icon, mode.rgb, false);
                Optional<String> hover = settings.get(HOVER)
                        ? Optional.of(mode.label + " profile · seen in tab") : Optional.empty();
                decorated.set(++met.total);
                return Decision.insert(List.of(new Insert(end, List.of(span), hover)));
            }
        }
        var session = new Session();
        context.scheduler().every(20, session::refresh);
        context.on(TabWidgetChanged.class, event -> session.refresh());
        context.own(context.service(ChatFilter.class).add(context.featureId(), session));
        session.refresh();
    }
}
