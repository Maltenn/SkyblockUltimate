package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.*;

@RegisterFeature(id = "world.hoppity_fish")
public final class HoppityFish implements Feature, ItemGuard.Guard {
    private static final String ID = "world.hoppity_fish";
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    /** Holds the first close or factory click. The second within three seconds goes through. */
    public static final Setting<Boolean> HOLD = Setting.toggle(ID + ".hold", true);
    private static final SlotDecoration GOLD = SlotDecoration.highlight(0x99FFBA28);
    private static final SlotDecoration RED = SlotDecoration.highlight(0x55EF4444);

    private FeatureContext context;
    private SkyblockState sky;
    private EggMeal meal;
    private boolean seen, taken;
    private final List<Subscription> marks = new ArrayList<>();

    @Override public void activate(FeatureContext ctx) {
        context = ctx;
        sky = ctx.service(SkyblockState.class);
        ctx.own((Subscription) this::reset);
        ctx.on(MenuChanged.class, this::change);
        ctx.own(ctx.service(ChatPatterns.class).on(ctx.featureId(), HoppityEggPatterns.TAKEN, ignored -> {
            if (meal != null) {
                taken = true;
                clearMarks();
            }
        }));
        ctx.own(ctx.service(Values.class).observe(SkyblockValues.ISLAND, ignored -> reset()));
        ctx.on(ServerChanged.class, ignored -> reset());
        ctx.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) reset();
        });
        ctx.own(ctx.service(ItemGuard.class).add(ctx.featureId(), this));
        sky.menu().ifPresent(menu -> scan(menu, true));
    }

    @Override public Optional<String> reason(SkyblockItem item, Action action) {
        if (marks.isEmpty() || action != Action.CLOSE && action != Action.MENU
                || !context.service(Settings.class).get(HOLD)) return Optional.empty();
        boolean stop = action == Action.CLOSE
                ? sky.compiled(HoppityEggPatterns.FISH).matcher(item.name()).matches()
                : item.lore().stream().anyMatch(line -> sky.compiled(HoppityEggPatterns.FACTORY).matcher(line).matches());
        if (!stop) return Optional.empty();
        return Optional.of(action == Action.CLOSE ? "still in the egg" : "Rabbit the Fish is still in the egg");
    }

    private void change(MenuChanged event) {
        if (event.menu().isEmpty() || event.opened()) {
            if (!event.reset() && !marks.isEmpty()) {
                context.service(Alerts.class).line("Rabbit the Fish left in the " + meal.label + " egg", 3);
                fire("_left");
            }
            reset();
        }
        event.menu().ifPresent(menu -> scan(menu, false));
    }

    private void scan(Menu menu, boolean baseline) {
        if (taken) return;
        var title = sky.compiled(HoppityEggPatterns.TITLE).matcher(menu.title());
        if (!title.matches()) return;
        meal = EggMeal.parse(title.group("meal"));
        clearMarks();
        if (meal == null) return;
        var slots = new HashMap<Integer, SlotDecoration>();
        var fish = sky.compiled(HoppityEggPatterns.FISH);
        var factory = sky.compiled(HoppityEggPatterns.FACTORY);
        boolean found = false;
        for (MenuItem item : menu.items()) {
            if (item.slot() < 0 || item.slot() >= menu.slots()) continue;
            if (item.slot() != 22 && fish.matcher(item.name()).matches()) {
                slots.put(item.slot(), GOLD);
                found = true;
            } else if (item.lore().stream().anyMatch(line -> factory.matcher(line).matches())) {
                slots.put(item.slot(), RED);
            }
        }
        if (!found) return;
        Id owner = context.featureId();
        marks.add(context.service(SlotOverlays.class).addMenuSlots(owner, (item, source) ->
                source == menu ? Optional.ofNullable(slots.get(item.slot())) : Optional.empty()));
        var card = Ui.card(Ui.value("Take Rabbit the Fish first"));
        marks.add(context.service(MenuPanels.class).add(owner, contents ->
                contents.menu().orElse(null) == menu ? card : Element.EMPTY));
        if (!seen && !baseline) {
            fire("_seen");
            if (context.service(Settings.class).get(SOUND)) context.service(Alerts.class).sound(Alerts.Sound.PING);
        }
        seen = true;
    }

    private void fire(String suffix) {
        context.service(Triggers.class).fire(Id.of(ID + suffix), Map.of("meal", meal.label));
    }

    private void clearMarks() {
        marks.forEach(Subscription::close);
        marks.clear();
    }

    private void reset() {
        clearMarks();
        meal = null;
        seen = taken = false;
    }
}
