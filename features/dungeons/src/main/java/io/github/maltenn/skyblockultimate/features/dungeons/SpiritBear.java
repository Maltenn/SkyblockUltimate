package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;

/** The countdown to the bear. {@link BearReading} watches the lamps, also for the boss phases while this is off. */
@RegisterFeature(id = "dungeons.spirit_bear", islands = {"dungeon"})
public final class SpiritBear implements Feature {
    private static final String ID = "dungeons.spirit_bear";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> ALERT = Setting.toggle(ID + ".alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    public static final Setting<Long> SPAWN_TICKS = Setting.wholeNumber(ID + ".spawn_ticks", 68, 20, 200);
    public static final ValueKey<String> STATE = ValueKey.of("dungeon.bear_state", String.class);
    public static final ValueKey<Long> KILLS = ValueKey.of("dungeon.bear_kills", Long.class);
    public static final ValueKey<Long> NEEDED = ValueKey.of("dungeon.bear_needed", Long.class);
    public static final ValueKey<Double> SECONDS = ValueKey.of("dungeon.bear_seconds", Double.class);
    /** Animals still to kill, only while every lamp of this round is known. */
    static final ValueKey<Long> REST = ValueKey.of("dungeons.bear_rest", Long.class);
    static final ValueKey<String> CARD = ValueKey.of("dungeon.bear_card", String.class);

    @Override
    public void activate(FeatureContext context) {
        BearReading.READING.join(context);
        var settings = context.service(Settings.class);
        var alerts = context.service(Alerts.class);
        var values = context.service(Values.class);
        var card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Spirit Bear")
                .takesTurns("dungeons.score", 90).show(Show.ALWAYS)
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 270))
                .content(v -> DungeonCard.alone(v, SpiritBear::part)).preview(CARD, "14/25 kills").build()));
        Runnable draw = () -> values.get(BearReading.TEXT).filter(_ -> settings.get(HUD)).ifPresentOrElse(card::set, card::clear);
        context.own(settings.onChange(HUD, _ -> draw.run()));
        context.own(values.observe(BearReading.TEXT, _ -> draw.run()));
        draw.run();
        context.own(values.observe(BearReading.CALLED, called -> called.ifPresent(_ -> {
            if (settings.get(ALERT)) alerts.urgent("Spirit Bear in " + BearReading.duration(settings.get(SPAWN_TICKS) / 20.0), 3);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        })));
    }

    static Element part(ValueReader reader) {
        return reader.get(CARD).map(text -> Ui.card(Ui.row("Spirit Bear", text))).orElse(Element.EMPTY);
    }
}
