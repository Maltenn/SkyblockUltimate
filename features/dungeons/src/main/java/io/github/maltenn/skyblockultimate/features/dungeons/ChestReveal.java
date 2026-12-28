package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ChestProfitPatterns.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.ChestProfitReader.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.chest_reveal", islands = {"dungeon", "dungeon_hub"}, enabledByDefault = false)
public final class ChestReveal implements Feature {
    private static final TitleMatch TITLE_MATCH = new TitleMatch(ChestProfitPatterns.CHEST_TITLE);
    private static final String PREFIX = "dungeons.chest_reveal.";
    private static final Setting<Boolean> ENABLED = Setting.toggle(PREFIX + "enabled", false);
    public static final Setting<Long> SECONDS = Setting.wholeNumber(PREFIX + "seconds", 2, 1, 5);
    public static final Setting<Boolean> OBSIDIAN = Setting.toggle(PREFIX + "obsidian", true);
    public static final Setting<Boolean> BEDROCK = Setting.toggle(PREFIX + "bedrock", true);
    public static final Setting<Boolean> CROESUS = Setting.toggle(PREFIX + "croesus", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Long> SOUND_VALUE = Setting.wholeNumber(PREFIX + "sound_value", 5_000_000, 0, 10_000_000_000L).onlyIf(SOUND);
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("dungeon.chest_reveal_active", Boolean.class);

    private record Reward(String id, String name, int count) {}
    private record ChestKey(String tier, List<Reward> rewards) {}
    private static final AcrossWarps<LinkedHashSet<ChestKey>> HISTORY = new AcrossWarps<>(LinkedHashSet::new);
    private static final Optional<SlotDecoration> MASK = Optional.of(SlotDecoration.highlight(0));
    private record Picture(RevealPlan.Turn turn, Optional<MenuItem> flash) {}
    private final Map<Integer, Picture> pictures = new HashMap<>();
    private final Set<Integer> turned = new HashSet<>();
    private final Set<Integer> pending = new HashSet<>();
    private FeatureContext context;
    private Settings settings;
    private InstantSource clock;
    private SlotOverlays overlays;
    private Values values;
    private ValuePublisher<Boolean> active;
    private LinkedHashSet<ChestKey> seen;
    private Menu shown;
    private List<MenuItem> loot;
    private ChestKey key;
    private long start, length, now;
    private RevealPlan plan;
    private Optional<MenuItem> cover;
    private Subscription views, marks;
    private int open, reroll, first;
    private boolean skip, priced;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        overlays = context.service(SlotOverlays.class);
        values = context.service(Values.class);
        active = context.own(values.publish(ACTIVE));
        seen = HISTORY.of(values);
        context.own(() -> {
            cancel();
            if (!settings.get(ENABLED)) HISTORY.forget(values);
        });
        context.on(MenuChanged.class, event -> change(event.menu().orElse(null)));
    }

    private void change(Menu menu) {
        if (menu == null || menu.items().isEmpty()) {
            cancel();
            return;
        }
        if (shown != null && !shown.title().equals(menu.title())) cancel();
        if (!TITLE_MATCH.test(menu.title().strip())) return;
        var title = CHEST_TITLE.compiled().matcher(menu.title().strip());
        if (!title.matches()) return;
        String tier = title.group("tier");
        String island = Islands.id(context.service(Values.class).get(SkyblockValues.ISLAND).orElse(""));
        if (!(tier.equals("Obsidian") && settings.get(OBSIDIAN) || tier.equals("Bedrock") && settings.get(BEDROCK))
                || !(island.equals("dungeon") || island.equals("dungeon_hub") && settings.get(CROESUS))) {
            cancel();
            return;
        }
        List<MenuItem> drops = new ArrayList<>();
        open = reroll = -1;
        for (var item : menu.items()) {
            String name = item.name().strip();
            if (matches(OPEN_BUTTON, name)) {
                if (item.lore().stream().anyMatch(line -> matches(OPENED, line))) {
                    cancel();
                    return;
                }
                open = item.slot();
            } else if (matches(REROLL_BUTTON, name)) {
                reroll = item.slot();
            } else if (!item.itemId().endsWith("glass_pane") && !matches(REROLL_SHARD, name)
                    && (item.skyblockId().isPresent() || display(name))) {
                drops.add(item);
            }
        }
        if (open < 0 || drops.isEmpty()) {
            cancel();
            return;
        }
        drops.sort(Comparator.comparingInt(MenuItem::slot));
        var next = new ChestKey(tier, drops.stream()
                .map(i -> new Reward(i.skyblockId().orElse(""), i.name(), i.count()))
                .sorted(Comparator.comparing(Reward::id).thenComparing(Reward::name).thenComparingInt(Reward::count))
                .toList());
        if (shown != null && next.equals(key) && sameSlots(drops)) {
            shown = menu;
            return;
        }
        // Additional slots in a later packet share the original deadline.
        boolean extending = shown != null && drops.size() > loot.size() && sameSlots(drops);
        if (extending) seen.remove(key);
        else cancel();
        if (seen.contains(next)) {
            cancel();
            return;
        }
        seen.add(next);
        if (seen.size() > 32) seen.removeFirst();
        key = next;
        shown = menu;
        loot = drops;
        priced = false;
        if (!extending) {
            start = now = clock.millis();
            length = settings.get(SECONDS) * 1000;
            cover = picture(tier.equals("Bedrock") ? "bedrock" : "obsidian");
            first = -1;
            skip = false;
            active.set(true);
            register();
        }
        prepare(List.of(), true);
    }

