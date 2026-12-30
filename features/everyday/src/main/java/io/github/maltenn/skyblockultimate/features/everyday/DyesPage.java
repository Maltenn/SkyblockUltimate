package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.features.everyday.DyeBook.Facts;
import io.github.maltenn.skyblockultimate.features.everyday.DyeTable.*;
import java.time.InstantSource;
import java.util.*;
import java.util.function.*;

/** The page behind {@code /sbu dyes}. What it shows is worked out from {@link DyeBook#read}; it can only lead somewhere. */
final class DyesPage implements RankedPage {
    static final int CLOSEST = 0, PRICE = 1, NAME = 2;
    private static final String HAD = "You had one", PLAYED = "You already play for it", PLAY = "By playing", COINS = "For coins",
            SHOP = "In a shop", SOLD = "Sold now and then";
    private static final int LOOK_TICKS = 40;
    private static final int DARK = 120;

    private final Supplier<Facts> source;
    private final InstantSource clock;
    private final Consumer<String> wiki;
    private Facts facts;
    private long version;
    private int looks;
    private final Map<String, DyePlan> plans = new HashMap<>();
    private final List<List<Row>> tabs = new ArrayList<>();

    /** @param wiki opens the page of an item, after asking */
    DyesPage(Supplier<Facts> source, InstantSource clock, Consumer<String> wiki) {
        this.source = source;
        this.clock = clock;
        this.wiki = wiki;
    }

    @Override public String title() { return "Dyes"; }

    @Override
    public long version() {
        if (facts == null || ++looks >= LOOK_TICKS) {
            looks = 0;
            var next = source.get();
            if (!next.equals(facts)) {
                facts = next;
                version++;
                build();
            }
        }
        return version;
    }

    private void read() {
        if (facts == null) version();
    }

    private void build() {
        plans.clear();
        tabs.clear();
        for (Dye dye : DyeTable.ALL) {
            if (dye.sources().isEmpty()) continue;
            var meter = facts.meters().get(dye.id());
            plans.put(dye.id(), DyePlan.of(dye, dye.sources().stream().map(s -> facts.done().getOrDefault(s.key(), 0L)).toList(),
                    facts.bonus(dye), meter == null ? 0 : meter.xp(), id -> facts.prices().getOrDefault(id, Double.NaN)));
        }
        var order = List.of(PLAYED, PLAY, COINS, SHOP, SOLD, HAD);
        tabs.add(DyeTable.ALL.stream().sorted(Comparator.comparingInt((Dye dye) -> order.indexOf(group(dye)))
                .thenComparingDouble(this::effort).thenComparing(Dye::name)).map(dye -> row(dye, group(dye))).toList());
        tabs.add(DyeTable.ALL.stream().sorted(Comparator.comparingInt((Dye dye) -> facts.has(dye) ? 1 : 0)
                .thenComparingDouble(dye -> facts.prices().getOrDefault(dye.id(), Double.MAX_VALUE)).thenComparing(Dye::name))
                .map(dye -> row(dye, facts.has(dye) ? HAD : facts.prices().containsKey(dye.id()) ? "" : "No price")).toList());
        tabs.add(DyeTable.ALL.stream().sorted(Comparator.comparing(Dye::name)).map(dye -> row(dye, "")).toList());
    }

    private String group(Dye dye) {
        if (facts.has(dye)) return HAD;
        return switch (dye.way()) {
            case PLAY -> plans.get(dye.id()).done() >= DyePlan.OPEN ? PLAYED : PLAY;
            case COINS -> COINS;
            case BUY -> SHOP;
            case RAFFLE, SALE, BUNDLE -> SOLD;
        };
    }

    /** Less is closer, within a group. */
    private double effort(Dye dye) {
        var plan = plans.get(dye.id());
        double effort = switch (dye.way()) {
            case PLAY -> plan.hours();
            case COINS -> plan.coins();
            case BUY -> share(dye).stream().map(share -> -share).findFirst().orElse(1);
            default -> 0;
        };
        return Double.isNaN(effort) ? Double.POSITIVE_INFINITY : effort;
    }

