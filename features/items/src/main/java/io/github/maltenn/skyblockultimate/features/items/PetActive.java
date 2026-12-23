package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem.PetIdentity;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;

@RegisterFeature(id = "items.pet_active")
public final class PetActive implements Feature {
    private static final ValueKey<String> NAME = ValueKey.of("pet.name", String.class);
    private static final ValueKey<String> TIER = ValueKey.of("pet.rarity", String.class);
    private static final ValueKey<Long> LEVEL = ValueKey.of("pet.level", Long.class);
    private static final Optional<SlotDecoration> BORDER = Optional.of(SlotDecoration.outline(0xFF55FFFF));

    private UUID owned;
    private Menu page;
    private int selected = -1;
    private boolean profileKnown;

    @Override
    public void activate(FeatureContext context) {
        owned = null;
        page = null;
        Values values = context.service(Values.class);
        SlotOverlays overlays = context.service(SlotOverlays.class);
        profileKnown = values.get(SkyblockValues.PROFILE_ID).isPresent();
        context.on(PetReading.class, reading -> {
            // An equip message can also switch between twins with the same published values.
            if (reading.dismissed() || reading.equals(PetReading.identity(reading.name(), reading.level(), false))) {
                owned = null;
                selected = -1;
                if (page != null) overlays.refreshMarks();
            }
        });
        context.on(MenuChanged.class, change -> {
            page = change.menu().filter(m -> m.type().equals("pets")).orElse(null);
            if (page != null) selected = select(page, current(values));
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, next -> {
            // After a warp the id arrives last. An open page is already this profile's.
            boolean switched = profileKnown;
            profileKnown = next.isPresent();
            if (!switched) return;
            owned = null;
            page = null;
            overlays.refreshMarks();
        }));
        for (var key : List.of(NAME, LEVEL, TIER)) {
            context.own(values.observe(key.id(), ignored -> {
                if (key == NAME) owned = null;
                if (page == null) return;
                selected = select(page, current(values));
                overlays.refreshMarks();
            }));
        }
        context.own(overlays.addMenuSlots(context.featureId(), (item, menu) ->
                page == menu && item.slot() == selected ? BORDER : Optional.empty()));
    }

    record Name(String text, long level, String tier) {}

    private static Name current(Values values) {
        return new Name(values.get(NAME).orElse(""), values.get(LEVEL).orElse(0L), values.get(TIER).orElse(""));
    }

    private static Name name(MenuItem item) {
        var label = ExpSharePatterns.PET.compiled().matcher(item.name());
        if (!label.matches()) return null;
        var tier = item.pet().map(PetIdentity::tier).or(() -> MenuItemPatterns.rarity(item.lore()));
        return tier.map(r -> new Name(label.group("name"), Long.parseLong(label.group("level").replace(",", "")),
                r.name())).orElse(null);
    }

    private static boolean despawns(Matcher despawn, MenuItem item) {
        for (String line : item.lore()) {
            if (despawn.reset(line.strip()).matches()) return true;
        }
        return false;
    }

    // Read a coherent page. Two despawn buttons during a slot update are inconclusive.
    int select(Menu menu, Name fallback) {
        MenuItem equipped = null;
        var despawn = MenuItemPatterns.PET_ACTIVE.compiled().matcher("");
        for (var item : menu.items()) {
            Boolean active = item.pet().map(PetIdentity::active).orElse(null);
            if (!(active != null ? active : despawns(despawn, item))) continue;
            if (equipped != null) return -1;
            equipped = item;
        }
        if (equipped != null) {
            // The button names the slot, also when a twin sits beside it and the server sent no uuid.
            owned = equipped.pet().map(PetIdentity::uuid).orElse(null);
            return equipped.slot();
        }
        if (owned == null && (fallback == null || fallback.level() <= 0 || fallback.tier().isBlank())) return -1;
        int match = -1;
        for (var item : menu.items()) {
            if (owned != null ? !owned.equals(item.pet().map(PetIdentity::uuid).orElse(null))
                    : !fallback.equals(name(item))) continue;
            if (Boolean.FALSE.equals(item.pet().map(PetIdentity::active).orElse(null))) {
                owned = null;
                return -1;
            }
            if (match >= 0) return -1;
            match = item.slot();
        }
        return match;
    }
}
