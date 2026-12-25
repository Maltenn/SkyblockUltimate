package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.world.NameTagText;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "world.teleport_pads", islands = {"dynamic", "private_island"})
public final class TeleportPads implements Feature {
    private static final String PREFIX = "world.teleport_pads.";
    public static final Setting<Boolean> TAGS = Setting.toggle(PREFIX + "tags", true);
    public static final Setting<Boolean> ARROW = Setting.toggle(PREFIX + "arrow", true).onlyIf(TAGS);
    public static final Setting<String> EMPTY = Setting.choice(PREFIX + "empty", "short", "short", "hide", "game").onlyIf(TAGS);
    public static final Setting<Boolean> MENU_LABELS = Setting.toggle(PREFIX + "menu_labels", true);

    private Menu current;
    private final Map<Integer, SlotDecoration> labels = new HashMap<>();
    private Subscription marks;

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        var handle = context.own(context.service(NameTagText.class).add(context.featureId(), tag ->
                settings.get(TAGS) ? PadTag.rewrite(tag, new PadTag.Style(settings.get(ARROW), settings.get(EMPTY)))
                        : Optional.empty()));
        for (Setting<?> setting : List.of(TAGS, ARROW, EMPTY)) {
            context.own(settings.onChange(setting, ignored -> handle.refresh()));
        }

        read(context.service(SkyblockState.class).menu());
        context.on(MenuChanged.class, event -> read(event.menu()));
        context.own(this::closeMarks);
        refresh(context, settings.get(MENU_LABELS));
        context.own(settings.onChange(MENU_LABELS, enabled -> refresh(context, enabled)));

        ChatPatterns chat = context.service(ChatPatterns.class);
        Triggers triggers = context.service(Triggers.class);
        context.own(chat.on(context.featureId(), PadPatterns.WARPED, match ->
                triggers.fire(Id.of("world.pad_warped"), Map.of("from", match.group("from"), "to", match.group("to")))));
        context.own(chat.on(context.featureId(), PadPatterns.UNSET, match ->
                triggers.fire(Id.of("world.pad_unset"), Map.of())));
    }

    private void closeMarks() {
        if (marks != null) marks.close();
        marks = null;
    }

    private void refresh(FeatureContext context, boolean enabled) {
        closeMarks();
        if (enabled) {
            marks = context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (item, menu) ->
                    menu == current ? Optional.ofNullable(labels.get(item.slot())) : Optional.empty());
        }
    }

    private void read(Optional<Menu> menu) {
        labels.clear();
        current = menu.filter(m -> PadPatterns.MENU_TITLE.compiled().matcher(m.title()).matches()).orElse(null);
        if (current == null) return;
        Map<String, Integer> first = new HashMap<>();
        for (var item : current.items()) {
            PadLabel.of(item.name()).ifPresent(label -> {
                if (label.codePoints().allMatch(Character::isDigit)) {
                    labels.put(item.slot(), SlotDecoration.text(label, 0xFFFFFF));
                } else {
                    Integer previous = first.putIfAbsent(label, item.slot());
                    if (previous == null) labels.put(item.slot(), SlotDecoration.text(label, 0x55FFFF));
                    else labels.remove(previous);
                }
            });
        }
    }
}