    private OptionalDouble share(Dye dye) {
        Long there = facts.balance().get(dye.currency());
        return there == null ? OptionalDouble.empty() : OptionalDouble.of(Math.min(1, there / (double) dye.cost()));
    }

    private Row row(Dye dye, String group) {
        var plan = plans.get(dye.id());
        var share = share(dye);
        String gain = facts.has(dye) ? facts.held().containsKey(dye.id()) ? "Have it" : "Had it" : switch (dye.way()) {
            case PLAY -> hours(plan.hours());
            case COINS -> coins(plan);
            case BUY -> share.isEmpty() ? "" : percent(share.getAsDouble());
            default -> "";
        };
        var state = facts.has(dye) ? RankedPage.State.READY : switch (dye.way()) {
            case PLAY, COINS -> RankedPage.State.READY;
            case BUY -> share.isEmpty() ? RankedPage.State.UNKNOWN : share.getAsDouble() >= 1 ? RankedPage.State.READY : RankedPage.State.MISSING;
            default -> RankedPage.State.MISSING;
        };
        Double price = facts.market() ? facts.prices().get(dye.id()) : null;
        return new Row(dye.id(), dye.id(), dye.name(), readable(dye.rgb()), note(dye, plan), gain,
                price == null ? "" : Format.shortNumber(price), state, group);
    }

    private String note(Dye dye, DyePlan plan) {
        if (plan == null) return dye.cost() > 0 ? Format.shortNumber(dye.cost()) + " " + dye.currency() : dye.from();
        int times = facts.boosts().getOrDefault(dye.id(), 1);
        String from = plan.best() != null && plan.best().label().startsWith(dye.from()) ? plan.best().label() : dye.from();
        return (times > 1 ? times + "× this year · " : "") + from;
    }

    @Override
    public String facts() {
        read();
        return DyeTable.ALL.stream().filter(facts::has).count() + " of " + DyeTable.ALL.size();
    }

    @Override
    public List<Element> summary() {
        read();
        var lines = new ArrayList<Element>();
        if (!facts.boosts().isEmpty()) {
            var three = names(3);
            var two = names(2);
            var text = new StringJoiner(" · ");
            if (!three.isEmpty()) text.add("3× " + three);
            if (!two.isEmpty()) text.add("2× " + two);
            lines.add(Ui.row("Year " + facts.year(), text.toString()));
            if (!facts.seen()) lines.add(Ui.hint("Worked out. Vincent's menu shows it too"));
        }
        if (!facts.guide()) lines.add(Ui.hint("Open Vincent's Dye Guide to count the dyes you had before"));
        else if (facts.magicFind().isEmpty()) lines.add(Ui.hint("Open your stats once to count Magic Find"));
        return lines;
    }

    private String names(int times) {
        return String.join(", ", facts.boosts().entrySet().stream().filter(e -> e.getValue() == times)
                .flatMap(e -> DyeTable.byId(e.getKey()).stream()).map(Dye::name).toList());
    }

    @Override public List<String> tabs() { return List.of("Closest", "Price", "Name"); }

    @Override
    public List<Row> rows(int tab) {
        read();
        return tabs.get(tab);
    }

    // --- one dye ---

    @Override
    public List<Element> details(String id) {
        read();
        var dye = DyeTable.byId(id).orElse(null);
        if (dye == null) return List.of();
        var body = new ArrayList<Element>();
        body.add(Ui.header(dye.id(), dye.item(), Ui.flat(Span.of("■ ", ColorRef.rgb(dye.rgb())),
                Span.of(String.format(Locale.ROOT, "#%06X", dye.rgb()), ThemeTokens.HUD_LABEL))));
        if (facts.held().containsKey(id)) body.add(Ui.row("You have it", facts.held().get(id)));
        long had = facts.had().getOrDefault(id, 0L);
        if (had > 0) body.add(Ui.row("You got", had + "×"));
        var plan = plans.get(id);
        if (plan != null) play(body, dye, plan);
        else if (dye.cost() > 0) shop(body, dye);
        else body.add(Ui.row(dye.way() == Way.BUNDLE ? "Bundle" : "From", dye.from()));
        if (plan == null && !dye.note().isEmpty()) note(body, dye.note());
        price(body, dye);
        return body;
    }

