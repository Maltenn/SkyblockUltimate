package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.*;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.AuctionComparePatterns.SEARCH_TITLE;
import static io.github.maltenn.skyblockultimate.features.items.SignLayout.LINE_CHARS;

@RegisterFeature(id = "items.ah_search")
public final class AuctionSearch implements Feature {
    private static final String PREFIX = "items.ah_search.";
    public static final Setting<Boolean> SIGN = Setting.toggle(PREFIX + "sign", true);
    public static final Setting<Boolean> PREFILL = Setting.toggle(PREFIX + "prefill", true);
    public static final Setting<Boolean> SHORTHAND = Setting.toggle(PREFIX + "shorthand", true);
    public static final Setting<Boolean> NAMES = Setting.toggle(PREFIX + "names", true);
    public static final Setting<Boolean> PRICES = Setting.toggle(PREFIX + "prices", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Long> PANEL_ROWS = Setting.wholeNumber(PREFIX + "panel_rows", 6, 1, 9);
    public static final Setting<Boolean> COMMANDS = Setting.toggle(PREFIX + "commands", true);
    public static final Setting<Long> HISTORY = Setting.wholeNumber(PREFIX + "history", 8, 0, 20);
    public static final Setting<String> SAVED = Setting.text(PREFIX + "saved", "");
    public static final Setting<String> RECENT = Setting.text(PREFIX + "recent", "");

    private Settings settings;
    private Prices prices;
    private InstantSource clock;
    private Triggers triggers;
    private ValuePublisher<String> last;
    private ValuePublisher<Long> count;
    private static final AcrossWarps<GuardCount> COUNTS = new AcrossWarps<>(GuardCount::new);
    private GuardCount session;
    private SearchBook book;
    private final LinkedHashMap<String, String> learned = new LinkedHashMap<>();
    private boolean auctionOpen;
    private Instant closed, drafted;
    private String draft = "";
    private String offered;
    private Input previous;
    private Optional<Hint> answer;
    private String panelTitle;
    private Element card;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        session = COUNTS.of(values);
        last = context.own(values.publish(ValueKey.of("items.ah_search_last", String.class)));
        count = context.own(values.publish(ValueKey.of("items.ah_search_count", Long.class)));
        count.set(0L);
        refresh();
        for (Setting<?> setting : List.of(SIGN, PREFILL, SHORTHAND, NAMES, PRICES, PANEL,
                PANEL_ROWS, COMMANDS, HISTORY, SAVED, RECENT)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.on(MenuChanged.class, this::menu);
        context.on(InventorySnapshot.class, event ->
                event.slots().values().forEach(item -> learn(item.id(), item.name())));
        context.on(PricesUpdated.class, ignored -> {
            card = null;
            previous = null;
        });
        context.own(context.service(TextInputs.class).add(context.featureId(), this::hint));
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
        CommandCompletions commands;
        try {
            commands = context.service(CommandCompletions.class);
        } catch (IllegalStateException absent) {
            return;
        }
        context.own(commands.register("ahs", this::complete));
        context.own(commands.register("auctionsearch", this::complete));
    }

    private void refresh() {
        book = new SearchBook(settings.get(SAVED), settings.get(RECENT));
        if (!settings.get(NAMES)) learned.clear();
        if (!settings.get(SIGN)) draft = "";
        card = null;
        previous = null;
        offered = null;
    }

    private void learn(String id, String display) {
        if (!settings.get(NAMES)) return;
        String name = prices.idForName(display).filter(id::equals).isPresent()
                ? display : prices.nameForId(id).orElse("");
        name = SearchBook.plain(name);
        if (name.isEmpty() || name.equals(learned.get(id))) return;
        learned.put(id, name);
        if (learned.size() > 3000) learned.pollFirstEntry();
        previous = null;
    }

    private static boolean auction(Menu menu) {
        return menu.type().equals("auction_house") || menu.type().equals("auctions_browser")
                || SEARCH_TITLE.compiled().matcher(menu.title()).matches();
    }

    private void menu(MenuChanged event) {
        // The sign's first hint can precede the browser close by one tick.
        auctionOpen = event.menu().filter(AuctionSearch::auction).isPresent();
        closed = event.menu().isEmpty() && event.previous().filter(AuctionSearch::auction).isPresent()
                ? clock.instant() : null;
        event.menu().ifPresent(menu -> {
            for (MenuItem item : menu.items()) item.skyblockId().ifPresent(id -> learn(id, item.name()));
            if (event.opened()) {
                var match = SEARCH_TITLE.compiled().matcher(menu.title());
                if (match.matches()) remember(match.group("term"), !menu.title().endsWith("\""));
                draft = "";
                previous = null;
                offered = null;
            }
        });
    }

    private void remember(String term, boolean truncated) {
        int limit = settings.get(HISTORY).intValue();
        if (limit == 0) return;
        if (truncated) {
            if (!draft.regionMatches(true, 0, term, 0, term.length())
                    || clock.instant().isAfter(drafted.plusSeconds(10))) return;
            term = draft;
        }
        term = term.strip();
        if (term.length() >= 2 && term.startsWith("\"") && term.endsWith("\"")) {
            term = term.substring(1, term.length() - 1);
        }
        SearchBook updated = book.remember(term, limit);
        if (updated == book) return;
        String query = updated.recent().getFirst();
        if (!updated.equals(book)) settings.set(RECENT, updated.formatRecent());
        last.set(query);
        count.set(++session.count);
        Map<String, Object> fields = new HashMap<>();
        fields.put("query", query);
        fields.put("source", truncated ? "sign" : "title");
        prices.idForName(query).ifPresent(id -> {
            fields.put("item_id", id);
            prices.lowestBin(id).ifPresent(bin -> fields.put("lowest_bin", bin));
        });
        triggers.fire(Id.of("items.ah_search_done"), fields);
    }

    private Optional<Hint> hint(Input input) {
        if (input.kind() != Kind.SIGN || !settings.get(SIGN)) return Optional.empty();
        Instant now = clock.instant();
        if (!auctionOpen && (closed == null || now.isAfter(closed.plusSeconds(3)))) return Optional.empty();
        SignLayout layout = SignLayout.read(input.lines());
        if (!layout.isSearch()) return Optional.empty();
        draft = layout.query();
        drafted = now;
        if (!input.equals(previous)) {
            answer = suggest(layout, input);
            previous = input;
        }
        return answer;
    }

    private Optional<Hint> suggest(SignLayout layout, Input input) {
        if (input.line() < 0 || input.line() >= layout.queryLines()) return Optional.empty();
        String text = input.text().strip();
        if (input.line() == 1) {
            String first = input.lines().getFirst();
            if (offered != null && continues(layout, offered, first)) {
                return offer(layout, offered, "", "", Tone.NEUTRAL, input);
            }
            for (var entry : book.numbered()) {
                if (continues(layout, entry.text(), first)) {
                    return offer(layout, entry.text(), "", "", Tone.NEUTRAL, input);
                }
            }
            return priceHint(layout.query());
        }
        if (text.isEmpty()) {
            var entries = book.numbered();
            if (!settings.get(PREFILL) || entries.isEmpty()) return Optional.empty();
            return offer(layout, entries.getFirst().text(), "", "", Tone.INFO, input);
        }
        if (text.length() == 2 && text.startsWith("#") && "123456789".contains(text.substring(1))) {
            return book.best(text, List.of()).stream().findFirst()
                    .flatMap(e -> offer(layout, e.text(), text + " ", "", Tone.ACCENT, input));
        }
        if (settings.get(SHORTHAND)) {
            String expanded = SearchShorthand.expand(text);
            if (!expanded.equals(text)) return offer(layout, expanded, "", "", Tone.NEUTRAL, input);
        }
        if (prices.idForName(layout.query()).isPresent()) return priceHint(layout.query());
        if (offered != null && continues(layout, offered, text)) return Optional.empty();
        return book.best(text, learned.values()).stream().filter(e -> !e.text().equalsIgnoreCase(text))
                .findFirst().flatMap(e -> offer(layout, e.text(), "", switch (e.source()) {
                    case SAVED -> " · saved";
                    case RECENT -> " · recent";
                    case NAME -> "";
                }, Tone.NEUTRAL, input));
    }

    private static boolean continues(SignLayout layout, String query, String first) {
        var parts = layout.split(query, LINE_CHARS);
        return !parts.rest().isEmpty() && parts.first().equals(first);
    }

    private Optional<Hint> offer(SignLayout layout, String query, String prefix, String source,
                                 Tone tone, Input input) {
        query = SearchBook.plain(query);
        var parts = layout.split(query, LINE_CHARS);
        boolean first = input.line() == 0;
        String replacement = first ? parts.first() : parts.rest();
        offered = query;
        if (replacement.isEmpty() || replacement.equals(input.text())) return priceHint(layout.query());
        String suffix = first && !parts.rest().isEmpty() ? " · continues on line 2"
                : parts.shortened() ? " · shortened" : "";
        String label = "Enter: " + prefix + query + source + price(query).map(p -> " · " + p).orElse("");
        return Optional.of(new Hint(cut(label, 80 - suffix.length()) + suffix, tone, Optional.of(replacement)));
    }

    private static String cut(String s, int max) {
        return s.substring(0, Math.min(s.length(), max));
    }

    private Optional<String> price(String query) {
        if (!settings.get(PRICES)) return Optional.empty();
        return prices.idForName(query).flatMap(id -> prices.lowestBin(id).stream()
                .mapToObj(bin -> "lowest BIN " + Format.coins(bin)).findFirst());
    }

    private Optional<Hint> priceHint(String query) {
        return price(query).map(p -> new Hint(cut(SearchBook.plain(query) + " · " + p, 80),
                Tone.INFO, Optional.empty()));
    }

    private Element panel(MenuContents contents) {
        var menu = contents.menu().filter(AuctionSearch::auction);
        if (!settings.get(PANEL) || menu.isEmpty()) return Element.EMPTY;
        String title = menu.get().title();
        if (card != null && title.equals(panelTitle)) return card;
        var entries = book.numbered();
        if (entries.isEmpty()) return Element.EMPTY;
        var match = SEARCH_TITLE.compiled().matcher(title);
        String term = match.matches() ? match.group("term") : "";
        List<Element> rows = new ArrayList<>();
        int n = 0;
        for (var entry : entries) {
            if (n == settings.get(PANEL_ROWS)) break;
            Tone tone = term.equalsIgnoreCase(entry.text()) ? Tone.SUCCESS
                    : entry.source() == SearchBook.Source.SAVED ? Tone.ACCENT : Tone.NEUTRAL;
            rows.add(Ui.row("#" + ++n + " " + entry.text(), price(entry.text()).orElse(""), tone));
        }
        rows.add(Ui.hint("Type #1-#" + n + " in the search sign"));
        panelTitle = title;
        card = Ui.card(Ui.header(null, "Searches", Ui.value(term, Tone.NEUTRAL)), rows);
        return card;
    }

    private List<Completion> complete(CompletionQuery query) {
        if (!settings.get(COMMANDS) || query.argIndex() != query.previousArgs().size()) return List.of();
        List<Completion> results = new ArrayList<>();
        candidates:
        for (var entry : book.entries(learned.values())) {
            String text = entry.text();
            for (String word : query.previousArgs()) {
                int space = text.indexOf(' ');
                if (space != word.length() || !text.regionMatches(true, 0, word, 0, space)) continue candidates;
                text = text.substring(space + 1).stripLeading();
            }
            results.add(switch (entry.source()) {
                case SAVED -> new Completion(text, Optional.of("Saved"), 3, false);
                case RECENT -> new Completion(text, Optional.of("Recent"), 2, false);
                case NAME -> new Completion(text, price(entry.text()), 0, false);
            });
        }
        return results;
    }
}
