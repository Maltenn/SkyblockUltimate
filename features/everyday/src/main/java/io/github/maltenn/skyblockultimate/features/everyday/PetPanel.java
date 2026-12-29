package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

@RegisterFeature(id = "everyday.pet")
public final class PetPanel implements Feature {
    public static final ValueKey<String> NAME = ValueKey.of("pet.name", String.class);
    public static final ValueKey<Long> LEVEL = ValueKey.of("pet.level", Long.class);
    public static final ValueKey<String> RARITY = ValueKey.of("pet.rarity", String.class);
    public static final ValueKey<String> ITEM = ValueKey.of("pet.item", String.class);
    public static final ValueKey<Double> PERCENT = ValueKey.of("pet.xp_percent", Double.class);
    public static final ValueKey<Long> RATE = ValueKey.of("pet.xp_per_hour", Long.class);
    public static final ValueKey<Long> ETA = ValueKey.of("pet.next_level_seconds", Long.class);
    static final ValueKey<Boolean> MAX = ValueKey.of("pet.max", Boolean.class);
    static final Id CAPPED = Id.of("pet.max_level");

    @Override
    public void activate(FeatureContext context) {
        PetReadings.READING.join(context);
        Alerts alerts = context.service(Alerts.class);
        OneVoice voice = OneVoice.of(context);
        Scheduler scheduler = context.scheduler();
        // The pet's tab line and its chat line come a moment apart. Pet leveling profit says what it sells for.
        context.own(context.service(Triggers.class).listen(CAPPED, pet -> scheduler.after(20, () -> {
            if (!voice.told(OneVoice.PET_MAXED, Duration.ofSeconds(30))) {
                alerts.chat(pet.get("name") + " reached max level. Switch pets to keep earning XP.");
            }
        })));
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.pet").hiddenByDefault()
                .name("hud.everyday.pet")
                .placement(Placement.below(Id.of("everyday.coin_tracker"), 4))
                .activity(NAME, LEVEL, PERCENT)
                .rows(2)
                .content(PetPanel::content)
                .preview(NAME, "Rabbit").preview(LEVEL, 75L).preview(RARITY, "LEGENDARY")
                .preview(ITEM, "Green Bandana").preview(PERCENT, 65.2).preview(RATE, 240_000L)
                .preview(ETA, 218L).build()));
    }

    static Element content(ValueReader reader) {
        if (reader.get(NAME).isEmpty()) {
            return Element.EMPTY;
        }
        String title = reader.get(NAME).orElseThrow() + reader.get(LEVEL).map(n -> " " + n).orElse("");
        boolean capped = reader.get(MAX).orElse(false);
        double fraction = reader.get(PERCENT).orElse(-1.0);
        long speed = reader.get(RATE).orElse(0L);
        String next = reader.get(LEVEL).map(n -> "level " + (n + 1)).orElse("next level");
        return Ui.card(Ui.header(title, capped ? Ui.value("Max level") : rarity(reader.get(RARITY).orElse(""))), List.of(
                capped || fraction < 0 ? Element.EMPTY
                        : Ui.row("To " + next, Format.shortNumber(fraction) + "%"),
                capped || fraction < 0 ? Element.EMPTY : Ui.meter((float) (fraction / 100)),
                capped || speed <= 0 ? Element.EMPTY : Ui.row("Pet XP/h", Format.shortNumber(speed)),
                capped ? Element.EMPTY : reader.get(ETA).map(s -> Ui.row("Next level in",
                        SkyblockCalendar.countdown(Duration.ofSeconds(s)))).orElse(Element.EMPTY),
                reader.get(ITEM).filter(s -> !s.isEmpty()).map(s -> Ui.row("Item", s)).orElse(Element.EMPTY)));
    }

    /** "LEGENDARY", as the game writes it, as the word "Legendary" in its rarity's colour. */
    private static Element rarity(String shouted) {
        return Rarity.parse(shouted).<Element>map(rarity -> {
            String token = rarity.name().toLowerCase(Locale.ROOT);
            String word = shouted.charAt(0) + shouted.substring(1).toLowerCase(Locale.ROOT);
            return Ui.flat(new Span(word, ColorRef.token("rarity_" + token), true));
        }).orElse(Element.EMPTY);
    }
}