    private boolean sameSlots(List<MenuItem> drops) {
        for (var previous : loot) {
            if (drops.stream().noneMatch(item -> item.slot() == previous.slot()
                    && item.skyblockId().equals(previous.skyblockId()) && item.name().equals(previous.name())
                    && item.count() == previous.count())) return false;
        }
        return true;
    }

    private void register() {
        var panels = context.service(MenuPanels.class);
        var owner = context.featureId();
        var contents = panels.add(owner, snapshot -> {
            if (!priced && snapshot.menu().orElse(null) == shown && clock.millis() - start <= 250) {
                prepare(snapshot.items(), false);
                priced = true;
            }
            return Element.EMPTY;
        });
        var hover = panels.addHover(owner, (menu, item, shift) -> {
            if (menu == shown) {
                int slot = item.slot();
                if (shift) skip = true;
                if (first == -1) first = slot;
                else if (slot != first) {
                    first = -2;
                    if (slot == open || slot == reroll) skip = true;
                    else pending.add(slot);
                }
            }
            return Element.EMPTY;
        });
        var provider = overlays.addMenuPictures(owner, this::pictureFor);
        renewMarks();
        var timer = context.scheduler().every(1, this::advance);
        views = () -> {
            timer.close();
            provider.close();
            marks.close();
            hover.close();
            contents.close();
        };
    }

    private void prepare(List<SkyblockItem> stacks, boolean fallback) {
        var options = new ChestProfitLedger.Options(settings.get(ChestProfit.ESSENCE),
                settings.get(ChestProfit.PRICE).equals("buy"), settings.get(ChestProfit.STEADY_PRICES), false, false, 0);
        var market = ChestProfitLedger.market(context.service(Prices.class), options,
                ChestProfitLedger.npc(context.service(Prices.class), settings.get(ChestProfit.PRICE)), SaleFees.of(values));
        var remaining = new ArrayList<>(stacks);
        var items = new ArrayList<RevealPlan.Loot>();
        for (var item : loot) {
            // MenuContents omits slot indices. Consume duplicate ids in slot order.
            var stack = remaining.stream().filter(s -> item.skyblockId().filter(s.id()::equals).isPresent())
                    .findFirst().orElse(null);
            if (stack != null) remaining.remove(stack);
            var rarity = stack == null ? Rarity.COMMON : stack.rarity().orElse(Rarity.COMMON);
            double value = -1;
            if (!fallback) {
                String name = item.name().strip();
                var reward = display(name) ? drop(name) : new Drop(name, item.count(), stack);
                var line = ChestProfitLedger.price(reward, market, options.essence());
                value = switch (line.status()) {
                    case PRICED, MINIMUM -> line.value();
                    default -> -1;
                };
            }
            items.add(new RevealPlan.Loot(item.slot(), item.name(), value, rarity));
        }
        plan = new RevealPlan(items, start, length, fallback);
        for (var item : items) {
            if (!turned.contains(item.slot())) {
                pictures.put(item.slot(), new Picture(plan.turn(item.slot()),
                        picture(colour(item.rarity()) + "_stained_glass_pane")));
            }
        }
    }

    private static String colour(Rarity rarity) {
        return switch (rarity) {
            case COMMON -> "white";
            case UNCOMMON -> "lime";
            case RARE -> "blue";
            case EPIC -> "purple";
            case LEGENDARY -> "orange";
            case MYTHIC -> "magenta";
            case DIVINE -> "light_blue";
            default -> "red";
        };
    }

    private static Optional<MenuItem> picture(String block) {
        return Optional.of(new MenuItem(0, "minecraft:" + block, Optional.empty(), 1, "", List.of()));
    }

    private Optional<MenuItem> pictureFor(MenuItem item, Menu menu) {
        if (menu != shown) return Optional.empty();
        var picture = pictures.get(item.slot());
        if (picture == null) return Optional.empty();
        return switch (picture.turn().phase(Math.max(now, clock.millis()))) {
            case COVER -> cover;
            // Without flashes the cover stays until the item itself is shown.
            case FLASH -> Comfort.noFlashes(values) ? cover : picture.flash();
            case REAL -> Optional.empty();
        };
    }

    private void renewMarks() {
        marks = overlays.addMenuSlots(context.featureId(), (item, menu) ->
                menu == shown && pictures.containsKey(item.slot()) ? MASK : Optional.empty());
    }

    private void advance() {
        now = Math.max(now, clock.millis());
        boolean changed = false;
        for (var item : loot) {
            int slot = item.slot();
            if (pending.contains(slot) || plan.phase(slot, now) == RevealPlan.Phase.REAL) {
                if (pictures.remove(slot) != null) {
                    turned.add(slot);
                    changed = true;
                }
            }
        }
        boolean skipped = skip || turned.size() == loot.size() && !plan.finished(now);
        pending.clear();
        if (skipped || plan.finished(now)) {
            var best = plan.best();
            String tier = key.tier();
            cancel();
            if (!skipped && settings.get(SOUND) && best.value() >= settings.get(SOUND_VALUE)) {
                context.service(Alerts.class).sound(Alerts.Sound.RARE);
            }
            context.service(Triggers.class).fire(Id.of("dungeon.chest_revealed"), Map.of("tier", tier,
                    "best", best.name(), "value", Math.max(0, Math.round(best.value())), "skipped", Boolean.toString(skipped)));
        } else if (changed) {
            marks.close();
            renewMarks();
        }
    }

    private void cancel() {
        if (shown == null) return;
        views.close();
        shown = null;
        loot = null;
        plan = null;
        turned.clear();
        pending.clear();
        pictures.clear();
        active.clear();
    }
}
