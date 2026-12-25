package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SwitchPatterns;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tells switched off from switched on and done from open without a look at every tooltip. It goes by what the icon
 * itself says, so it works in any menu of switches and tasks.
 */
@RegisterFeature(id = "items.menu_state")
public final class SwitchMarks implements Feature {
    public static final Setting<Boolean> OFF = Setting.toggle("items.menu_state.off", true);
    public static final Setting<Boolean> DONE = Setting.toggle("items.menu_state.done", true);
    /** One or two switches among other icons are no list to search. */
    private static final int SWITCHES = 3;
    private static final Optional<SlotDecoration> OFF_MARK = Optional.of(SlotDecoration.highlight(0x66FF5555));
    private static final Optional<SlotDecoration> DONE_MARK = Optional.of(SlotDecoration.corner("✔", 0x55FF88));
    private static final byte NOTHING = 0, IS_OFF = 1, IS_ON = 2, IS_DONE = 3;

    private final Matcher[] says = new Matcher[4];
    /** What each slot of the menu below says: read once per menu, as icons are asked for again all the time. */
    private final byte[] slots = new byte[90];
    private Menu read;
    private boolean list;

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var state = context.service(SkyblockState.class);
        read = null;
        settings.get(OFF);
        settings.get(DONE);
        var overlays = context.service(SlotOverlays.class);
        for (var mark : List.of(OFF, DONE)) context.own(settings.onChange(mark, ignored -> overlays.refreshMarks()));
        context.own(overlays.addMenuSlots(context.featureId(), (item, menu) -> {
            if (menu != read) read(menu, state);
            return switch (item.slot() < slots.length ? slots[item.slot()] : NOTHING) {
                case IS_OFF -> list && settings.get(OFF) ? OFF_MARK : Optional.empty();
                case IS_DONE -> settings.get(DONE) ? DONE_MARK : Optional.empty();
                default -> Optional.empty();
            };
        }));
    }

    private void read(Menu menu, SkyblockState state) {
        read = menu;
        prepare(IS_OFF, state.compiled(SwitchPatterns.OFF));
        prepare(IS_ON, state.compiled(SwitchPatterns.ON));
        prepare(IS_DONE, state.compiled(SwitchPatterns.DONE));
        Arrays.fill(slots, NOTHING);
        int switches = 0;
        for (var item : menu.items()) {
            if (item.slot() >= slots.length) continue;
            byte said = said(item.lore());
            slots[item.slot()] = said;
            if (said == IS_OFF || said == IS_ON) switches++;
        }
        list = switches >= SWITCHES;
    }

    /** One matcher for all lines: a menu has hundreds. */
    private void prepare(byte what, Pattern pattern) {
        if (says[what] == null || says[what].pattern() != pattern) says[what] = pattern.matcher("");
    }

    private byte said(List<String> lore) {
        // All of them stand near the end.
        for (int i = lore.size() - 1; i >= 0; i--) {
            String line = lore.get(i);
            if (line.isEmpty()) continue;
            for (byte what = IS_OFF; what <= IS_DONE; what++) if (says[what].reset(line).matches()) return what;
        }
        return NOTHING;
    }
}
