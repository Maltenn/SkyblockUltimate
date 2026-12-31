package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Pickaxe ability cooldown (roadmap area 7, feature 4): which ability you use and the seconds until
 * it is back, with a short alert when it is. Read from the {@code Pickaxe Ability} tab widget when
 * it is shown and from the "used" and "available" chat lines otherwise. The cooldown is learned
 * from your own last full cycle, so fuel tanks and pets are already in it, and kept without a Sky
 * Mall day's cut. Until then the wiki's base cooldown is used.
 *
 * <p>Publishes {@code mining.ability} and {@code mining.ability_left} (seconds, 0 when ready).
 * The cooldown widget still needs a recording.
 */
@RegisterFeature(id = "mining.ability", islands = {MiningTab.DWARVEN_MINES, MiningTab.CRYSTAL_HOLLOWS,
        MiningTab.MINESHAFT})
public final class PickaxeAbility implements Feature {
    public static final ValueKey<String> ABILITY = ValueKey.of("mining.ability", String.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("mining.ability_left", Long.class);
    public static final Setting<Boolean> READY_ALERT = Setting.toggle("mining.ability.ready_alert", false);
    /** Learned cooldowns, {@code name=seconds} joined by {@code ;}. Not shown in settings. */
    static final Setting<String> LEARNED = Setting.text("mining.ability.learned", "");

    /** Base cooldowns from the wiki (the lowest tier's), in seconds. */
    static final Map<String, Long> BASE = Map.of("Mining Speed Boost", 120L, "Pickobulus", 60L,
            "Tunnel Vision", 120L, "Maniac Miner", 120L, "Gemstone Infusion", 120L, "Sheer Force", 120L);
    private static final String NAMES = "Mining Speed Boost|Pickobulus|Tunnel Vision|Maniac Miner|Gemstone Infusion"
            + "|Sheer Force|Anomalous Desire|Vein Seeker|Hazardous Miner";

    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern USED = TextPattern.anchored("chat.mining.ability_used", "Pickaxe Ability!",
            "You used your (?<ability>" + NAMES + ") Pickaxe Ability!",
            "You used your Pickobulus Pickaxe Ability!", "You used your Mining Speed Boost Pickaxe Ability!");
    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern READY = TextPattern.anchored("chat.mining.ability_ready", "is now available!",
            "(?<ability>" + NAMES + ") is now available!", "Mining Speed Boost is now available!", "Pickobulus is now available!");

    /** Source: SkyHanni ChatFilter.kt; OBSERVED */
    static final TextPattern EXPIRED = TextPattern.anchored("chat.mining.ability_expired", "has expired!",
            "Your (?<ability>" + NAMES + ") has expired!", "Your Mining Speed Boost has expired!");

    private String ability;
    private long usedAt = -1;
    private long readyAt = -1;
    /** Chat and the tab list both say "ready", in either order and a few seconds apart. */
    private static final long SAME_READY = 10;
    private long announcedAt = -SAME_READY;
    /** What Sky Mall left of the cooldown when the ability was used. */
    private double share = 1;
    private final Map<String, Long> learned = new LinkedHashMap<>();

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        InstantSource clock = context.service(InstantSource.class);
        ChatPatterns chat = context.service(ChatPatterns.class);
        ValuePublisher<String> name = context.own(values.publish(ABILITY));
        ValuePublisher<Long> left = context.own(values.publish(LEFT));
        learned.clear();
        learned.putAll(decode(settings.get(LEARNED)));
        ability = null;
        usedAt = -1;
        readyAt = -1;
        announcedAt = -SAME_READY;
        context.own(context.service(Hud.class).add(HudWidget.builder("mining.ability").name("hud.mining.ability")
                .placement(Placement.screen(Anchor.TOP_RIGHT, -8, 8)).rows(1)
                .show(Show.WHEN_ACTIVE)
                // From the use to "Ready": a warp alone brings no card.
                .activity(LEFT).happening(r -> r.get(LEFT).orElse(0L) > 0)
                .content(PickaxeAbility::card)
                .preview(ABILITY, "Pickobulus").preview(LEFT, 33L).build()));

        Runnable publish = () -> {
            if (ability == null) {
                values.get(Hotm.ABILITY).ifPresentOrElse(name::set, name::clear);
                return;
            }
            name.set(ability);
            left.set(Math.max(0, readyAt - clock.instant().getEpochSecond()));
        };
        Runnable ready = () -> {
            long now = clock.instant().getEpochSecond();
            if (now - announcedAt < SAME_READY) return;
            announcedAt = now;
            if (settings.get(READY_ALERT)) {
                alerts.asked(ability + " ready", 2);
            }
        };
        context.own(chat.on(context.featureId(), USED, m -> {
            ability = m.group("ability");
            usedAt = clock.instant().getEpochSecond();
            announcedAt = -SAME_READY;
            share = skyMall(values);
            readyAt = usedAt + Math.round(cooldown(ability) * share);
            publish.run();
        }));
        context.own(chat.on(context.featureId(), READY, m -> {
            long now = clock.instant().getEpochSecond();
            ability = m.group("ability");
            if (usedAt > 0 && now - usedAt >= 10 && now - usedAt <= 600) {
                learned.put(ability, Math.round((now - usedAt) / share));
                settings.set(LEARNED, encode(learned));
            }
            readyAt = now;
            usedAt = -1;
            ready.run();
            publish.run();
        }));
        MiningTab.watch(context, "Pickaxe Ability", widget -> widget.flatMap(PickaxeAbility::fromWidget).ifPresent(r -> {
            long now = clock.instant().getEpochSecond();
            boolean wasCooling = ability != null && readyAt > now;
            ability = r.name();
            readyAt = now + r.secondsLeft();
            if (wasCooling && r.secondsLeft() == 0) {
                ready.run();
            }
            publish.run();
        }));
        context.own(values.observe(Hotm.ABILITY, ignored -> publish.run()));
        publish.run();
        context.scheduler().every(10, publish);
    }

