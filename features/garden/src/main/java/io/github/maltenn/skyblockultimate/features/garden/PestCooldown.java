package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import java.time.InstantSource;
import java.util.Map;
import java.util.Optional;

/**
 * Counts the pest cooldown down between tab list updates and warns once per spawn, shortly before pests
 * can come, so there is time to put on pest gear. Only while the player breaks crops.
 */
@RegisterFeature(id = "garden.pest_cooldown", islands = {"garden"}, ownOnly = true)
public final class PestCooldown implements Feature {
    public static final Setting<Boolean> ALERT = Setting.toggle("garden.pest_cooldown.alert", false);
    public static final Setting<Long> LEAD = Setting.wholeNumber("garden.pest_cooldown.lead_seconds", 10, 0, 60);
    public static final Setting<Long> REPEAT = Setting.wholeNumber("garden.pest_cooldown.repeat_seconds", 0, 0, 60).more().onlyIf(ALERT);
    public static final ValueKey<Long> READY_IN = ValueKey.of("garden.pest_ready_in", Long.class);
    private static final Id SOON = Id.of("garden.pest_ready_soon");
    private static final long FARMING = 10_000;
    private static final Kept<PestClock> KEPT = new Kept<>(PestClock::new);

    private Values values;
    private PestClock pests;
    private long alive;
    private long farmUntil;

    @Override
    public void activate(FeatureContext ctx) {
        values = ctx.service(Values.class);
        var settings = ctx.service(Settings.class);
        var alerts = ctx.service(Alerts.class);
        var triggers = ctx.service(Triggers.class);
        var clock = ctx.service(InstantSource.class);
        var left = ctx.own(values.publish(READY_IN));
        alive = -1;
        farmUntil = 0;
        pests = KEPT.open(ctx);
        pests.unknown();
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> pests = KEPT.of(values)));
        boolean[] first = {true};
        GardenTab.watch(ctx, "Pests", widget -> {
            if (widget.isEmpty()) {
                pests.unknown();
                return;
            }
            long now = clock.millis();
            read(widget.get(), now);
            if (first[0]) pests.arrived(now);
            first[0] = false;
        });
        // Looking at the sets is the answer to the warning, and so is a pest.
        ctx.on(MenuChanged.class, event -> {
            if (event.opened() && event.menu().get().type().equals("wardrobe")) pests.answered();
        });
        ctx.on(BlockBroken.class, event -> {
            if (CropBlocks.crop(event.block()).isPresent()) farmUntil = clock.millis() + FARMING;
        });
        ctx.scheduler().every(10, () -> {
            long now = clock.millis();
            pests.left(now).ifPresentOrElse(left::set, left::clear);
            if (now >= farmUntil) return;
            pests.warn(settings.get(LEAD), now).ifPresent(seconds -> {
                triggers.fire(SOON, Map.of("seconds", seconds));
                if (!settings.get(ALERT)) return;
                alerts.notice("minecraft:" + GardenHud.PEST_ICON,
                        seconds == 0 ? "Pests can spawn" : "Pests can spawn in " + seconds + "s", 3);
                alerts.sound(Alerts.Sound.BELL);
            });
            if (!settings.get(ALERT)) return;
            pests.repeat(settings.get(REPEAT), now).ifPresent(seconds -> {
                alerts.line(seconds == 0 ? "Pests can spawn" : "Pests can spawn in " + seconds + "s", 2);
                alerts.sound(Alerts.Sound.BELL);
            });
        });
    }

    private void read(TabWidget widget, long now) {
        Optional<Long> count = widget.value("Alive").map(GardenTab::number).filter(n -> n.isPresent())
                .map(n -> n.getAsLong());
        if (count.isPresent()) {
            if (alive >= 0 && count.get() > alive) pests.spawned();
            alive = count.get();
        }
        widget.value("Cooldown").ifPresentOrElse(text -> pests.read(text, now), pests::unknown);
    }
}
