package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.item.LoreEdit;
import io.github.maltenn.skyblockultimate.api.item.LoreLine;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.PriceCard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/** The {@link Tooltips} service: asks each provider in order, a failing one is reported and skipped. */
public final class TooltipRegistry implements Tooltips {
    /** More than this many lines from one provider are cut, so one feature cannot flood the screen. */
    public static final int MAX_LINES_PER_PROVIDER = 12;

    private record Entry(Id owner, ShiftProvider provider) {
    }

    private final ClientThread thread;
    private final ErrorSink errors;
    private final List<Entry> providers = new ArrayList<>();

    private record Filter(Id owner, EnchantRule rule) { }
    private final List<Filter> filters = new ArrayList<>();
    private long filterRevision;

    @Override
    public Subscription filterEnchantments(Id owner, EnchantRule rule) {
        thread.check("Tooltips.filterEnchantments");
        Filter filter = new Filter(Objects.requireNonNull(owner), Objects.requireNonNull(rule));
        filters.add(filter);
        filterRevision++;
        return () -> {
            if (filters.remove(filter)) filterRevision++;
        };
    }

    public long enchantRevision() {
        return filters.isEmpty() ? 0 : filterRevision;
    }

    public java.util.Set<VanillaEnchant> hiddenEnchantments(List<String> lore, List<VanillaEnchant> vanilla) {
        thread.check("Tooltips.hiddenEnchantments");
        var hidden = new java.util.HashSet<VanillaEnchant>();
        for (Filter filter : List.copyOf(filters)) {
            Id before = CostMeter.enter(filter.owner());
            try {
                hidden.addAll(filter.rule().hide(lore, vanilla));
            } catch (RuntimeException | LinkageError | AssertionError e) {
                if (reported.add(filter.owner())) errors.report(filter.owner(), "vanilla enchantments", e);
            } finally {
                CostMeter.leave(before);
            }
        }
        return hidden;
    }

    private record Writer(Id owner, boolean needsColor, ColorRewriter rewriter) { }

    private final List<Writer> writers = new ArrayList<>();
    private final java.util.Set<Id> reported = new java.util.HashSet<>();

    public record OwnedEdit(Id owner, LoreEdit edit) { }

    public record OwnedLine(Id owner, TooltipLine line) { }

    @Experimental
    @Override
    public Subscription rewriteLore(Id owner, LoreRewriter rewriter) {
        thread.check("Tooltips.rewriteLore");
        Objects.requireNonNull(rewriter);
        Writer writer = new Writer(Objects.requireNonNull(owner), false, (item, rgb, shift) -> rewriter.edit(item, shift));
        writers.add(writer);
        return () -> writers.remove(writer);
    }

    @Experimental
    @Override
    public Subscription rewriteColored(Id owner, ColorRewriter rewriter) {
        thread.check("Tooltips.rewriteColored");
        Writer writer = new Writer(Objects.requireNonNull(owner), true, Objects.requireNonNull(rewriter));
        writers.add(writer);
        return () -> writers.remove(writer);
    }

    @Experimental
    public List<LoreEdit> loreEdits(SkyblockItem item, boolean shiftDown) {
        return loreEdits(item, shiftDown, OptionalInt.empty());
    }

    @Experimental
    public List<LoreEdit> loreEdits(SkyblockItem item, boolean shiftDown, OptionalInt color) {
        var edits = ownedEdits(item, shiftDown, color);
        return edits.isEmpty() ? List.of() : edits.stream().map(OwnedEdit::edit).toList();
    }

    @Experimental
    public List<OwnedEdit> ownedEdits(SkyblockItem item, boolean shiftDown) {
        return ownedEdits(item, shiftDown, OptionalInt.empty());
    }

