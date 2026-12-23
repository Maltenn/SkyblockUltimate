package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

/** Marks the NPCs a Stranded player can still place, in the Island NPCs menu. Nothing is clicked or sent. */
@RegisterFeature(id = "items.island_npcs")
public final class IslandNpcs implements Feature {
    public static final Setting<Boolean> COUNT = Setting.toggle("items.island_npcs.count", true);
    /** NPCs left to place while the menu is open; absent when there are none. */
    public static final ValueKey<Long> LEFT = ValueKey.of("items.island_npcs_left", Long.class);

    private static final SlotDecoration MARK =
            new SlotDecoration(Optional.of("+"), SlotText.GREEN, OptionalInt.of(0x4050FA7B));

    private static final class Profile {
        String mode = "";
    }

    /** The sidebar does not always show the mode, and a warp clears it, so the last one seen is kept. */
    private static final Kept<Profile> PROFILE = new Kept<>(Profile::new);

    private FeatureContext context;
    private Values values;
    private Settings settings;
    private MenuPanels panels;
    private ValuePublisher<Long> left;
    private Menu menu;
    private Set<Integer> slots = Set.of();
    private Subscription marks;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        panels = context.service(MenuPanels.class);
        left = context.own(values.publish(LEFT));
        PROFILE.open(context);
        context.own(panels.add(context.featureId(), contents -> !slots.isEmpty() && settings.get(COUNT)
                && contents.menu().filter(open -> open.type().equals(IslandNpcReading.MENU)).isPresent()
                ? Ui.card(Ui.line(slots.size() + (slots.size() == 1 ? " NPC to place" : " NPCs to place")))
                : Element.EMPTY));
        context.own((Subscription) () -> show(Set.of()));
        context.own(settings.onChange(COUNT, ignored -> panels.refresh()));
        context.own(values.observe(SkyblockValues.PROFILE_MODE, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> refresh()));
        context.on(MenuChanged.class, event -> {
            menu = event.menu().orElse(null);
            refresh();
        });
        menu = context.service(SkyblockState.class).menu().orElse(null);
        refresh();
    }

    private void refresh() {
        var profile = PROFILE.of(values);
        values.get(SkyblockValues.PROFILE_MODE).ifPresent(mode -> profile.mode = mode);
        // No mode seen yet: this exact title with this exact lore is only known from Stranded profiles.
        boolean stranded = profile.mode.isEmpty() || profile.mode.equals("Stranded");
        show(menu != null && stranded ? IslandNpcReading.unplaced(menu) : Set.of());
    }

    private void show(Set<Integer> next) {
        if (next.equals(slots)) return;
        slots = next;
        // Adding the provider again also clears marks cached for an unchanged menu.
        if (marks != null) marks.close();
        marks = next.isEmpty() ? null : context.service(SlotOverlays.class).addMenuSlots(context.featureId(),
                (item, open) -> open.type().equals(IslandNpcReading.MENU) && slots.contains(item.slot())
                        ? Optional.of(MARK) : Optional.empty());
        if (next.isEmpty()) left.clear();
        else left.set((long) next.size());
        panels.refresh();
    }
}
