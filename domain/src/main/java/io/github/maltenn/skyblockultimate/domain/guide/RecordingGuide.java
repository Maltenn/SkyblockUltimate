package io.github.maltenn.skyblockultimate.domain.guide;

import static io.github.maltenn.skyblockultimate.api.item.CityProjectPatterns.*;

import io.github.maltenn.skyblockultimate.domain.text.FactoryCatalog;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.actionbar.ActionBarState;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.menu.ProgressState;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The guided recording checklist: every pattern in the catalogue that no live recording has
 * confirmed yet and that a recording can tick, with what to do for it in game. It is built from the
 * catalogue, so a new pattern joins the list by itself and a verified one leaves it. Patterns that
 * one action shows are one {@link Step}, which is what the player sees.
 *
 * <p>Facts seen while recording tick items off the same way the coverage test counts them: sidebar
 * patterns against sidebar lines, tab patterns against tab entries and widget names, menu patterns
 * against menu titles, chat patterns against chat lines. Guidance only: the player goes there; the
 * mod never clicks or sends anything.
 */
public final class RecordingGuide {
    /** One thing to capture. {@code optional} items may not exist for every player. */
    public record Item(Id key, String area, String hint, boolean optional, boolean done) {
    }

    /** One thing to do. {@code seen} of its {@code parts} patterns are ticked off. */
    public record Step(String area, String hint, String detail, boolean optional, int seen, int parts) {
        public boolean done() {
            return seen == parts;
        }
    }

    private final PatternCatalog catalog;
    private int factory = -1;
    /** The open menu whose lore {@link ProgressState} reads. */
    private int progress = -1;
    private final Map<Id, Item> items = new LinkedHashMap<>();
    private final Map<Id, TextPattern> patterns = new LinkedHashMap<>();
    /** Never asked for: a recording outside this repository already has them. */
    private final Set<String> recorded;
    private Set<Id> before;
    private int read;

    public RecordingGuide(PatternCatalog catalog, Collection<Id> alreadySeen) {
        this(catalog, alreadySeen, Set.of());
    }

    /** @param recorded keys left out of the list, see {@code LiveEvidence.recorded()} */
    public RecordingGuide(PatternCatalog catalog, Collection<Id> alreadySeen, Set<String> recorded) {
        this.catalog = catalog;
        this.recorded = recorded;
        this.before = Set.copyOf(alreadySeen);
        read();
    }

    /** Adds what joined the catalogue since: commands and features bring their patterns after the guide is made. */
    private void read() {
        if (read == catalog.entries().size()) return;
        read = catalog.entries().size();
        for (PatternCatalog.Entry entry : catalog.entries()) {
            if (entry.confidence() == Confidence.VERIFIED || items.containsKey(entry.declared().key())) {
                continue;
            }
            Id key = entry.declared().key();
            if (key.value().equals("sidebar.area")) {
                continue; // Legacy icon-only line. Current areas follow the clock.
            }
            if (key.value().startsWith("mob.")) {
                continue; // Entity snapshots depend on a mob feature and are not ordinary guide captures.
            }
            if (recorded.contains(key.value())) {
                continue;
            }
            if (!Hints.reachable(key.value())) {
                continue; // Item lore, name tags, buttons: accept() never looks there, so it could never tick.
            }
            patterns.put(key, entry.declared());
            Hints.Hint hint = Hints.of(key.value(), entry.declared().examples());
            items.put(key, new Item(key, hint.area(), hint.text(), hint.optional(), before.contains(key)));
        }
    }

    /** Every item, in catalogue order. */
    public List<Item> items() {
        read();
        return List.copyOf(items.values());
    }

    /** Items still to capture, required ones first. */
    public List<Item> remaining() {
        read();
        List<Item> out = new ArrayList<>();
        items.values().stream().filter(i -> !i.done() && !i.optional()).forEach(out::add);
        items.values().stream().filter(i -> !i.done() && i.optional()).forEach(out::add);
        return out;
    }

    /** What the player can do, easy things first: new steps, then half-seen ones, then optional ones. */
    public List<Step> steps() {
        read();
        Map<Hints.Hint, int[]> counts = new LinkedHashMap<>();
        for (Item item : items.values()) {
            int[] count = counts.computeIfAbsent(hint(item), h -> new int[2]);
            if (item.done()) count[0]++;
            count[1]++;
        }
        return counts.entrySet().stream()
                .sorted(Comparator.comparing((Map.Entry<Hints.Hint, int[]> e) -> e.getKey().optional())
                        .thenComparing(e -> e.getValue()[0] > 0)
                        .thenComparing(e -> e.getKey().order()))
                .map(e -> step(e.getKey(), e.getValue())).toList();
    }

    /** The step an item belongs to, as it stands now. */
    public Step step(Item item) {
        Hints.Hint hint = hint(item);
        int[] count = new int[2];
        for (Item other : items.values()) {
            if (!hint(other).equals(hint)) continue;
            if (other.done()) count[0]++;
            count[1]++;
        }
        return step(hint, count);
    }

    private static Step step(Hints.Hint hint, int[] count) {
        return new Step(hint.area(), hint.text(), hint.detail(), hint.optional(), count[0], count[1]);
    }

    private Hints.Hint hint(Item item) {
        return Hints.of(item.key().value(), patterns.get(item.key()).examples());
    }

    /** Patterns that could tick but have no line in {@code recording-hints.tsv}; a test keeps this empty. */
    public List<Id> withoutHint() {
        read();
        return items.keySet().stream().filter(key -> !Hints.known(key.value())).toList();
    }

