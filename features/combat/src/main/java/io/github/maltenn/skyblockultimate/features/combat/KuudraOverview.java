package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RegisterFeature(id = "combat.kuudra_overview", islands = {"kuudras_hollow", "kuudra"})
public final class KuudraOverview implements Feature {
    private static final String PREFIX = "combat.kuudra_overview.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> ROUTE = Setting.toggle(PREFIX + "route", true);
    public static final Setting<Boolean> ALERT_STEP = Setting.toggle(PREFIX + "alert_step", false);
    public static final Setting<Boolean> CLOCKS = Setting.toggle(PREFIX + "clocks", true);
    public static final Setting<String> PODS = Setting.choice(PREFIX + "pods", "any", "any", "left", "middle", "right", "off");
    public static final Setting<Boolean> RECAP = Setting.toggle(PREFIX + "recap", false);

    public static final ValueKey<String> STEP = ValueKey.of("combat.kuudra_step", String.class);
    public static final ValueKey<String> OBJECTIVE = ValueKey.of("combat.kuudra_objective", String.class);
    public static final ValueKey<Long> SECONDS = ValueKey.of("combat.kuudra_step_seconds", Long.class);
    public static final ValueKey<String> TIER_NAME = ValueKey.of("combat.kuudra_tier_name", String.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("combat.kuudra_steps_left", Long.class);
    /** How full the Ballista is on Basic and Hot, from the last chat line about it. */
    public static final ValueKey<Long> FUEL = ValueKey.of("combat.kuudra_fuel_percent", Long.class);
    static final String BRING = "Bring fuel to the Ballista";
    static final ValueKey<String> THEN = ValueKey.of(PREFIX + "then", String.class);
    static final ValueKey<Boolean> VISIBLE = ValueKey.of(PREFIX + "visible", Boolean.class);

    private final KuudraSteps run = new KuudraSteps();
    private KuudraClocks clocks;
    private KuudraRecap recap;
    private ValuePublisher<String> step, objective, name, then;
    private ValuePublisher<Long> seconds, left, fuel;
    private Values values;
    private Settings settings;
    private Triggers triggers;
    private Alerts alerts;
    private InstantSource clock;
    private Scheduler scheduler;
    private Subscription timer;
    private long started;
    /** The Ballista can fire. */
    private boolean loaded;
    private String previous = "";

    @Override
    public void activate(FeatureContext context) {
        KuudraPhase.READING.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        step = context.own(values.publish(STEP));
        objective = context.own(values.publish(OBJECTIVE));
        name = context.own(values.publish(TIER_NAME));
        seconds = context.own(values.publish(SECONDS));
        left = context.own(values.publish(LEFT));
        fuel = context.own(values.publish(FUEL));
        then = context.own(values.publish(THEN));
        var visible = context.own(values.publish(VISIBLE));
        visible.set(settings.get(HUD));
        context.own(settings.onChange(HUD, visible::set));
        context.own(settings.onChange(ROUTE, ignored -> route()));
        clocks = new KuudraClocks(context);
        recap = new KuudraRecap(context);
        run.tier(KuudraPatterns.tier(values));
        for (var key : List.of(KuudraHealth.TIER, SkyblockValues.AREA)) {
            context.own(values.observe(key, ignored -> {
                run.tier(KuudraPatterns.tier(values));
                refresh();
            }));
        }
        context.own(values.observe(KuudraSupplies.PHASE, value -> value.ifPresent(p -> {
            run.phase(p);
            refresh();
        })));
        context.own(values.observe(KuudraPriority.SPOT, ignored -> objective()));
        context.own(values.observe(KuudraSupplies.CARRYING, ignored -> objective()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), KuudraPatterns.ELLE, match -> {
            run.elle(match.group("text"));
            if (run.step().equals("fuel") && KuudraPatterns.FIRE.compiled().matcher(match.group("text")).matches()) loaded = true;
            refresh();
            clocks.elle(match.group("text"));
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.FUEL, match -> {
            if (!run.step().equals("fuel")) return;
            long percent = match.number("percent");
            fuel.set(percent);
            loaded = percent >= 100;
            objective();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.EATEN, match -> {
            String player = match.group("player");
            run.eaten(player);
            refresh();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.POD, match -> {
            run.pod();
            refresh();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.DOWN, match -> {
            run.phase("done");
            refresh();
        }));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.kuudra_overview")
                .name("Kuudra overview").placement(Placement.below(Id.of("combat.kuudra_health"), 4))
                .show(Show.ALWAYS).content(KuudraOverviewCard::content)
                .preview(VISIBLE, true).preview(STEP, "build").preview(TIER_NAME, "Infernal")
                .preview(OBJECTIVE, "Build the ballista").preview(KuudraBuild.PERCENT, 45L)
                .preview(KuudraBuild.ETA, 12L).preview(KuudraBuild.STUN_TARGET, 60L)
                .preview(SECONDS, 9L)
                .preview(KuudraClocks.WHAT, "build").preview(KuudraClocks.SECONDS, 3.4).preview(THEN, "Eaten > Pods > DPS > Lair").build()));
    }

    private void objective() {
        if (run.step().isEmpty()) return;
        objective.set(switch (run.step()) {
            case "pre" -> values.get(KuudraPriority.SPOT).map(CrateSpot::parse)
                    .map(spot -> "Go to " + spot.label).orElse("Get in position");
            case "supplies" -> "Recover supplies";
            case "build" -> "Build the ballista";
            case "fuel" -> loaded ? "Fire the Ballista"
                    : values.get(KuudraSupplies.CARRYING).orElse(false) ? "Load the Ballista" : BRING;
            case "stun" -> "Stun Kuudra";
            case "eaten" -> "Stunner: get eaten";
            case "pods" -> run.inside() + " inside: break the pods";
            case "lair" -> "Finish Kuudra";
            case "done" -> "Done";
            default -> "Shoot Kuudra";
        });
    }

    private void route() {
        if (run.step().isEmpty()) return;
        var remaining = run.remaining();
        left.set((long) remaining.size());
        if (settings.get(ROUTE) && !remaining.isEmpty()) {
            then.set(remaining.stream().map(KuudraOverviewCard::label).collect(Collectors.joining(" > ")));
        } else then.clear();
    }

    private long elapsed() {
        return Math.max(0, clock.millis() - started) / 1000;
    }

    private void refresh() {
        String current = run.step();
        if (current.isEmpty()) return;
        if (!current.equals("fuel")) {
            loaded = false;
            fuel.clear();
        }
        if (run.tier() > 0) name.set(run.name());
        route();
        objective();
        clocks.step(current, run.tier());
        if (previous.equals(current)) return;
        recap.step(current);

        var data = new HashMap<String, Object>();
        data.put("step", current);
        data.put("tier", (long) run.tier());
        data.put("previous", previous);
        data.put("seconds", previous.isEmpty() || previous.equals("done") ? 0L : elapsed());
        previous = current;
        started = clock.millis();
        seconds.set(0L);
        step.set(current);
        if (timer != null) timer.close();
        timer = current.equals("done") ? null : scheduler.every(20, () -> seconds.set(elapsed()));
        if (current.equals("pods")) {
            data.put("player", run.inside());
            boolean self = values.get(KuudraSupplies.SELF).filter(run.inside()::equalsIgnoreCase).isPresent();
            triggers.fire(Id.of("combat.kuudra_eaten"), Map.of("player", run.inside(), "self", self));
        }
        triggers.fire(STEP.id(), Map.copyOf(data));
        if (settings.get(ALERT_STEP)) alerts.urgent(KuudraOverviewCard.label(current), 2);
    }
}
