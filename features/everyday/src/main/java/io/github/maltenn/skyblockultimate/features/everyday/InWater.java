package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.IN_WATER;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;

/** Publishes whether the player stands in water, with a chip for Stranded profiles. */
@RegisterFeature(id = "everyday.in_water")
public final class InWater implements Feature {
    /** Present only in water on a Stranded profile. */
    static final ValueKey<Boolean> CARD = ValueKey.of("everyday.in_water.card", Boolean.class);

    private static final class Profile {
        String mode = "";
    }

    /** The sidebar does not always show the mode, and a warp clears it, so the last one seen is kept. */
    private static final Kept<Profile> PROFILE = new Kept<>(Profile::new);

    private Values values;
    private PlayerPosition position;
    private ValuePublisher<Boolean> water;
    private ValuePublisher<Boolean> card;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        position = context.service(PlayerPosition.class);
        water = context.own(values.publish(IN_WATER));
        card = context.own(values.publish(CARD));
        PROFILE.open(context);
        context.own(values.observe(SkyblockValues.PROFILE_MODE, ignored -> remember()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> remember()));
        remember();
        // Left of the hotbar, clear of the offhand slot.
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.in_water").name("In water")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.HOTBAR),
                        Anchor.BOTTOM_LEFT, Anchor.BOTTOM_RIGHT, -32, -2, 1f))
                .hiddenByDefault().rows(1).activity(CARD).happening(v -> v.get(CARD).isPresent())
                .content(InWater::chip).preview(CARD, true).build()));
        update();
        context.scheduler().every(2, this::update);
    }

    private void remember() {
        var profile = PROFILE.of(values);
        values.get(SkyblockValues.PROFILE_MODE).ifPresent(mode -> profile.mode = mode);
    }

    private void update() {
        boolean now = position.inWater();
        water.set(now);
        if (now && stranded()) card.set(true);
        else card.clear();
    }

    private boolean stranded() {
        var mode = values.get(SkyblockValues.PROFILE_MODE);
        if (mode.isPresent()) return mode.get().equals("Stranded");
        // Until the profile is known again after a warp, the kept mode may belong to another one.
        return values.get(SkyblockValues.PROFILE_ID).isPresent() && PROFILE.of(values).mode.equals("Stranded");
    }

    static Element chip(ValueReader values) {
        return values.get(CARD).isPresent() ? Ui.card(Ui.chip("In water", Tone.ACCENT)) : Element.EMPTY;
    }
}