    /** Keys ticked off so far, to save between sessions. */
    public List<Id> seen() {
        read();
        // A tick whose pattern has not joined the catalogue yet stays saved, or the next save would forget it.
        return Stream.concat(items.values().stream().filter(Item::done).map(Item::key),
                before.stream().filter(key -> !items.containsKey(key)).sorted(Comparator.comparing(Id::value))).toList();
    }

    public int total() {
        read();
        return items.size();
    }

    /** Marks every item as not seen again, also those whose pattern joins the catalogue later. */
    public void reset() {
        before = Set.of();
        items.replaceAll((key, item) -> new Item(key, item.area(), item.hint(), item.optional(), false));
    }

    /**
     * Ticks off the items a fact contains.
     *
     * @param ticked called with each item that was just ticked off
     * @return true if anything was ticked off
     */
    public boolean accept(Fact fact, Consumer<Item> ticked) {
        read();
        List<String> texts = new ArrayList<>();
        String prefix;
        switch (fact) {
            case Facts.Scoreboard board -> {
                prefix = "sidebar.";
                board.lines().forEach(line -> texts.add(clean(line)));
            }
            case Facts.TabList list -> {
                prefix = "tab.";
                for (GameText entry : list.entries()) {
                    String text = clean(entry);
                    texts.add(text);
                    int colon = text.indexOf(':');
                    if (colon > 0) {
                        texts.add(text.substring(0, colon).strip());
                    }
                }
            }
            case Facts.MenuOpened opened -> {
                prefix = "menu.";
                String title = clean(opened.title());
                texts.add(title);
                factory = FactoryCatalog.matches(catalog, title)
                        ? opened.containerId() : -1;
                progress = MenuTypes.recognise(catalog, title).filter(m -> ProgressState.TYPES.contains(m.type())).isPresent()
                        ? opened.containerId() : -1;
            }
            case Facts.MenuClosed ignored -> {
                factory = -1;
                progress = -1;
                return false;
            }
            case Facts.MenuContents contents -> {
                if (contents.items().stream().anyMatch(slot -> slot.slot() == 4 && !slot.lore().isEmpty()
                        && catalog.compiled(PROJECT).matcher(clean(slot.lore().getFirst())).matches())) {
                    return project(contents, ticked);
                }
                boolean shows = progress >= 0 && progress == contents.containerId();
                if (!shows && (factory < 0 || factory != contents.containerId())) return false;
                prefix = shows ? "lore.progress." : "lore.chocolate_factory.";
                for (var slot : contents.items()) {
                    for (var line : slot.lore()) texts.add(clean(line));
                }
            }
            case Facts.Chat line -> {
                if (line.actionBar()) {
                    prefix = "actionbar.";
                    texts.addAll(ActionBarState.segments(line.text().plain()));
                } else {
                    prefix = "chat.";
                    texts.add(line.text().plain());
                }
            }
            default -> {
                return false;
            }
        }
        boolean any = false;
        for (Map.Entry<Id, Item> e : items.entrySet()) {
            Item item = e.getValue();
            if (item.done() || !item.key().value().startsWith(prefix)) {
                continue;
            }
            Pattern pattern = catalog.compiled(patterns.get(item.key()));
            List<String> candidates = texts;
            if (fact instanceof Facts.Scoreboard board && item.key().value().equals("sidebar.profile_mode")) {
                candidates = new ArrayList<>(texts);
                candidates.add(clean(board.title()));
            }
            for (String text : candidates) {
                if (!text.isEmpty() && pattern.matcher(text).matches()) {
                    Item done = new Item(item.key(), item.area(), item.hint(), item.optional(), true);
                    e.setValue(done);
                    ticked.accept(done);
                    any = true;
                    break;
                }
            }
        }
        return any;
    }

    private boolean project(Facts.MenuContents contents, Consumer<Item> ticked) {
        boolean found = mark(PROJECT, ticked);
        for (var slot : contents.items()) {
            boolean open = catalog.compiled(OPEN).matcher(clean(slot.name())).matches();
            if (open) found |= mark(OPEN, ticked);
            if (slot.lore().isEmpty()) continue;
            String last = clean(slot.lore().getLast());
            if (catalog.compiled(READY).matcher(last).matches()) found |= mark(READY, ticked);
            if (catalog.compiled(COMPLETE).matcher(last).matches()) found |= mark(COMPLETE, ticked);
            boolean costs = false;
            for (var line : slot.lore()) {
                String text = clean(line);
                var again = catalog.compiled(AGAIN).matcher(text);
                if (again.matches()) {
                    found |= mark(AGAIN, ticked);
                    String time = again.group("time");
                    if (catalog.compiled(SOON).matcher(time).matches()) found |= mark(SOON, ticked);
                    if (!time.isBlank() && catalog.compiled(TIME).matcher(time).matches()) found |= mark(TIME, ticked);
                }
                if (!open) continue;
                var header = catalog.compiled(HEADER).matcher(text);
                if (header.matches()) {
                    found |= mark(HEADER, ticked);
                    text = header.group("inline");
                    costs = text == null;
                    if (costs) continue;
                } else if (!costs) continue;
                if (text.isBlank()) costs = false;
                var material = catalog.compiled(COST).matcher(text);
                if (material.matches()) {
                    found |= mark(COST, ticked);
                    if (catalog.compiled(BITS).matcher(material.group("name")).matches()) found |= mark(BITS, ticked);
                }
            }
        }
        return found;
    }

    private boolean mark(TextPattern pattern, Consumer<Item> ticked) {
        Item item = items.get(pattern.key());
        if (item == null || item.done()) return false;
        var done = new Item(item.key(), item.area(), item.hint(), item.optional(), true);
        items.put(item.key(), done);
        ticked.accept(done);
        return true;
    }

    private static String clean(GameText text) {
        return CleanText.clean(text.plain()).strip();
    }
}
