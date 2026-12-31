package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MagmaPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;

@RegisterFeature(id = "combat.magma_boss", islands = {"crimson_isle"})
public final class MagmaBoss implements Feature {
    private static final String ID = "combat.magma_boss";
    public static final Setting<Boolean> RETURN_LINE = Setting.toggle(ID + ".return_line", false);
    public static final ValueKey<String> PHASE = ValueKey.of(ID + "_phase", String.class);
    public static final ValueKey<Long> PERCENT = ValueKey.of(ID + "_percent", Long.class);
    public static final ValueKey<Long> SOAKED = ValueKey.of(ID + "_soaked", Long.class);
    public static final ValueKey<Long> MAGMAS = ValueKey.of(ID + "_magmas", Long.class);
    static final ValueKey<Reading> CARD = ValueKey.of(ID + "_card", Reading.class);

    record Reading(String phase, Integer boss, Integer soaked, Integer magmas, String health) {
        boolean visible() {
            return boss != null && boss > 0 || soaked != null && soaked > 0 || magmas != null
                    || phase.equals("forming") || health != null;
        }

        Element card() {
            var rows = new ArrayList<Element>();
            if (soaked != null && soaked > 0) rows.add(Ui.row("Damage soaked", soaked + "%"));
            if (magmas != null) {
                rows.add(magmas > 0 ? Ui.row("Kill the magmas", magmas + "%") : Ui.line("Kill the magmas"));
            }
            if (phase.equals("forming")) rows.add(Ui.line("Forming"));
            if (health != null) rows.add(Ui.row("Last phase", health + "/10M HP"));
            boolean damaged = boss != null && boss > 0;
            if (rows.isEmpty() && !damaged) return Element.EMPTY;
            String name = CrimsonBoss.MAGMA_BOSS.displayName();
            return Ui.card(damaged ? Ui.header(name, Ui.value(boss + "%")) : Ui.header(name), rows);
        }
    }

    private FeatureContext context;
    private Values values;
    private ValuePublisher<String> phase;
    private ValuePublisher<Long> percent, soaked, magmas;
    private ValuePublisher<Reading> card;
    private Reading current;
    private Subscription pending;
    private boolean participated;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        phase = context.own(values.publish(PHASE));
        percent = context.own(values.publish(PERCENT));
        soaked = context.own(values.publish(SOAKED));
        magmas = context.own(values.publish(MAGMAS));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("combat.area_bosses", 30).hiddenByDefault()
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.TOP_RIGHT, Anchor.BOTTOM_RIGHT, -8, -16, 1f))
                .content(v -> v.get(CARD).map(Reading::card).orElse(Element.EMPTY)).activity(CARD)
                .preview(CARD, new Reading("magmas", 45, null, 20, null)).build()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.AREA, area -> {
            if (area.filter(CrimsonBoss.MAGMA_BOSS.zone()::equals).isEmpty()) reset();
        }));
        context.on(SidebarChanged.class, event -> update(event.sidebar()));
        update(context.service(SkyblockState.class).sidebar());
    }

    private void update(Sidebar sidebar) {
        if (!CrimsonBoss.MAGMA_BOSS.zone().equals(values.get(SkyblockValues.AREA).orElse(null))) return;
        Reading next = read(sidebar);
        // A rewrite may briefly leave just the boss percentage. Bound the grace even if no more packets arrive.
        if (current != null && (next == null || next.phase.equals("boss") && !current.phase.equals("boss"))) {
            if (pending == null) {
                pending = context.scheduler().after(6, () -> {
                    pending = null;
                    apply(read(context.service(SkyblockState.class).sidebar()));
                });
                return;
            }
        }
        cancel();
        apply(next);
    }

    private void cancel() {
        if (pending != null) pending.close();
        pending = null;
    }

    private void reset() {
        cancel();
        apply(null);
    }

    private void apply(Reading next) {
        if (Objects.equals(current, next)) return;
        Reading before = current;
        current = next;
        if (next == null) {
            participated = false;
            phase.clear();
            percent.clear();
            soaked.clear();
            magmas.clear();
            card.clear();
            return;
        }
        publish(percent, next.boss);
        publish(soaked, next.soaked);
        publish(magmas, next.magmas);
        phase.set(next.phase);
        if (next.visible()) card.set(next);
        else card.clear();
        if (before != null && !before.phase.equals(next.phase)) {
            context.service(Triggers.class).fire(PHASE.id(), Map.of("previous", before.phase, "phase", next.phase));
            if (participated && next.visible() && before.phase.equals("forming")
                    && (next.phase.equals("boss") || next.phase.equals("soaked") || next.phase.equals("last"))
                    && context.service(Settings.class).get(RETURN_LINE)) {
                context.service(Alerts.class).asked("Magma Boss is back", 3);
            }
        }
        if (next.visible() && !next.phase.equals("forming")) participated = true;
    }

    private static void publish(ValuePublisher<Long> value, Integer number) {
        if (number == null) value.clear();
        else value.set(number.longValue());
    }

    private static Reading read(Sidebar sidebar) {
        Integer percent = null, soaked = null, magmas = null;
        boolean forming = false;
        String health = null;
        var lines = sidebar.lines();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            var boss = MagmaPatterns.BOSS.compiled().matcher(line);
            if (boss.matches()) percent = Integer.valueOf(boss.group("percent"));
            else if (MagmaPatterns.FORMING.compiled().matcher(line).matches()) forming = true;
            else if (MagmaPatterns.SOAKED.compiled().matcher(line).matches()) soaked = sidebar.barPercent().get(i + 1);
            else if (MagmaPatterns.MAGMAS.compiled().matcher(line).matches()) magmas = sidebar.barPercent().get(i + 1);
            else if (i + 1 < lines.size() && MagmaPatterns.HEALTH.compiled().matcher(line).matches()) {
                var hp = MagmaPatterns.LAST.compiled().matcher(lines.get(i + 1));
                if (hp.matches() && hp.group("hp").chars().anyMatch(c -> c >= '1' && c <= '9')) {
                    health = hp.group("hp");
                }
            }
        }
        if (forming) return new Reading("forming", null, null, null, null);
        if (health != null) return new Reading("last", null, null, null, health);
        if (magmas != null) return new Reading("magmas", percent, null, magmas, null);
        if (soaked != null) return new Reading("soaked", percent, soaked, null, null);
        return percent == null ? null : new Reading("boss", percent, null, null, null);
    }
}
