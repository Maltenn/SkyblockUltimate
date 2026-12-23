package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays.Guide;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.List;
import java.util.Optional;

/** Fixed columns, independent of the changing stacks in the song grid. */
@RegisterFeature(id = "items.harp")
public final class Harp implements Feature {
    public static final Setting<Boolean> QUIET = Setting.toggle("items.harp.quiet", false);
    private static final int FIRST = 37;
    private static final List<Optional<Guide>> LANES = List.of(
            lane("1"), lane("2"), lane("3"), lane("4"), lane("5"), lane("6"), lane("7"));

    private static Optional<Guide> lane(String label) {
        return Optional.of(new Guide("", SlotDecoration.text(label, 0xffffff)));
    }

    @Override
    public void activate(FeatureContext context) {
        context.own(context.service(SlotOverlays.class).addGuides(context.featureId(), Harp::guide));
        var settings = context.service(Settings.class);
        context.own(context.service(Tooltips.class).hideMenu(context.featureId(),
                (menu, slot, path) -> song(menu) && settings.get(QUIET) && playable(slot, path)));
    }

    private static boolean song(Menu menu) {
        return menu.slots() == 54 && menu.type().equals("harp");
    }

    private static Optional<Guide> guide(int slot, Menu menu) {
        int lane = slot - FIRST;
        return lane >= 0 && lane < LANES.size() && song(menu) ? LANES.get(lane) : Optional.empty();
    }

    private static boolean playable(int slot, String path) {
        int column = slot % 9;
        if (column < 1 || column > 7 || slot > 43) return false;
        return path.endsWith("_wool") || path.equals("quartz_block")
                || (slot >= FIRST && path.endsWith("_terracotta") && !path.endsWith("_glazed_terracotta"));
    }
}
