package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ItemBar;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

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

    private record BarEntry(Id owner, BarProvider provider) {
    }

    private final List<BarEntry> bars = new ArrayList<>();
    // ItemBridge reuses the same snapshot per stack. Avoid hashing its lore and attributes each frame.
    private final Map<SkyblockItem, Optional<ItemBar>> barCache = new IdentityHashMap<>();

    private final ClientThread thread;
    private final ErrorSink errors;
    private final List<Entry> providers = new ArrayList<>();
    private final List<IconEntry> iconProviders = new ArrayList<>();
    private final Map<String, Optional<SlotDecoration>> iconCache = new LinkedHashMap<>(CACHE_SIZE, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Optional<SlotDecoration>> eldest) {
            return size() > CACHE_SIZE;
        }
    };
    private final Map<SkyblockItem, Optional<SlotDecoration>> cache = new LinkedHashMap<>(CACHE_SIZE, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<SkyblockItem, Optional<SlotDecoration>> eldest) {
            return size() > CACHE_SIZE;
        }
    };
    private Optional<Menu> cachedFor = Optional.empty();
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

    private Subscription register(Id owner, Provider provider, int index) {
        thread.check("SlotOverlays.add");
        Entry entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        providers.add(index, entry);
        cache.clear();
        return () -> {
            providers.remove(entry);
            cache.clear();
        };
    }

    @Override
    public Subscription addIcons(Id owner, IconProvider provider) {
        thread.check("SlotOverlays.addIcons");
        IconEntry entry = new IconEntry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        iconProviders.add(entry);
        iconCache.clear();
        return () -> {
            iconProviders.remove(entry);
            iconCache.clear();
        };
    }

    @Override
    public Subscription addBar(Id owner, BarProvider provider) {
        thread.check("SlotOverlays.addBar");
        BarEntry entry = new BarEntry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        bars.add(entry);
        barCache.clear();
        return () -> {
            bars.remove(entry);
            barCache.clear();
        };
    }

    public boolean hasBarProviders() {
        return !bars.isEmpty();
    }

    /** Independent of menu overlays. Cache misses too, including for ordinary undamaged items. */
    public Optional<ItemBar> bar(SkyblockItem item) {
        if (bars.isEmpty()) {
            return Optional.empty();
        }
        Optional<ItemBar> cached = barCache.get(item);
        if (cached != null) {
            return cached;
        }
        Optional<ItemBar> result = Optional.empty();
        for (BarEntry entry : List.copyOf(bars)) {
            try {
                Optional<ItemBar> answer = entry.provider().bar(item);
                if (answer.isPresent()) {
                    result = answer;
                    break;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "item bar for " + item.id(), e);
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
            cache.clear();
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
            iconCache.clear();
            cachedFor = menu;
        }
        String key = name + '\n' + String.join("\n", lore);
        Optional<SlotDecoration> cached = iconCache.get(key);
        if (cached != null) {
            return cached;
        }
        Optional<SlotDecoration> result = Optional.empty();
        for (IconEntry entry : List.copyOf(iconProviders)) {
            try {
                Optional<SlotDecoration> decoration = entry.provider().decorate(name, lore, menu.get());
                if (decoration != null && decoration.isPresent()) {
                    result = decoration;
                    break;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "icon overlay for " + name, e);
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
            cachedFor = menu;
        }
        Optional<SlotDecoration> cached = cache.get(item);
        if (cached != null) {
            return cached;
        }
        Optional<SlotDecoration> result = Optional.empty();
        for (Entry entry : List.copyOf(providers)) {
            try {
                Optional<SlotDecoration> decoration = entry.provider().decorate(item, menu);
                if (decoration != null && decoration.isPresent()) {
                    result = decoration;
                    break;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "slot overlay for " + item.id(), e);
            }
        }
        cache.put(item, result);
        return result;
    }

    public boolean isEmpty() {
        return providers.isEmpty() && iconProviders.isEmpty();
    }
}
