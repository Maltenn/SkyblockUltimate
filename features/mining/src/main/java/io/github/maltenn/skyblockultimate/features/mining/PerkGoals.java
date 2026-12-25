package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.mining.HotmCosts.Plan;
import io.github.maltenn.skyblockultimate.features.mining.Powder.Type;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Only the chosen name survives. The tree owns rank and price, the current visit owns the crossing. */
final class PerkGoals implements ModCommands.Command {
    record Goal(String name, int level, long price, boolean rising) {
        String title() {
            return name + " " + level;
        }
    }

    private final FeatureContext context;
    private final Values values;
    private final Tracker tracker;
    private final Map<String, Plan> plans;
    private final Map<Type, ValuePublisher<Goal>> publishers = new EnumMap<>(Type.class);
    private final Map<Type, Long> balances = new EnumMap<>(Type.class);
    private final Map<Type, Subscription> expiry = new EnumMap<>(Type.class);

    PerkGoals(FeatureContext context, Map<String, Plan> plans) {
        this.context = context;
        this.plans = plans;
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        for (Type type : Type.values()) {
            publishers.put(type, context.own(values.publish(type.goal())));
            context.own(values.observe(type.amount(), n -> balance(type, n.orElse(null))));
        }
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> refresh()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "perk", this));
    }

    private static Type currency(Plan plan) {
        if (plan == null || !plan.known() || plan.paid().isEmpty()
                || plan.next() == null || plan.next().amount() <= 0) return null;
        for (Type type : Type.values()) {
            if (plan.next().currency().equals(type.currency())) return type;
        }
        return null;
    }

    // Core changes powder at ranks 4 and 8. Respect an explicit pin in the destination slot.
    private void moveCore() {
        Type next = currency(plans.get(HotmCosts.CORE));
        if (next == null) return;
        for (Type type : Type.values()) {
            if (type == next || tracker.label(type.counter()).filter(HotmCosts.CORE::equals).isEmpty()) continue;
            tracker.removeLabel(type.counter());
            if (tracker.label(next.counter()).isEmpty()) tracker.setLabel(next.counter(), HotmCosts.CORE);
        }
    }

    void refresh() {
        boolean identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        if (identified) moveCore();
        for (Type type : Type.values()) {
            String name = identified ? tracker.label(type.counter()).orElse("") : "";
            Plan plan = plans.get(name);
            if (plan != null && plan.known() && plan.next() == null) {
                tracker.removeLabel(type.counter());
            } else if (currency(plan) == type) {
                Goal old = values.get(type.goal()).orElse(null);
                int level = plan.paid().size() + 1;
                if (old != null && old.name().equals(name) && old.level() == level
                        && old.price() == plan.next().amount()) continue;
                stop(type);
                publishers.get(type).set(new Goal(name, level, plan.next().amount(), false));
                values.get(type.amount()).ifPresent(n -> balances.put(type, n));
                continue;
            }
            stop(type);
            publishers.get(type).clear();
        }
    }

    private void stop(Type type) {
        balances.remove(type);
        Subscription timer = expiry.remove(type);
        if (timer != null) timer.close();
    }

    private void balance(Type type, Long now) {
        Goal goal = values.get(type.goal()).orElse(null);
        if (goal == null) return;
        Long before = balances.get(type);
        stop(type);
        if (now != null) balances.put(type, now);
        boolean gain = now != null && before != null && now > before;
        boolean rising = gain && now < goal.price();
        var publisher = publishers.get(type);
        if (goal.rising() != rising) publisher.set(new Goal(goal.name(), goal.level(), goal.price(), rising));
        if (rising) {
            expiry.put(type, context.scheduler().after(200, () -> {
                expiry.remove(type);
                publisher.set(new Goal(goal.name(), goal.level(), goal.price(), false));
            }));
        } else if (gain && before < goal.price()) {
            context.service(Alerts.class).line("You can afford " + goal.title(), 3);
        }
    }

    @Override
    public String run(String input) {
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return "Your SkyBlock profile is not known yet. Try again in a moment";
        for (Type type : Type.values()) {
            if (input.equalsIgnoreCase("clear " + type.label())) {
                if (tracker.label(type.counter()).isEmpty()) return "No perk is pinned for " + type.label() + " Powder";
                tracker.removeLabel(type.counter());
                refresh();
                return "Unpinned the " + type.label() + " perk";
            }
        }
        for (Plan plan : plans.values()) {
            if (!plan.name().equalsIgnoreCase(input)) continue;
            Type type = currency(plan);
            if (type == null) return plan.known() && plan.next() == null ? plan.name() + " is already maxed"
                    : plan.name() + " cannot be pinned: it is still locked or costs no Powder";
            tracker.setLabel(type.counter(), plan.name());
            refresh();
            Goal goal = values.get(type.goal()).orElseThrow();
            return "Pinned " + goal.title() + " · " + status(values, type, goal);
        }
        if (input.toLowerCase(Locale.ROOT).startsWith("clear")) return "Which one? /sbu perk clear mithril, gemstone or glacite";
        if (plans.isEmpty()) return "Open /hotm once, then pin a perk: /sbu perk mole";
        return input.isBlank() ? "Pin a perk to save Powder for: /sbu perk mole. Unpin it: /sbu perk clear gemstone"
                : "No perk called \"" + input + "\" on the pages of /hotm you opened";
    }

    @Override
    public List<String> suggest(String typed) {
        List<String> choices = new ArrayList<>();
        for (Plan plan : plans.values()) if (currency(plan) != null) choices.add(plan.name());
        for (Type type : Type.values()) {
            if (tracker.label(type.counter()).isPresent()) choices.add("clear " + type.label());
        }
        return choices;
    }

    private static String status(ValueReader values, Type type, Goal goal) {
        return values.get(type.amount()).map(n -> n >= goal.price() ? "Ready"
                : MiningTab.compact(goal.price() - n) + " left")
                .orElseGet(() -> MiningTab.compact(goal.price()) + " " + type.label());
    }

    static void rows(ValueReader values, List<Element> rows, boolean menu) {
        for (Type type : Type.values()) {
            Goal goal = values.get(type.goal()).orElse(null);
            if (goal == null) continue;
            if (menu) {
                rows.add(Ui.row("Pinned · " + goal.title(), status(values, type, goal)));
            } else if (goal.rising()) {
                long left = goal.price() - values.get(type.amount()).orElse(goal.price());
                if (left <= 0) continue;
                long rate = values.get(type.perHour()).orElse(0L);
                long minutes = rate > 0 ? (long) Math.ceil(left * 60.0 / rate) : 0;
                String eta = rate <= 0 ? "" : " · ~" + (minutes < 60 ? minutes + "m" : MiningTab.duration(minutes * 60));
                rows.add(Ui.row(goal.title(), MiningTab.compact(left) + " left" + eta));
            }
        }
    }
}