    private void play(List<Element> body, Dye dye, DyePlan plan) {
        body.add(Ui.keyRow("On average", "~" + Format.shortNumber(rough(plan.tries())) + " " + dye.unit()));
        if (dye.sources().size() > 1 && plan.best() != null) body.add(Ui.row("With", plan.best().label()));
        if (Double.isFinite(plan.hours())) body.add(Ui.row("At a usual pace", hours(plan.hours())));
        if (Double.isFinite(plan.coins())) body.add(Ui.row("Costs", coins(plan) + " coins"));
        if (!dye.note().isEmpty()) note(body, dye.note());

        section(body, "Your odds now");
        var bonus = facts.bonus(dye);
        body.add(Ui.columnNames("1 in", "Done"));
        for (Source source : dye.sources()) {
            long done = facts.done().getOrDefault(source.key(), 0L);
            body.add(Ui.columns(source.label(), Ui.value(oneIn(1 / DyePlan.chance(dye, source, bonus))),
                    Ui.value(source.counted() ? done == 0 ? "–" : Format.shortNumber(done) : "")));
        }
        if (plan.hadOne() >= .001) {
            body.add(Ui.row("Chance so far", (dye.meter().isPresent() ? "at least " : "") + percent(plan.hadOne())));
            note(body, "What you did does not raise the next chance.");
        }
        if (dye.sources().stream().noneMatch(Source::counted)) note(body, "The mod cannot count these yet.");
        meter(body, dye);
        bonuses(body, dye, bonus);
    }

    private void meter(List<Element> body, Dye dye) {
        if (dye.meter().isEmpty()) return;
        var state = facts.meters().get(dye.id());
        long goal = dye.meter().get().goal();
        section(body, "RNG meter");
        body.add(Ui.row("Filled", state.read() ? Format.shortNumber(state.xp()) + " of " + Format.shortNumber(goal) : "Not seen"));
        if (state.read()) body.add(Ui.meter(state.xp() / (float) goal));
        note(body, state.picked() ? "Picked. Up to 3× the odds, and certain when full."
                : "Pick the dye there, the average counts on it: up to 3× the odds, and certain when full.");
    }

    private void bonuses(List<Element> body, Dye dye, DyePlan.Bonus bonus) {
        section(body, "What raises the odds");
        if (bonus.times() > 1) {
            body.add(Ui.row("This year", bonus.times() + "× · " + left(facts.year() + 1, false) + " left"));
        } else if (facts.rotation()) {
            DyeYears.next(dye.name(), facts.year()).ifPresent(next ->
                    body.add(Ui.row("Year " + next.year(), next.times() + "× in " + left(next.year(), true))));
        }
        if (dye.factor() == Factor.MAGIC_FIND) {
            body.add(Ui.row("Magic Find", facts.magicFind().isEmpty() ? "Not seen"
                    : "+" + Format.coins(Math.min(bonus.magicFind(), DyePlan.MAGIC_FIND_CAP)) + "%"));
            if (dye.sources().stream().anyMatch(s -> s.own().equals("none"))) note(body, "Not for every source of this dye.");
        }
        if (dye.factor() == Factor.OVERBLOOM) note(body, "Overbloom raises them too. It is not in the numbers above.");
        if (dye.extra()) {
            if (bonus.extra() > 0) body.add(Ui.row("Miracle Chance", "+" + Format.coins(bonus.extra()) + "%"));
            note(body, "A Bucket of Dye and a Four-Leaf Clover help too. They are not in the numbers above.");
        }
    }

