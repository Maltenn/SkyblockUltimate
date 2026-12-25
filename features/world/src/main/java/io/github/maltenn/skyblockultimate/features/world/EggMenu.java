package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/** How many eggs an island still has for this profile, on its slot in the Fast Travel menu. */
final class EggMenu {
    private static final int LEFT = 0xFFB86C;
    private final FeatureContext context;
    /** By island: eggs left, or zero when there are none or nobody knows. */
    private final Function<String, Long> left;
    private final Map<Integer, SlotDecoration> labels = new HashMap<>();
    private Menu current;
    private Subscription marks;

    EggMenu(FeatureContext context, Function<String, Long> left) {
        this.context = context;
        this.left = left;
        context.on(MenuChanged.class, event -> read(event.menu()));
        context.own(() -> show(false));
    }

    void refresh() {
        read(context.service(SkyblockState.class).menu());
    }

    private void read(Optional<Menu> menu) {
        labels.clear();
        current = menu.filter(m -> m.title().equalsIgnoreCase("Fast Travel")).orElse(null);
        if (current != null) {
            for (var item : current.items()) {
                for (String line : item.lore()) {
                    var command = WarpPatterns.MENU_COMMAND.compiled().matcher(line.strip());
                    if (!command.matches()) continue;
                    long eggs = WarpList.BUNDLED.resolve(command.group("id")).map(warp -> left.apply(warp.island())).orElse(0L);
                    if (eggs > 0) labels.put(item.slot(), SlotDecoration.text(Long.toString(eggs), LEFT));
                    break;
                }
            }
        }
        show(!labels.isEmpty());
    }

    private void show(boolean wanted) {
        if (wanted == (marks != null)) return;
        if (!wanted) {
            marks.close();
            marks = null;
        } else marks = context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (item, menu) ->
                menu == current ? Optional.ofNullable(labels.get(item.slot())) : Optional.empty());
    }
}