    @Experimental
    public List<OwnedEdit> ownedEdits(SkyblockItem item, boolean shiftDown, OptionalInt color) {
        thread.check("Tooltips.loreEdits");
        if (writers.isEmpty()) return List.of();
        List<OwnedEdit> accepted = new ArrayList<>();
        int size = item.lore().size();
        for (Writer writer : List.copyOf(writers)) {
            if (writer.needsColor() && color.isEmpty()) continue;
            Id before = CostMeter.enter(writer.owner());
            try {
                var result = writer.rewriter().edit(item, color.orElse(0), shiftDown);
                if (result.isEmpty()) continue;
                LoreEdit edit = result.get();
                if (edit.to() > size || edit.lines().size() > 80
                        || edit.lines().stream().anyMatch(line -> line.original() >= size)
                        || accepted.stream().anyMatch(other -> other.edit().from() < edit.to() && edit.from() < other.edit().to())) {
                    if (reported.add(writer.owner())) {
                        errors.report(writer.owner(), "lore for " + item.id(),
                                new IllegalArgumentException("Invalid or overlapping lore edit"));
                    }
                    continue;
                }
                accepted.add(new OwnedEdit(writer.owner(), edit));
            } catch (RuntimeException | LinkageError | AssertionError e) {
                if (reported.add(writer.owner())) errors.report(writer.owner(), "lore for " + item.id(), e);
            } finally {
                CostMeter.leave(before);
            }
        }
        accepted.sort(java.util.Comparator.comparingInt((OwnedEdit e) -> e.edit().from())
                .thenComparingInt(e -> e.edit().to()));
        return List.copyOf(accepted);
    }

    private record MenuEntry(Id owner, MenuProvider provider) {}
    private record FilterEntry(Id owner, MenuFilter filter) {}
    private final List<FilterEntry> menuFilters = new ArrayList<>();

    @Override
    public Subscription hideMenu(Id owner, MenuFilter filter) {
        thread.check("Tooltips.hideMenu");
        var entry = new FilterEntry(Objects.requireNonNull(owner), Objects.requireNonNull(filter));
        menuFilters.add(entry);
        return () -> menuFilters.remove(entry);
    }

    public boolean hideMenuTooltip(Menu menu, int slot, String itemPath) {
        if (slot < 0 || slot >= menu.slots()) return false;
        for (int i = 0; i < menuFilters.size(); i++) {
            var entry = menuFilters.get(i);
            Id before = CostMeter.enter(entry.owner());
            try {
                if (entry.filter().hide(menu, slot, itemPath)) return true;
            } catch (RuntimeException | LinkageError | AssertionError e) {
                if (reported.add(entry.owner())) errors.report(entry.owner(), "menu tooltip filter", e);
            } finally {
                CostMeter.leave(before);
            }
        }
        return false;
    }

    private final List<MenuEntry> menuProviders = new ArrayList<>();

    @Override
    public Subscription addMenu(Id owner, MenuProvider provider) {
        thread.check("Tooltips.addMenu");
        var entry = new MenuEntry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        menuProviders.add(entry);
        return () -> menuProviders.remove(entry);
    }

