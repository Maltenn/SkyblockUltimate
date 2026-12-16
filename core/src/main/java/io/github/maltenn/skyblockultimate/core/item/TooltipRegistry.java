package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The {@link Tooltips} service: asks each provider in order, a failing one is reported and skipped. */
public final class TooltipRegistry implements Tooltips {
    /** More than this many lines from one provider are cut, so one feature cannot flood the screen. */
    public static final int MAX_LINES_PER_PROVIDER = 12;

    private record Entry(Id owner, ShiftProvider provider) {
    }

    private final ClientThread thread;
    private final ErrorSink errors;
    private final List<Entry> providers = new ArrayList<>();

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
        return collect(item.id(), provider -> provider.lines(item, shiftDown));
    }

    public List<TooltipLine> iconLines(List<String> lore, boolean shiftDown) {
        return collect("menu icon", provider -> provider.iconLines(lore, shiftDown));
    }

    private List<TooltipLine> collect(String label, java.util.function.Function<ShiftProvider, List<TooltipLine>> read) {
        if (providers.isEmpty()) {
            return List.of();
        }
        List<TooltipLine> lines = new ArrayList<>();
        for (Entry entry : List.copyOf(providers)) {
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
        return providers.isEmpty();
    }
}