    /** The ability and its time, small in the corner. */
    static Element card(ValueReader values) {
        var left = values.get(LEFT);
        String name = values.get(ABILITY).orElse("");
        if (name.isEmpty() || left.isEmpty()) return Element.EMPTY;
        return Ui.card(Element.EMPTY, Ui.row(name, left.get() > 0 ? "in " + MiningTab.duration(left.get()) : "Ready",
                left.get() > 0 ? Tone.NEUTRAL : Tone.SUCCESS));
    }

    /** Sky Mall shortens the cooldown for one day only, so the learned time is kept without it. */
    private static double skyMall(Values values) {
        if (!values.get(SkyMall.BUFF).orElse("").equals(SkyMallBuff.Kind.COOLDOWN.key())
                || !values.get(SkyMall.STATE).orElse("").equals("active")) return 1;
        var cut = MiningPatterns.COOLDOWN_CUT.compiled().matcher(values.get(SkyMall.LABEL).orElse(""));
        int percent = cut.find() ? Integer.parseInt(cut.group("percent")) : 20;
        return percent > 0 && percent < 90 ? 1 - percent / 100.0 : 1;
    }

    /** What the widget says: the ability and seconds left (0 when available). */
    record Reading(String name, long secondsLeft) {
    }

    static Optional<Reading> fromWidget(TabWidget widget) {
        for (String raw : widget.lines()) {
            String line = raw.strip();
            var match = MiningPatterns.ABILITY.compiled().matcher(line);
            if (!match.matches()) continue;
            String name = match.group("name").strip();
            String state = match.group("state").strip();
            if (state.equalsIgnoreCase("Available") || state.equalsIgnoreCase("Ready")) {
                return Optional.of(new Reading(name, 0));
            }
            var seconds = MiningTab.seconds(state);
            if (seconds.isPresent()) {
                return Optional.of(new Reading(name, seconds.getAsLong()));
            }
        }
        String value = widget.headerValue();
        return value.isEmpty() ? Optional.empty() : Optional.of(new Reading(value, 0));
    }

    long cooldown(String name) {
        return learned.getOrDefault(name, BASE.getOrDefault(name, 120L));
    }

    static String encode(Map<String, Long> learned) {
        StringBuilder out = new StringBuilder();
        learned.forEach((k, v) -> out.append(out.isEmpty() ? "" : ";").append(k).append('=').append(v));
        return out.toString();
    }

    static Map<String, Long> decode(String saved) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (String part : saved.split(";")) {
            int eq = part.indexOf('=');
            if (eq > 0) {
                try {
                    out.put(part.substring(0, eq), Long.parseLong(part.substring(eq + 1)));
                } catch (NumberFormatException ignored) {
                    // a damaged entry: forget it
                }
            }
        }
        return out;
    }
}
