package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.item.LoreEdit;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.PriceCard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** The {@link Tooltips} service: asks each provider in order, a failing one is reported and skipped. */
public final class TooltipRegistry implements Tooltips {
    /** More than this many lines from one provider are cut, so one feature cannot flood the screen. */
    public static final int MAX_LINES_PER_PROVIDER = 12;

    private record Entry(Id owner, ShiftProvider provider) {
    }

    private final ClientThread thread;
    private final ErrorSink errors;
    private final List<Entry> providers = new ArrayList<>();

    private record Writer(Id owner, LoreRewriter rewriter) { }

    private final List<Writer> writers = new ArrayList<>();
    private final java.util.Set<Id> reported = new java.util.HashSet<>();

    @Experimental
    @Override
    public Subscription rewriteLore(Id owner, LoreRewriter rewriter) {
        thread.check("Tooltips.rewriteLore");
        Writer writer = new Writer(Objects.requireNonNull(owner), Objects.requireNonNull(rewriter));
        writers.add(writer);
        return () -> writers.remove(writer);
    }

    @Experimental
    public List<LoreEdit> loreEdits(SkyblockItem item, boolean shiftDown) {
        thread.check("Tooltips.loreEdits");
        if (writers.isEmpty()) return List.of();
        List<LoreEdit> accepted = new ArrayList<>();
        int size = item.lore().size();
        for (Writer writer : List.copyOf(writers)) {
            try {
                var result = writer.rewriter().edit(item, shiftDown);
                if (result.isEmpty()) continue;
                LoreEdit edit = result.get();
                if (edit.to() > size || edit.lines().size() > 80
                        || edit.lines().stream().anyMatch(line -> line.original() >= size)
                        || accepted.stream().anyMatch(other -> other.from() < edit.to() && edit.from() < other.to())) {
                    if (reported.add(writer.owner())) {
                        errors.report(writer.owner(), "lore for " + item.id(),
                                new IllegalArgumentException("Invalid or overlapping lore edit"));
                    }
                    continue;
                }
                accepted.add(edit);
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(writer.owner(), "lore for " + item.id(), e);
            }
        }
        accepted.sort(java.util.Comparator.comparingInt(LoreEdit::from).thenComparingInt(LoreEdit::to));
        return List.copyOf(accepted);
    }

    private record PriceEntry(Id owner, PriceProvider provider) { }

    private final List<PriceEntry> priced = new ArrayList<>();

    @Experimental
    @Override
    public Subscription addPrice(Id owner, PriceProvider provider) {
        thread.check("Tooltips.addPrice");
        PriceEntry entry = new PriceEntry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        priced.add(entry);
        return () -> priced.remove(entry);
    }

    /** The one price card of this item: the first estimate, else the first card. */
    @Experimental
    public Optional<PriceCard> priceCard(SkyblockItem item) {
        thread.check("Tooltips.priceCard");
        Optional<PriceCard> found = Optional.empty();
        for (PriceEntry entry : List.copyOf(priced)) {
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
            }
        }
        return found;
    }

    /** The lines beside a price card: as {@link #lines(SkyblockItem, boolean)} without the owners of cards. */
    @Experimental
    public List<TooltipLine> linesBesideCard(SkyblockItem item, boolean shiftDown) {
        var owners = priced.stream().map(PriceEntry::owner).collect(java.util.stream.Collectors.toSet());
        return collect(item.id(), owners, provider -> provider.lines(item, shiftDown));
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
        return () -> providers.remove(entry);
    }

    /** Every provider's lines for this item, in order. Call on the client thread. */
    public List<TooltipLine> lines(SkyblockItem item) {
        return lines(item, false);
    }

    public List<TooltipLine> lines(SkyblockItem item, boolean shiftDown) {
        return collect(item.id(), java.util.Set.of(), provider -> provider.lines(item, shiftDown));
    }

    public List<TooltipLine> iconLines(List<String> lore, boolean shiftDown) {
        return collect("menu icon", java.util.Set.of(), provider -> provider.iconLines(lore, shiftDown));
    }

    private List<TooltipLine> collect(String label, java.util.Set<Id> without,
                                      java.util.function.Function<ShiftProvider, List<TooltipLine>> read) {
        if (providers.isEmpty()) {
            return List.of();
        }
        List<TooltipLine> lines = new ArrayList<>();
        for (Entry entry : List.copyOf(providers)) {
            if (without.contains(entry.owner())) {
                continue;
            }
            try {
                List<TooltipLine> added = read.apply(entry.provider());
                if (added != null) {
                    lines.addAll(added.size() > MAX_LINES_PER_PROVIDER ? added.subList(0, MAX_LINES_PER_PROVIDER) : added);
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "tooltip for " + label, e);
            }
        }
        return lines;
    }

    public boolean isEmpty() {
        return providers.isEmpty() && writers.isEmpty() && priced.isEmpty();
    }
}
