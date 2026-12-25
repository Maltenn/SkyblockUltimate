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
    public static final Setting<Boolean> PREFILL = Setting.toggle(PREFIX + "prefill", true).more();
    public static final Setting<Boolean> SHORTHAND = Setting.toggle(PREFIX + "shorthand", true).more();
    public static final Setting<Boolean> NAMES = Setting.toggle(PREFIX + "names", true).more();
    public static final Setting<Boolean> PRICES = Setting.toggle(PREFIX + "prices", true).more();
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", false);
    public static final Setting<Long> PANEL_ROWS = Setting.wholeNumber(PREFIX + "panel_rows", 6, 1, 9).onlyIf(PANEL);
    public static final Setting<Boolean> COMMANDS = Setting.toggle(PREFIX + "commands", true).more();
    public static final Setting<Long> HISTORY = Setting.wholeNumber(PREFIX + "history", 8, 0, 20);
    public static final Setting<String> SAVED = Setting.text(PREFIX + "saved", "").main();
    public static final Setting<String> RECENT = Setting.text(PREFIX + "recent", "");

    public static final Setting<Boolean> CHOICES = Setting.toggle(PREFIX + "choices", true);
    public static final Setting<Long> CHOICE_ROWS = Setting.wholeNumber(PREFIX + "choice_rows", 8, 3, 12).onlyIf(CHOICES);
    public static final Setting<Boolean> BAZAAR = Setting.toggle(PREFIX + "bazaar", true);
    public static final Setting<Boolean> MUSEUM = Setting.toggle(PREFIX + "museum", true);
    public static final Setting<String> RECENT_BAZAAR = Setting.text(PREFIX + "recent_bazaar", "");
    public static final Setting<String> RECENT_MUSEUM = Setting.text(PREFIX + "recent_museum", "");

    private Settings settings;
    private Prices prices;
    private InstantSource clock;
    private Triggers triggers;
    private ValuePublisher<String> last;
    private ValuePublisher<Long> count;
    private static final AcrossWarps<GuardCount> COUNTS = new AcrossWarps<>(GuardCount::new);
    private GuardCount session;
    private final Map<SearchPlace, SearchBook> books = new EnumMap<>(SearchPlace.class);
    private final Map<SearchPlace, SearchNames> catalogue = new EnumMap<>(SearchPlace.class);
    private long catalogueVersion;
    private ItemUpgrades upgrades;
    /** Where the sign that is open belongs. */
    private SearchPlace place = SearchPlace.AUCTION;
    private Optional<SearchPlace> open = Optional.empty();
    private final LinkedHashMap<String, String> learned = new LinkedHashMap<>();
    /** The last display name read per id, valid for one version of the item list. */
    private final Map<String, String> heard = new HashMap<>();
    private long heardVersion;
    private static final Duration OPENS = Duration.ofSeconds(3), TYPING = Duration.ofMinutes(5);
    private Instant closed, drafted;
    private boolean typing;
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
        try {
            upgrades = context.service(ItemUpgrades.class);
        } catch (IllegalStateException absent) {
            upgrades = new ItemUpgrades() {
                @Override public List<List<UpgradeCost>> starCosts(String id) { return List.of(); }
                @Override public Optional<Prestige> prestige(String id) { return Optional.empty(); }
                @Override public Optional<String> previousTier(String id) { return Optional.empty(); }
            };
        }
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        session = COUNTS.of(values);
        last = context.own(values.publish(ValueKey.of("items.ah_search_last", String.class)));
        count = context.own(values.publish(ValueKey.of("items.ah_search_count", Long.class)));
        count.set(session.count);
        refresh();
        for (Setting<?> setting : List.of(SIGN, PREFILL, SHORTHAND, NAMES, PRICES, PANEL,
                PANEL_ROWS, COMMANDS, HISTORY, SAVED, RECENT,
                CHOICES, CHOICE_ROWS, BAZAAR, MUSEUM, RECENT_BAZAAR, RECENT_MUSEUM)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.on(MenuChanged.class, this::menu);
        context.on(InventorySnapshot.class, event ->
                event.slots().values().forEach(item -> learn(item.id(), item.name())));
        context.on(PricesUpdated.class, ignored -> {
            card = null;
            previous = null;
            catalogue.remove(SearchPlace.BAZAAR);
        });
        context.own(context.service(TextInputs.class).add(context.featureId(), new TextInputs.Provider() {
            @Override public Optional<Hint> hint(Input input) { return AuctionSearch.this.hint(input); }
            @Override public List<Choice> choices(Input input) { return AuctionSearch.this.choices(input); }
        }));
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
        for (SearchPlace each : SearchPlace.values()) {
            books.put(each, new SearchBook(each == SearchPlace.AUCTION ? settings.get(SAVED) : "",
                    settings.get(each.recent)));
        }
        if (!settings.get(NAMES)) {
            learned.clear();
            heard.clear();
        }
        if (!settings.get(SIGN)) draft = "";
        card = null;
        previous = null;
        offered = null;
    }

    private void learn(String id, String display) {
        if (!settings.get(NAMES)) return;
        long version = prices.catalogVersion();
        if (version != heardVersion) {
            heard.clear();
            heardVersion = version;
        }
        // The whole inventory comes with every change of one stack.
        if (display.equals(heard.get(id))) return;
        if (heard.size() >= 3000) heard.clear();
        heard.put(id, display);
        if (SearchNames.refused(upgrades, id)) {
            learned.remove(id);
            return;
        }
        String name = prices.idForName(display).filter(id::equals).isPresent()
                ? display : prices.nameForId(id).orElse("");
        name = SearchBook.plain(name);
        if (name.isEmpty() || name.equals(learned.get(id))) return;
        learned.put(id, name);
        if (learned.size() > 3000) {
            learned.pollFirstEntry();
            heard.clear();
        }
        previous = null;
    }

    private static boolean auction(Menu menu) {
        return SearchPlace.of(menu).filter(SearchPlace.AUCTION::equals).isPresent();
    }

    private Optional<SearchPlace> place(Menu menu) {
        return SearchPlace.of(menu).filter(p -> p == SearchPlace.AUCTION
                || settings.get(p == SearchPlace.BAZAAR ? BAZAAR : MUSEUM));
    }

    /** Item names the open sign can find. */
    private SearchNames names() {
        if (catalogueVersion != prices.catalogVersion()) {
            catalogueVersion = prices.catalogVersion();
            catalogue.clear();
        }
        return catalogue.computeIfAbsent(place, p -> SearchNames.of(p, prices, upgrades));
    }

    /** Names seen in menus and the inventory, for items the list does not have. */
    private Collection<String> seen() {
        return place == SearchPlace.AUCTION ? learned.values() : List.of();
    }

    private void menu(MenuChanged event) {
        // The sign's first hint can precede the browser close by one tick.
        var before = event.previous().flatMap(this::place);
        open = event.menu().flatMap(this::place);
        typing = false;
        closed = event.menu().isEmpty() && before.isPresent() ? clock.instant() : null;
        if (event.opened()) open.ifPresent(this::rememberElsewhere);
        open.or(() -> closed == null ? Optional.empty() : before).ifPresent(p -> place = p);
        event.menu().ifPresent(menu -> {
            for (MenuItem item : menu.items()) item.skyblockId().ifPresent(id -> learn(id, item.name()));
            if (event.opened()) {
                if (open.filter(SearchPlace.AUCTION::equals).isEmpty()) {
                    draft = "";
                    previous = null;
                    offered = null;
                    return;
                }
                var match = SEARCH_TITLE.compiled().matcher(menu.title());
                if (match.matches()) {
                    // Without a sign in between, the player comes back from one of the auctions.
                    boolean back = event.previous().isPresent() && draft.isBlank();
                    remember(match.group("term"), !menu.title().endsWith("\""), back);
                }
                draft = "";
                previous = null;
                offered = null;
            }
        });
    }

    /** A Bazaar or Museum search opens the same kind of menu without saying the term for sure. */
    private void rememberElsewhere(SearchPlace next) {
        if (next == SearchPlace.AUCTION || next != place || draft.isBlank()
                || clock.instant().isAfter(drafted.plusSeconds(10))) return;
        SearchBook updated = books.get(next).remember(draft, settings.get(HISTORY).intValue());
        if (!updated.equals(books.get(next))) settings.set(next.recent, updated.formatRecent());
    }

    private void remember(String term, boolean truncated, boolean back) {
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
        SearchBook book = books.get(SearchPlace.AUCTION);
        SearchBook updated = book.remember(term, limit);
        if (updated == book || back && updated.equals(book)) return;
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
        SignLayout layout = searching(input);
        if (layout == null) return Optional.empty();
        draft = layout.query();
        drafted = clock.instant();
        if (!input.equals(previous)) {
            answer = suggest(layout, input);
            previous = input;
        }
        return answer;
    }

    /** The search sign's layout, null for any other text field. */
    private SignLayout searching(Input input) {
        if (input.kind() != Kind.SIGN || !settings.get(SIGN)) return null;
        if (open.isEmpty() && closed == null) return null;
        // The sign opens right after its menu, then stays open as long as the player types.
        Instant now = clock.instant();
        if (closed != null && now.isAfter(closed.plus(typing ? TYPING : OPENS))) return null;
        SignLayout layout = SignLayout.read(input.lines());
        if (!layout.isSearch()) return null;
        if (closed != null) {
            typing = true;
            closed = now;
        }
        return layout;
    }

    /** What a click writes: the whole name over the sign's query lines. */
    private List<Choice> choices(Input input) {
        if (!settings.get(CHOICES)) return List.of();
        SignLayout layout = searching(input);
        if (layout == null) return List.of();
        int limit = settings.get(CHOICE_ROWS).intValue();
        String query = layout.query().strip();
        var entries = new LinkedHashMap<String, Tone>();
        for (var entry : books.get(place).numbered()) {
            if (SearchNames.matches(entry.text(), query)) {
                entries.putIfAbsent(entry.text(), entry.source() == SearchBook.Source.SAVED ? Tone.ACCENT : Tone.INFO);
            }
        }
        if (query.length() > 1 && settings.get(NAMES)) {
            names().find(query, seen(), limit).forEach(name -> entries.putIfAbsent(name, Tone.NEUTRAL));
        }
        var rows = new ArrayList<Choice>();
        for (var entry : entries.entrySet()) {
            if (rows.size() == limit) break;
            String name = SearchBook.plain(entry.getKey());
            var parts = layout.split(name, LINE_CHARS);
            if (parts.first().isEmpty()) continue;
            rows.add(new Choice(cut(name, 80), amount(name).map(Format::coins).orElse(""), entry.getValue(),
                    layout.queryLines() == 2 ? List.of(parts.first(), parts.rest()) : List.of(parts.first())));
        }
        // The one row that is already on the sign has nothing to offer.
        if (rows.size() == 1 && rows.getFirst().lines().equals(input.lines().subList(0, layout.queryLines()))) rows.clear();
        if (place == SearchPlace.AUCTION && settings.get(SHORTHAND)) {
            for (String closer : SearchRefine.of(query, prices, upgrades)) {
                var parts = layout.split(closer, LINE_CHARS);
                if (parts.first().isEmpty() || parts.shortened()) continue;
                rows.add(new Choice(cut(closer, 80), "", Tone.SUCCESS,
                        layout.queryLines() == 2 ? List.of(parts.first(), parts.rest()) : List.of(parts.first())));
            }
        }
        return rows;
    }

    private Optional<Hint> suggest(SignLayout layout, Input input) {
        if (input.line() < 0 || input.line() >= layout.queryLines()) return Optional.empty();
        String text = input.text().strip();
        SearchBook book = books.get(place);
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
        return book.best(text, candidates()).stream().filter(e -> !e.text().equalsIgnoreCase(text))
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

    private List<String> candidates() {
        var all = new ArrayList<String>(seen());
        if (settings.get(NAMES)) all.addAll(names().all());
        return all;
    }

    /** The lowest BIN, in the Bazaar the instant-buy price. */
    private Optional<Double> amount(String query) {
        if (!settings.get(PRICES)) return Optional.empty();
        return prices.idForName(query).flatMap(id -> (place == SearchPlace.BAZAAR ? prices.bazaarBuy(id)
                : prices.lowestBin(id)).stream().boxed().findFirst());
    }

    private Optional<String> price(String query) {
        return amount(query).map(coins -> (place == SearchPlace.BAZAAR ? "buy " : "lowest BIN ") + Format.coins(coins));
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
        var entries = books.get(SearchPlace.AUCTION).numbered();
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
        for (var entry : books.get(SearchPlace.AUCTION).entries(learned.values())) {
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