    /** The lines of every writer, those at the same place in the order the writers were added. */
    public List<MenuLine> menuLines(Menu menu, MenuItem item) {
        thread.check("Tooltips.menuLines");
        if (menuProviders.isEmpty()) return List.of();
        List<MenuLine> found = List.of();
        // A copy: reporting an error can switch the feature off, which removes its provider here.
        for (var entry : List.copyOf(menuProviders)) {
            Id before = CostMeter.enter(entry.owner());
            try {
                var lines = entry.provider().lines(menu, item);
                if (lines.isEmpty()) continue;
                int last = -1;
                for (var line : lines) {
                    if (line.after() < last || line.after() >= item.lore().size() || line.line() == null) {
                        throw new IllegalArgumentException("Invalid menu tooltip index");
                    }
                    last = line.after();
                }
                if (lines.size() > MAX_LINES_PER_PROVIDER) continue;
                if (found.isEmpty()) {
                    found = lines;
                } else {
                    var both = new ArrayList<>(found);
                    both.addAll(lines);
                    both.sort(java.util.Comparator.comparingInt(MenuLine::after));
                    found = both;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                if (reported.add(entry.owner())) errors.report(entry.owner(), "menu tooltip", e);
            } finally {
                CostMeter.leave(before);
            }
        }
        return found;
    }

    private record LoreFilterEntry(Id owner, MenuLoreFilter filter) {}
    private final List<LoreFilterEntry> loreFilters = new ArrayList<>();

    @Override
    public Subscription hideMenuLore(Id owner, MenuLoreFilter filter) {
        thread.check("Tooltips.hideMenuLore");
        var entry = new LoreFilterEntry(Objects.requireNonNull(owner), Objects.requireNonNull(filter));
        loreFilters.add(entry);
        return () -> loreFilters.remove(entry);
    }

    /** The lore lines any filter leaves out. */
    public java.util.BitSet hiddenLore(Menu menu, MenuItem item) {
        thread.check("Tooltips.hiddenLore");
        var all = new java.util.BitSet();
        if (loreFilters.isEmpty()) return all;
        for (var entry : List.copyOf(loreFilters)) {
            Id before = CostMeter.enter(entry.owner());
            try {
                var hidden = entry.filter().hidden(menu, item);
                if (hidden.length() > item.lore().size()) throw new IllegalArgumentException("Invalid menu lore index");
                all.or(hidden);
            } catch (RuntimeException | LinkageError | AssertionError e) {
                if (reported.add(entry.owner())) errors.report(entry.owner(), "menu lore filter", e);
            } finally {
                CostMeter.leave(before);
            }
        }
        return all;
    }

    /** A comparison longer than this is cut. */
    public static final int MAX_COMPARISON = 48;

    private record CompareEntry(Id owner, Comparer comparer) { }

    private final List<CompareEntry> comparers = new ArrayList<>();

    @Experimental
    @Override
    public Subscription compare(Id owner, Comparer comparer) {
        thread.check("Tooltips.compare");
        var entry = new CompareEntry(Objects.requireNonNull(owner), Objects.requireNonNull(comparer));
        comparers.add(entry);
        return () -> comparers.remove(entry);
    }

    /** What stands in place of the lore while the compare key is held; empty for the usual tooltip. */
    @Experimental
    public List<LoreLine> comparison(SkyblockItem item) {
        thread.check("Tooltips.comparison");
        if (comparers.isEmpty()) return List.of();
        // A copy: reporting an error can switch the feature off, which removes its entry here.
        for (var entry : List.copyOf(comparers)) {
            Id before = CostMeter.enter(entry.owner());
            try {
                var lines = entry.comparer().lines(item);
                if (lines.stream().anyMatch(line -> line.original() >= 0)) {
                    throw new IllegalArgumentException("A comparison has text of its own only");
                }
                if (!lines.isEmpty()) return lines.size() <= MAX_COMPARISON ? lines : lines.subList(0, MAX_COMPARISON);
            } catch (RuntimeException | LinkageError | AssertionError e) {
                if (reported.add(entry.owner())) errors.report(entry.owner(), "comparison of " + item.id(), e);
            } finally {
                CostMeter.leave(before);
            }
        }
        return List.of();
    }

    private record PriceEntry(Id owner, PriceProvider provider) { }

    private final List<PriceEntry> priced = new ArrayList<>();
    /**
     * What a tooltip walks, or null after a change. The game asks every frame of a hover, and a copy is needed:
     * reporting an error can switch the feature off, which removes its provider meanwhile.
     */
    private List<Entry> asked;
    private List<PriceEntry> askedPrices;
    private java.util.Set<Id> pricedBy = java.util.Set.of();

    @Experimental
    @Override
    public Subscription addPrice(Id owner, PriceProvider provider) {
        thread.check("Tooltips.addPrice");
        PriceEntry entry = new PriceEntry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        priced.add(entry);
        askedPrices = null;
        return () -> {
            priced.remove(entry);
            askedPrices = null;
        };
    }

    /** The one price card of this item: the first estimate, else the first card. */
    @Experimental
    public Optional<PriceCard> priceCard(SkyblockItem item) {
        thread.check("Tooltips.priceCard");
        Optional<PriceCard> found = Optional.empty();
        for (PriceEntry entry : prices()) {
            Id before = CostMeter.enter(entry.owner());
            try {
                var card = entry.provider().card(item);
                if (card.isPresent() && card.get().estimate()) {
                    return card;
                }
                if (found.isEmpty()) {
                    found = card;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "price for " + item.id(), e);
            } finally {
                CostMeter.leave(before);
            }
        }
        return found;
    }

    private List<PriceEntry> prices() {
        if (askedPrices == null) {
            askedPrices = List.copyOf(priced);
            pricedBy = askedPrices.stream().map(PriceEntry::owner).collect(java.util.stream.Collectors.toSet());
        }
        return askedPrices;
    }

    @Experimental
    public List<OwnedLine> ownedLinesBesideCard(SkyblockItem item, boolean shiftDown) {
        if (providers.isEmpty()) return List.of();
        prices();
        return collect(item.id(), pricedBy, provider -> provider.lines(item, shiftDown));
    }

    public TooltipRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = Objects.requireNonNull(thread);
        this.errors = Objects.requireNonNull(errors);
    }

