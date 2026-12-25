package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem.PetIdentity;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Pet items that do nothing for the pet that holds them, in the Pets menu. */
@RegisterFeature(id = "items.pet_item_fit")
public final class PetItemFit implements Feature {
    private static final String ID = "items.pet_item_fit";
    public static final Setting<Boolean> MARKS = Setting.toggle(ID + ".marks", true);
    public static final Setting<Boolean> EVERY = Setting.toggle(ID + ".every", false).onlyIf(MARKS);
    public static final Setting<Boolean> MISSING = Setting.toggle(ID + ".missing", true);

    private static final Optional<SlotDecoration> MARK = Optional.of(SlotDecoration.corner("!", TooltipLine.YELLOW));
    /** The skills with a growth boost of their own. */
    private static final Set<String> BOOSTED = Set.of("Combat", "Farming", "Fishing", "Foraging", "Mining");

    /**
     * What is wrong with one pet's item.
     *
     * @param after the lore line the note goes under
     * @param useless whether the item can do nothing at all for this pet
     * @param used whether the pet is out or a favourite
     */
    record Fit(int after, String text, boolean useless, boolean used) {}

    private Menu page;
    private Map<Integer, Fit> fits = Map.of();
    private Map<Integer, List<MenuLine>> notes = Map.of();
    private Settings settings;
    private Values values;
    private SlotOverlays overlays;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        overlays = context.service(SlotOverlays.class);
        read(null);
        context.on(MenuChanged.class, change ->
                read(change.menu().filter(menu -> menu.type().equals("pets")).orElse(null)));
        context.own(values.observe(ExpShare.EARNING, ignored -> again()));
        for (var setting : List.of(MARKS, EVERY, MISSING)) {
            context.own(settings.onChange(setting, ignored -> again()));
        }
        context.own(overlays.addMenuSlots(context.featureId(), (item, menu) -> {
            Fit fit = page == menu ? fits.get(item.slot()) : null;
            return fit != null && fit.useless() && settings.get(MARKS) && (fit.used() || settings.get(EVERY))
                    ? MARK : Optional.empty();
        }));
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), (menu, item) ->
                page == menu ? notes.getOrDefault(item.slot(), List.of()) : List.of()));
    }

    private void again() {
        if (page == null) return;
        read(page);
        overlays.refreshMarks();
    }

    private void read(Menu menu) {
        page = menu;
        fits = Map.of();
        notes = Map.of();
        if (menu == null) return;
        var sharing = values.get(ExpShare.EARNING);
        var found = new HashMap<Integer, Fit>();
        var lines = new HashMap<Integer, List<MenuLine>>();
        for (MenuItem item : menu.items()) {
            fit(item, sharing, settings.get(MISSING)).ifPresent(fit -> {
                found.put(item.slot(), fit);
                lines.put(item.slot(), List.of(new MenuLine(fit.after(),
                        new TooltipLine(fit.text(), fit.useless() ? TooltipLine.YELLOW : TooltipLine.GRAY))));
            });
        }
        fits = found;
        notes = lines;
    }

    /** @param sharing how many pets earn shared XP, empty while Exp Sharing was never read */
    static Optional<Fit> fit(MenuItem item, Optional<Long> sharing, boolean missing) {
        if (!item.name().contains("[Lvl ")) return Optional.empty();
        var lore = item.lore();
        String held = "";
        String skill = "";
        int heldAt = -1;
        boolean max = false;
        Boolean flag = item.pet().map(PetIdentity::active).orElse(null);
        boolean out = Boolean.TRUE.equals(flag);
        for (int i = 0; i < lore.size(); i++) {
            String line = lore.get(i).strip();
            if (line.isEmpty()) continue;
            var match = ExpSharePatterns.HELD.compiled().matcher(line);
            if (heldAt < 0 && match.matches()) {
                held = match.group("item");
                heldAt = i;
                continue;
            }
            match = ExpSharePatterns.SKILL.compiled().matcher(line);
            if (skill.isEmpty() && match.matches()) skill = match.group("skill");
            max |= matches(ItemDetailPatterns.PET_MAX, line);
            if (flag == null) out |= matches(MenuItemPatterns.PET_ACTIVE, line);
        }
        boolean used = out || matches(PetItemPatterns.FAVORITE, item.name().strip());
        if (heldAt < 0) {
            // Only the pet that is out: a page of stored pets without items is no reason to speak.
            return missing && out && !max && BOOSTED.contains(skill)
                    ? Optional.of(new Fit(lore.size() - 1, "No pet item. A " + skill + " Growth Boost adds XP", false, true))
                    : Optional.empty();
        }
        if (!max) return Optional.empty();
        int end = heldAt;
        while (end + 1 < lore.size() && !lore.get(end + 1).isBlank()) end++;
        if (matches(ExpSharePatterns.SHARE, held)) {
            return Optional.of(new Fit(end, "Does nothing at max level", true, used));
        }
        if (!matches(PetItemPatterns.GROWTH, held)) return Optional.empty();
        // Shared XP is a part of what the active pet earns, boost included (SkyHanni PetXpEstimateApi.kt), so a
        // maxed pet's boost still helps while another pet shares.
        if (sharing.isEmpty()) {
            return Optional.of(new Fit(end, "At max level this only helps Exp Share", false, used));
        }
        return sharing.get() > 0 ? Optional.empty()
                : Optional.of(new Fit(end, "Does nothing at max level", true, used));
    }

    private static boolean matches(TextPattern pattern, String text) {
        return pattern.compiled().matcher(text).matches();
    }
}
