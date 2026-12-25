package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ItemBar;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotBackground;
import io.github.maltenn.skyblockultimate.api.item.SlotCorner;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotLabelKey;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * The {@link SlotOverlays} service. Answers are cached per item and menu, and the cache is dropped
 * once a second ({@link #tick}) so decorations that depend on prices or time catch up without
 * asking every provider for every slot in every frame.
 */
public final class SlotOverlayRegistry implements SlotOverlays {
    static final int CACHE_SIZE = 512;
    static final int CLEAR_EVERY_TICKS = 20;

    private record Entry(Id owner, Provider provider) {
    }

    private record IconEntry(Id owner, IconProvider provider) {
    }

    private record BackgroundEntry(Id owner, BackgroundProvider provider) {
    }

    // The lists of providers are replaced on change, so asking for a slot does not copy them.
    private List<BackgroundEntry> backgrounds = List.of();
    private final Map<SlotSurface, Map<SkyblockItem, Optional<SlotBackground>>> backgroundCache =
            new EnumMap<>(SlotSurface.class);

    private record BarEntry(Id owner, BarProvider provider) {
    }

    private List<BarEntry> bars = List.of();
    private List<BarEntry> movingBars = List.of();
    // ItemBridge reuses the same snapshot per stack. Avoid hashing its lore and attributes each frame.
    private final Map<SkyblockItem, Optional<ItemBar>> barCache = new IdentityHashMap<>();

    private final ClientThread thread;
    private final ErrorSink errors;
    private List<Entry> providers = List.of();
    private List<IconEntry> iconProviders = List.of();
    private record Icon(String name, List<String> lore) {
    }

    private final Map<Icon, Optional<SlotDecoration>> iconCache = new LinkedHashMap<>(CACHE_SIZE, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Icon, Optional<SlotDecoration>> eldest) {
            return size() > CACHE_SIZE;
        }
    };
    private final Map<SkyblockItem, Optional<SlotDecoration>> cache = new LinkedHashMap<>(CACHE_SIZE, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<SkyblockItem, Optional<SlotDecoration>> eldest) {
            return size() > CACHE_SIZE;
        }
    };
    /** The same answers by instance: a slot drawn every frame is not hashed with its lore every frame. */
    private final Map<SkyblockItem, Optional<SlotDecoration>> drawn = new IdentityHashMap<>();
    private Optional<Menu> cachedFor = Optional.empty();

    private record PlayerEntry(Id owner, PlayerSlotProvider provider) {
    }

    private final List<PlayerEntry> players = new java.util.concurrent.CopyOnWriteArrayList<>();

    private record TintEntry(Id owner, PlayerTintProvider provider) {
    }

    private final List<TintEntry> tints = new java.util.concurrent.CopyOnWriteArrayList<>();

    @Override
    public Subscription addPlayerSlotTints(Id owner, PlayerTintProvider provider) {
        thread.check("SlotOverlays.addPlayerSlotTints");
        var entry = new TintEntry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        tints.add(entry);
        return () -> tints.remove(entry);
    }

    public boolean hasPlayerSlotTints() {
        return !tints.isEmpty();
    }

    public OptionalInt playerSlotTint(int slot, SkyblockItem item, Menu menu) {
        for (TintEntry entry : tints) {
            Id before = CostMeter.enter(entry.owner());
            try {
                var answer = entry.provider().tint(slot, item, menu);
                if (answer != null && answer.isPresent()) {
                    return answer;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "player slot tint " + slot, e);
            } finally {
                CostMeter.leave(before);
            }
        }
        return OptionalInt.empty();
    }

    @Override
    public Subscription addPlayerSlots(Id owner, PlayerSlotProvider provider) {
        thread.check("SlotOverlays.addPlayerSlots");
        var entry = new PlayerEntry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        players.add(entry);
        return () -> players.remove(entry);
    }

    public boolean hasPlayerSlotProviders() {
        return !players.isEmpty();
    }

    public Optional<SlotDecoration> playerSlotDecoration(int slot, Optional<SkyblockItem> item, SlotSurface surface) {
        for (PlayerEntry entry : players) {
            Id before = CostMeter.enter(entry.owner());
            try {
                var answer = entry.provider().decorate(slot, item, surface);
                if (answer != null && answer.isPresent()) {
                    return answer;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "player slot " + slot, e);
            } finally {
                CostMeter.leave(before);
            }
        }
        return Optional.empty();
    }

    private record MenuSlotEntry(Id owner, MenuSlotProvider provider) {
    }

    private List<MenuSlotEntry> menuSlots = List.of();
    private final Map<MenuItem, Optional<SlotDecoration>> menuSlotCache = new IdentityHashMap<>();
    private Menu slotMenu;
    private int ticks;

    public SlotOverlayRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = Objects.requireNonNull(thread);
        this.errors = Objects.requireNonNull(errors);
    }

    @Override
    public Subscription add(Id owner, Provider provider) {
        return register(owner, provider, providers.size());
    }

    @Override
    public Subscription addFirst(Id owner, Provider provider) {
        return register(owner, provider, 0);
    }

    private static <T> List<T> with(List<T> list, int index, T entry) {
        var next = new ArrayList<>(list);
        next.add(index, entry);
        return List.copyOf(next);
    }

    private static <T> List<T> without(List<T> list, T entry) {
        var next = new ArrayList<>(list);
        next.remove(entry);
        return List.copyOf(next);
    }

    private Subscription register(Id owner, Provider provider, int index) {
        thread.check("SlotOverlays.add");
        Entry entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        providers = with(providers, index, entry);
        cache.clear();
        drawn.clear();
        return () -> {
            providers = without(providers, entry);
            cache.clear();
            drawn.clear();
        };
    }

    @Override
    public Subscription addMenuSlots(Id owner, MenuSlotProvider provider) {
        thread.check("SlotOverlays.addMenuSlots");
        var entry = new MenuSlotEntry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        menuSlots = with(menuSlots, menuSlots.size(), entry);
        menuSlotCache.clear();
        return () -> {
            thread.check("SlotOverlays.removeMenuSlots");
            menuSlots = without(menuSlots, entry);
            menuSlotCache.clear();
        };
    }

    public boolean hasMenuSlotProviders() {
        return !menuSlots.isEmpty();
    }

    public Optional<SlotDecoration> menuSlotDecoration(MenuItem item, Menu menu) {
        if (menuSlots.isEmpty()) {
            return Optional.empty();
        }
        if (slotMenu != menu) {
            menuSlotCache.clear();
            slotMenu = menu;
        }
        var cached = menuSlotCache.get(item);
        if (cached != null) {
            return cached;
        }
        Optional<SlotDecoration> result = Optional.empty();
        List<MenuSlotEntry> asked = menuSlots;
        for (int i = 0; i < asked.size(); i++) {
            var entry = asked.get(i);
            if (hidden(entry.owner())) continue;
            Id before = CostMeter.enter(entry.owner());
            try {
                var answer = entry.provider().decorate(item, menu);
                if (answer != null && answer.isPresent()) {
                    if (result.isEmpty()) {
                        result = answer;
                    } else if (result.get().cornerOnly()) {
                        result = Optional.of(withCornerOf(answer.get(), result.get()));
                    } else if (answer.get().cornerOnly()) {
                        result = Optional.of(withCornerOf(result.get(), answer.get()));
                    }
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "menu overlay for slot " + item.slot(), e);
            } finally {
                CostMeter.leave(before);
            }
        }
        menuSlotCache.put(item, result);
        return result;
    }

    private record PictureEntry(Id owner, MenuPictureProvider provider) {
    }

    /** Replaced on change, so asking every frame neither copies nor locks. */
    private List<PictureEntry> pictures = List.of();

    @Override
    public Subscription addMenuPictures(Id owner, MenuPictureProvider provider) {
        thread.check("SlotOverlays.addMenuPictures");
        var entry = new PictureEntry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        pictures = with(pictures, pictures.size(), entry);
        return () -> {
            thread.check("SlotOverlays.removeMenuPictures");
            pictures = without(pictures, entry);
        };
    }

    public boolean hasMenuPictures() {
        return !pictures.isEmpty();
    }

    public Optional<MenuItem> menuPicture(MenuItem now, Menu menu) {
        for (PictureEntry entry : pictures) {
            Id before = CostMeter.enter(entry.owner());
            try {
                var answer = entry.provider().picture(now, menu);
                if (answer != null && answer.isPresent()) {
                    return answer;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "menu picture for slot " + now.slot(), e);
            } finally {
                CostMeter.leave(before);
            }
        }
        return Optional.empty();
    }

    @Override
    public Subscription addIcons(Id owner, IconProvider provider) {
        thread.check("SlotOverlays.addIcons");
        IconEntry entry = new IconEntry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        iconProviders = with(iconProviders, iconProviders.size(), entry);
        iconCache.clear();
        return () -> {
            iconProviders = without(iconProviders, entry);
            iconCache.clear();
        };
    }

    @Override
    public Subscription addBackground(Id owner, BackgroundProvider provider) {
        thread.check("SlotOverlays.addBackground");
        BackgroundEntry entry = new BackgroundEntry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        backgrounds = with(backgrounds, backgrounds.size(), entry);
        backgroundCache.clear();
        return () -> {
            thread.check("SlotOverlays.removeBackground");
            backgrounds = without(backgrounds, entry);
            backgroundCache.clear();
        };
    }

    public boolean hasBackgroundProviders() {
        return !backgrounds.isEmpty();
    }

    public Optional<SlotBackground> background(SkyblockItem item, SlotSurface surface) {
        if (backgrounds.isEmpty()) {
            return Optional.empty();
        }
        var answers = backgroundCache.computeIfAbsent(surface, ignored -> new IdentityHashMap<>());
        Optional<SlotBackground> cached = answers.get(item);
        if (cached != null) {
            return cached;
        }
        Optional<SlotBackground> result = Optional.empty();
        for (BackgroundEntry entry : backgrounds) {
            Id before = CostMeter.enter(entry.owner());
            try {
                var answer = entry.provider().background(item, surface);
                if (answer.isPresent()) {
                    result = answer;
                    break;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "slot background for " + item.id(), e);
            } finally {
                CostMeter.leave(before);
            }
        }
        if (answers.size() >= CACHE_SIZE) {
            answers.clear();
        }
        answers.put(item, result);
        return result;
    }

    @Override
    public Subscription addBar(Id owner, BarProvider provider) {
        thread.check("SlotOverlays.addBar");
        BarEntry entry = new BarEntry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        bars = with(bars, bars.size(), entry);
        barCache.clear();
        return () -> {
            bars = without(bars, entry);
            barCache.clear();
        };
    }

    @Override
    public Subscription addMovingBar(Id owner, BarProvider provider) {
        thread.check("SlotOverlays.addMovingBar");
        BarEntry entry = new BarEntry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        movingBars = with(movingBars, movingBars.size(), entry);
        return () -> movingBars = without(movingBars, entry);
    }

    private SlotCorner textCorner = SlotCorner.BOTTOM_RIGHT;

    @Override
    public void textCorner(SlotCorner corner) {
        thread.check("SlotOverlays.textCorner");
        textCorner = Objects.requireNonNull(corner);
    }

    public SlotCorner textCorner() {
        return textCorner;
    }

    private final Map<Id, SlotLabelKey> labelOwners = new HashMap<>();
    private boolean labelKeyBound;
    /** Held in a menu, where it counts. */
    private boolean labelKeyDown;
    /** Held anywhere. */
    private boolean labelKeyHeld;
    /** Stays through warps: this registry lives as long as the game. */
    private boolean labelsOff;

    @Override
    public Subscription followLabelKey(Id owner, SlotLabelKey mode) {
        thread.check("SlotOverlays.followLabelKey");
        labelOwners.put(Objects.requireNonNull(owner), Objects.requireNonNull(mode));
        refreshMarks();
        return () -> {
            // The owner may have chosen another mode since.
            if (labelOwners.remove(owner, mode)) refreshMarks();
        };
    }

    /**
     * What the platform sees of the slot labels key, once per tick.
     *
     * @param held whether the key is down on the keyboard, whatever is on screen
     * @param usable whether a menu is open and the player is not typing in it
     */
    public void labelKey(boolean bound, boolean held, boolean usable) {
        // Held from the game, from a text field or from the menu before: not a new press.
        boolean pressed = held && !labelKeyHeld && usable;
        boolean down = held && usable;
        labelKeyHeld = held;
        if (bound == labelKeyBound && down == labelKeyDown) {
            return;
        }
        // Holding to show or hide must not leave a switch behind for a player who changes the mode later.
        if (pressed && labelOwners.containsValue(SlotLabelKey.PRESS_TO_SWITCH)) {
            labelsOff = !labelsOff;
        }
        if (!bound) {
            labelsOff = false;
        }
        labelKeyBound = bound;
        labelKeyDown = down;
        if (!labelOwners.isEmpty()) {
            refreshMarks();
        }
    }

    public void labelKey(boolean bound, boolean down) {
        labelKey(bound, down, true);
    }

    /** Asked only when an answer is not cached. */
    private boolean hidden(Id owner) {
        SlotLabelKey mode = labelKeyBound ? labelOwners.get(owner) : null;
        return mode != null && mode.hides(labelKeyDown, labelsOff);
    }

    @Override
    public void refreshMarks() {
        thread.check("SlotOverlays.refreshMarks");
        menuSlotCache.clear();
        cache.clear();
        drawn.clear();
        iconCache.clear();
    }

    public boolean hasMovingBars() {
        return !movingBars.isEmpty();
    }

    /** The bar that moves with time, asked fresh on every call. */
    public Optional<ItemBar> movingBar(SkyblockItem item) {
        List<BarEntry> asked = movingBars;
        for (int i = 0; i < asked.size(); i++) {
            BarEntry entry = asked.get(i);
            Id before = CostMeter.enter(entry.owner());
            try {
                Optional<ItemBar> answer = entry.provider().bar(item);
                if (answer.isPresent()) {
                    return answer;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "moving bar for " + item.id(), e);
            } finally {
                CostMeter.leave(before);
            }
        }
        return Optional.empty();
    }

    public boolean hasBarProviders() {
        return !bars.isEmpty() || !movingBars.isEmpty();
    }

    /**
     * Independent of menu overlays. A moving bar is asked fresh; the rest is cached, misses too,
     * including for ordinary undamaged items.
     */
    public Optional<ItemBar> bar(SkyblockItem item) {
        if (!movingBars.isEmpty()) {
            Optional<ItemBar> moving = movingBar(item);
            if (moving.isPresent()) {
                return moving;
            }
        }
        if (bars.isEmpty()) {
            return Optional.empty();
        }
        Optional<ItemBar> cached = barCache.get(item);
        if (cached != null) {
            return cached;
        }
        Optional<ItemBar> result = Optional.empty();
        for (BarEntry entry : bars) {
            Id before = CostMeter.enter(entry.owner());
            try {
                Optional<ItemBar> answer = entry.provider().bar(item);
                if (answer.isPresent()) {
                    result = answer;
                    break;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "item bar for " + item.id(), e);
            } finally {
                CostMeter.leave(before);
            }
        }
        if (barCache.size() >= CACHE_SIZE) {
            barCache.clear();
        }
        barCache.put(item, result);
        return result;
    }

    /** Call once per client tick. */
    public void tick() {
        if (++ticks % CLEAR_EVERY_TICKS == 0) {
            barCache.clear();
            backgroundCache.clear();
            menuSlotCache.clear();
            slotMenu = null;
            cache.clear();
            drawn.clear();
            iconCache.clear();
        }
    }

    /** The decoration for a menu icon that is not a SkyBlock item, or empty. Call on the client thread. */
    public Optional<SlotDecoration> iconDecoration(String name, List<String> lore, Optional<Menu> menu) {
        if (iconProviders.isEmpty() || menu.isEmpty() || name.isEmpty()) {
            return Optional.empty();
        }
        if (!cachedFor.equals(menu)) {
            cache.clear();
            drawn.clear();
            iconCache.clear();
            cachedFor = menu;
        }
        Icon key = new Icon(name, lore);
        Optional<SlotDecoration> cached = iconCache.get(key);
        if (cached != null) {
            return cached;
        }
        Optional<SlotDecoration> result = Optional.empty();
        List<IconEntry> asked = iconProviders;
        for (int i = 0; i < asked.size(); i++) {
            IconEntry entry = asked.get(i);
            if (hidden(entry.owner())) continue;
            Id before = CostMeter.enter(entry.owner());
            try {
                Optional<SlotDecoration> decoration = entry.provider().decorate(name, lore, menu.get());
                if (decoration != null && decoration.isPresent()) {
                    result = decoration;
                    break;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "icon overlay for " + name, e);
            } finally {
                CostMeter.leave(before);
            }
        }
        iconCache.put(key, result);
        return result;
    }

    public boolean hasIconProviders() {
        return !iconProviders.isEmpty();
    }

    /** The decoration for one slot's item, or empty. Call on the client thread. */
    public Optional<SlotDecoration> decoration(SkyblockItem item, Optional<Menu> menu) {
        if (providers.isEmpty()) {
            return Optional.empty();
        }
        if (!cachedFor.equals(menu)) {
            cache.clear();
            drawn.clear();
            iconCache.clear();
            cachedFor = menu;
        }
        Optional<SlotDecoration> cached = drawn.get(item);
        if (cached != null) {
            return cached;
        }
        if (drawn.size() >= CACHE_SIZE) {
            drawn.clear();
        }
        cached = cache.get(item);
        if (cached != null) {
            drawn.put(item, cached);
            return cached;
        }
        Optional<SlotDecoration> result = Optional.empty();
        List<Entry> asked = providers;
        for (int i = 0; i < asked.size(); i++) {
            Entry entry = asked.get(i);
            if (hidden(entry.owner())) continue;
            Id before = CostMeter.enter(entry.owner());
            try {
                Optional<SlotDecoration> decoration = entry.provider().decorate(item, menu);
                if (decoration != null && decoration.isPresent()) {
                    // A corner alone leaves the text and tint to the next provider.
                    result = result.isEmpty() ? decoration : Optional.of(withCornerOf(decoration.get(), result.get()));
                    if (!result.get().cornerOnly()) {
                        break;
                    }
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "slot overlay for " + item.id(), e);
            } finally {
                CostMeter.leave(before);
            }
        }
        cache.put(item, result);
        drawn.put(item, result);
        return result;
    }

    private static SlotDecoration withCornerOf(SlotDecoration found, SlotDecoration corner) {
        return found.withCorner(corner.corner().orElseThrow(), corner.cornerRgb());
    }

    private record GuideEntry(Id owner, GuideProvider provider) {}
    private final List<GuideEntry> guides = new ArrayList<>();

    @Override
    public Subscription addGuides(Id owner, GuideProvider provider) {
        thread.check("SlotOverlays.addGuides");
        var entry = new GuideEntry(owner, provider);
        guides.add(entry);
        return () -> {
            thread.check("SlotOverlays.removeGuides");
            guides.remove(entry);
        };
    }

    public Optional<Guide> guide(int slot, Menu menu) {
        for (int i = 0; i < guides.size(); i++) {
            var entry = guides.get(i);
            Id before = CostMeter.enter(entry.owner());
            try {
                var answer = entry.provider().guide(slot, menu);
                if (answer.isPresent()) return answer;
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "guide for slot " + slot, e);
            } finally {
                CostMeter.leave(before);
            }
        }
        return Optional.empty();
    }

    public boolean isEmpty() {
        return guides.isEmpty() && players.isEmpty() && tints.isEmpty() && providers.isEmpty() && iconProviders.isEmpty() && menuSlots.isEmpty();
    }
}