    @Override
    public Subscription add(Id owner, Provider provider) {
        Objects.requireNonNull(provider);
        return addWithShift(owner, (item, shiftDown) -> provider.lines(item));
    }

    @Override
    public Subscription addWithShift(Id owner, ShiftProvider provider) {
        thread.check("Tooltips.add");
        Entry entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        providers.add(entry);
        asked = null;
        return () -> {
            providers.remove(entry);
            asked = null;
        };
    }

    /** Every provider's lines for this item, in order. Call on the client thread. */
    public List<TooltipLine> lines(SkyblockItem item) {
        return lines(item, false);
    }

    public List<TooltipLine> lines(SkyblockItem item, boolean shiftDown) {
        return plain(ownedLines(item, shiftDown));
    }

    public List<OwnedLine> ownedLines(SkyblockItem item, boolean shiftDown) {
        if (providers.isEmpty()) return List.of();
        return collect(item.id(), java.util.Set.of(), provider -> provider.lines(item, shiftDown));
    }

    public List<TooltipLine> iconLines(List<String> lore, boolean shiftDown) {
        return plain(ownedIconLines(lore, shiftDown));
    }

    public List<OwnedLine> ownedIconLines(List<String> lore, boolean shiftDown) {
        if (providers.isEmpty()) return List.of();
        return collect("menu icon", java.util.Set.of(), provider -> provider.iconLines(lore, shiftDown));
    }

    private static List<TooltipLine> plain(List<OwnedLine> lines) {
        if (lines.isEmpty()) return List.of();
        var result = new ArrayList<TooltipLine>(lines.size());
        for (var line : lines) result.add(line.line());
        return result;
    }

    private List<OwnedLine> collect(String label, java.util.Set<Id> without,
                                      java.util.function.Function<ShiftProvider, List<TooltipLine>> read) {
        List<OwnedLine> lines = new ArrayList<>();
        if (asked == null) asked = List.copyOf(providers);
        for (Entry entry : asked) {
            if (without.contains(entry.owner())) {
                continue;
            }
            Id before = CostMeter.enter(entry.owner());
            try {
                List<TooltipLine> added = read.apply(entry.provider());
                if (added != null) {
                    int count = Math.min(added.size(), MAX_LINES_PER_PROVIDER);
                    // By index: a sublist would allocate for every provider without lines, which is nearly all of them.
                    for (int i = 0; i < count; i++) lines.add(new OwnedLine(entry.owner(), added.get(i)));
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "tooltip for " + label, e);
            } finally {
                CostMeter.leave(before);
            }
        }
        return lines;
    }

    public boolean isEmpty() {
        return comparers.isEmpty() && filters.isEmpty() && loreFilters.isEmpty() && menuProviders.isEmpty() && providers.isEmpty() && writers.isEmpty() && priced.isEmpty();
    }
}
