package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.ChatLayoutPlan.Style;
import java.util.List;

@RegisterFeature(id = "everyday.chat_format", enabledByDefault = false)
public final class ChatFormat implements Feature {
    private static final String KEY = "everyday.chat_format.";
    private static final String SAMPLE = "[302] ♫ [MVP+] Name: hello";
    public static final Setting<String> ORDER = Setting.text(KEY + "order",
            "level, emblem, island, rank, name, badge, guild_rank");
    public static final Setting<Boolean> LEVEL_BRACKETS = Setting.toggle(KEY + "level_brackets", true);
    public static final Setting<String> NAME_COLOUR = Setting.choice(KEY + "name_colour", "hypixel",
            "hypixel", "level", "white", "gray");
    public static final Setting<Boolean> KEEP_YOUTUBE = Setting.toggle(KEY + "keep_youtube", true);
    public static final Setting<Boolean> PUBLIC = Setting.toggle(KEY + "public", true);
    public static final Setting<Boolean> PARTY = Setting.toggle(KEY + "party", true);
    public static final Setting<Boolean> GUILD = Setting.toggle(KEY + "guild", true);
    public static final Setting<Boolean> COOP = Setting.toggle(KEY + "coop", true);
    public static final Setting<Boolean> PRIVATE = Setting.toggle(KEY + "private", true);
    public static final Setting<String> PREFIX = Setting.choice(KEY + "prefix", "full", "full", "short", "hidden");
    public static final Setting<Boolean> PREVIEW = Setting.toggle(KEY + "preview", true);
    public static final ValueKey<String> FORMAT_PREVIEW = ValueKey.of("chat.format_preview", String.class);
    public static final ValueKey<Long> CHANGED = ValueKey.of("chat.format_changed", Long.class);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var values = context.service(Values.class);
        var alerts = context.service(Alerts.class);
        var preview = context.own(values.publish(FORMAT_PREVIEW));
        var changed = context.own(values.publish(CHANGED));
        changed.set(0L);

        class Session implements ChatFilter.Filter {
            private String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
            private Style style;
            private boolean identity;
            private boolean all, party, guild, coop, direct;
            private long total;
            private Subscription pending;

            void refresh(boolean announce) {
                style = new Style(ChatLayoutPlan.order(settings.get(ORDER)), settings.get(LEVEL_BRACKETS),
                        settings.get(PREFIX), settings.get(NAME_COLOUR), settings.get(KEEP_YOUTUBE));
                identity = style.identity();
                all = settings.get(PUBLIC);
                party = settings.get(PARTY);
                guild = settings.get(GUILD);
                coop = settings.get(COOP);
                direct = settings.get(PRIVATE);
                if (pending != null) pending.close();
                var sample = layout(SAMPLE);
                String plain;
                if (sample.keeps()) {
                    preview.clear();
                    plain = SAMPLE;
                } else {
                    var text = new StringBuilder();
                    for (var range : sample.layout()) {
                        text.append(range.before()).append(SAMPLE, range.start(), range.end());
                    }
                    plain = text.toString();
                    preview.set(plain);
                }
                if (announce && settings.get(PREVIEW)) {
                    pending = context.scheduler().after(20, () -> alerts.chat("Chat format: " + plain, "Sample line, not sent"));
                }
            }

            Decision layout(String line) {
                if (identity) return Decision.KEEP;
                var parts = ChatParts.split(line, island).orElse(null);
                if (parts == null) return Decision.KEEP;
                boolean enabled = switch (parts.channel()) {
                    case "public" -> all;
                    case "Party" -> party;
                    case "Guild", "Officer" -> guild;
                    case "Co-op" -> coop;
                    case "private" -> direct;
                    default -> false;
                };
                if (!enabled) return Decision.KEEP;
                return ChatLayoutPlan.plan(parts, style).map(Decision::layout).orElse(Decision.KEEP);
            }

            @Override
            public Decision decide(String line) {
                Decision decision = layout(line);
                if (decision.decorates()) changed.set(++total);
                return decision;
            }
        }

        var session = new Session();
        session.refresh(false);
        for (Setting<?> setting : List.of(ORDER, LEVEL_BRACKETS, NAME_COLOUR, KEEP_YOUTUBE,
                PUBLIC, PARTY, GUILD, COOP, PRIVATE, PREFIX, PREVIEW)) {
            context.own(settings.onChange(setting, ignored -> session.refresh(true)));
        }
        context.own(values.observe(SkyblockValues.ISLAND, mode -> session.island = Islands.id(mode.orElse(""))));
        context.own(context.service(ChatFilter.class).add(context.featureId(), session));
    }
}