    private void shop(List<Element> body, Dye dye) {
        var share = share(dye);
        body.add(Ui.row("From", dye.from()));
        body.add(Ui.keyRow("Costs", Format.shortNumber(dye.cost()) + " " + dye.currency()));
        if (share.isEmpty()) return;
        body.add(Ui.row("You have", Format.shortNumber(facts.balance().get(dye.currency()))));
        body.add(Ui.meter((float) share.getAsDouble()));
    }

    private void price(List<Element> body, Dye dye) {
        if (!facts.market()) return;
        section(body, "Auction House");
        Double now = facts.prices().get(dye.id());
        Double usual = facts.usual().get(dye.id());
        body.add(Ui.row("Lowest BIN", now == null ? "No price" : Format.shortNumber(now)));
        if (usual != null) body.add(Ui.row("Day average", Format.shortNumber(usual)));
    }

    @Override
    public List<Action> actions(String id) {
        read();
        var dye = DyeTable.byId(id).orElse(null);
        if (dye == null) return List.of();
        var actions = new ArrayList<Action>();
        actions.add(Action.local("Wiki", () -> wiki.accept(dye.item())));
        boolean way = !dye.lead().isEmpty();
        if (facts.market()) {
            var market = command("market", "Auctions", "ahs " + dye.item());
            actions.add(way ? market : market.asMain());
        }
        if (way) actions.add(command("way", !dye.lead().startsWith("/") ? "To " + dye.lead() : dye.lead().startsWith("/warp ") ? "Warp" : "Open",
                dye.lead().startsWith("/") ? dye.lead().substring(1) : "sbu area " + dye.lead()).asMain());
        return actions;
    }

    // --- words ---

    private String left(int year, boolean rough) {
        long seconds = SkyblockCalendar.startOf(year, new SkyblockDate(SkyblockDate.Season.EARLY_SPRING, 1)).getEpochSecond()
                - clock.instant().getEpochSecond();
        return rough ? SkyblockCalendar.rough(seconds) : SkyblockCalendar.countdown(seconds);
    }

    private static String oneIn(double value) {
        long n = Math.round(value);
        return n < 100_000 ? String.format(Locale.ROOT, "%,d", n) : Format.shortNumber(n);
    }

    /** What it costs before anybody pays part of it back; for the Dark Auction only the lowest bid is known. */
    private static String coins(DyePlan plan) {
        if (Double.isNaN(plan.coins())) return "";
        return (plan.best().own().startsWith("once:") ? "from " : "~") + Format.shortNumber(rough(plan.coins()));
    }

    private static String hours(double hours) {
        if (!Double.isFinite(hours)) return "";
        return hours < 1 ? "under 1h" : String.format(Locale.ROOT, "~%,dh", rough(hours));
    }

    /** An average is no exact number: its first two digits. */
    private static long rough(double value) {
        double step = Math.pow(10, Math.max(0, Math.floor(Math.log10(Math.max(1, value))) - 1));
        return (long) (Math.ceil(value / step) * step);
    }

    private static String percent(double share) {
        double percent = share * 100;
        return percent < .1 ? "under 0.1%" : (percent < 10 ? Format.coins(percent) : Long.toString((long) percent)) + "%";
    }

    /** A dark dye would be gone on a dark page, so its name is lighter. The picture and the square keep the real color. */
    private static ColorRef readable(int rgb) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        double light = .299 * r + .587 * g + .114 * b;
        if (light >= DARK) return ColorRef.rgb(rgb);
        double mix = (DARK - light) / (255 - light);
        return ColorRef.rgb((int) (r + (255 - r) * mix) << 16 | (int) (g + (255 - g) * mix) << 8 | (int) (b + (255 - b) * mix));
    }

    private static void section(List<Element> body, String title) {
        body.add(new Element.Flow(false, List.of(new Element.Spacer(0, 4), Ui.flat(Span.of(title, ThemeTokens.ACCENT_TEXT))), 0,
                Align.START));
    }

    private static void note(List<Element> body, String text) { body.add(Ui.hint(text)); }

    private static Action command(String id, String label, String command) {
        return Action.command(new MenuButton("dye_" + id, label, "minecraft:paper", command, MenuButtons.State.NORMAL, false));
    }
}
