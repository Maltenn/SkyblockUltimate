package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The commissions as they are now. The tab list says them all but only every three seconds, so two quicker sources go
 * before it: the chat line of a finished one, and the Commissions menu, whose books show the next one in the tick the
 * last is claimed. What they say holds until the tab list says the same, or for {@link #HOLD} if it never does.
 */
final class CommissionBoard implements Feature {
    static final SharedReading<CommissionBoard> READING = new SharedReading<>(CommissionBoard::new);
    /** Lines as in the tab list, only while they are newer than it. */
    private static final ValueKey<String> AHEAD = ValueKey.of("mining.commission_ahead", String.class);
    private static final String NAME = "Commissions";
    private static final String BOOK = "minecraft:writable_book";
    private static final String DONE = "DONE";
    /** Two beats of the tab list. */
    static final long HOLD = 6_000;
    /** One that lies finished for so long: whoever does not hand it in is not doing commissions. The others take a while. */
    static final long LEFT_LYING = 20 * 60_000;

    private InstantSource clock;
    private ValuePublisher<String> out;
    /** Name to state, {@code DONE} or {@code 45%}. */
    private Map<String, String> tab = Map.of();
    private Map<String, String> ahead = Map.of();
    private long until;
    private Doing doing;
    /** Since when one lies finished, or -1. */
    private long lying = -1;

    /** Calls {@code reader} with the commissions now and on every change, in the form of the tab widget. */
    static void watch(FeatureContext context, Consumer<Optional<TabWidget>> reader) {
        READING.join(context);
        var values = context.service(Values.class);
        var state = context.service(SkyblockState.class);
        Runnable read = () -> reader.accept(values.get(AHEAD)
                .map(lines -> new TabWidget(NAME, NAME + ":", lines.lines().toList(), true))
                .or(() -> state.tabList().widget(NAME)));
        read.run();
        context.own(values.observe(AHEAD, ignored -> read.run()));
        // While the board is ahead, it says itself what this changes.
        MiningTab.onChange(context, NAME, ignored -> {
            if (values.get(AHEAD).isEmpty()) read.run();
        });
    }

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        doing = context.service(Doing.class);
        out = context.own(context.service(Values.class).publish(AHEAD));
        MiningTab.watch(context, NAME, this::tab);
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), CallPatterns.COMPLETE,
                match -> done(match.group("name").strip())));
        context.scheduler().every(20, () -> {
            if (!ahead.isEmpty() && clock.millis() >= until) say(Map.of());
        });
    }

    private void tab(Optional<TabWidget> widget) {
        var next = new LinkedHashMap<String, String>();
        var commission = new LineMatcher(MiningPatterns.COMMISSION);
        for (String line : widget.map(TabWidget::lines).orElse(List.of())) {
            var match = commission.match(line.strip());
            if (match != null) next.put(match.group("name").strip(), match.group("state"));
        }
        moved(tab, next);
        tab = next;
        if (ahead.isEmpty()) return;
        // Another island's or profile's set has no name in common.
        if (ahead.keySet().stream().noneMatch(tab::containsKey)) say(Map.of());
        else say(ahead);
    }

    /** One that moves on is what the player works at, unless its reward has been left lying. */
    private void moved(Map<String, String> before, Map<String, String> next) {
        long now = clock.millis();
        if (!next.containsValue(DONE)) lying = -1;
        else if (lying < 0) lying = now;
        if (lying >= 0 && now - lying > LEFT_LYING) return;
        next.forEach((name, state) -> {
            String old = before.get(name);
            if (old != null && percent(state) > percent(old)) doing.did(Activity.COMMISSIONS, Doing.LIKELY);
        });
    }

    private static double percent(String state) {
        if (state.equals(DONE)) return 101;
        try {
            return Double.parseDouble(state.replace("%", ""));
        } catch (NumberFormatException ignored) {
            return 101;
        }
    }

    private void done(String shouted) {
        doing.did(Activity.COMMISSIONS, Doing.SURE);
        var next = new LinkedHashMap<>(known());
        for (var entry : next.entrySet()) {
            if (!entry.getKey().equalsIgnoreCase(shouted) || entry.getValue().equals(DONE)) continue;
            entry.setValue(DONE);
            hold(next);
            return;
        }
    }

    private void menu(Menu menu) {
        if (!DailyPatterns.COMMISSIONS.compiled().matcher(menu.title().strip()).matches()) return;
        doing.did(Activity.COMMISSIONS, Doing.SURE);
        if (tab.isEmpty()) return;
        var known = known();
        var next = new LinkedHashMap<String, String>();
        for (var item : menu.items()) {
            if (item.itemId().equals(BOOK) && !read(item, known, next)) return;
        }
        // Fewer than there were: the rest is still on its way. No name in common: the filter shows another island.
        if (next.size() < known.size() || next.keySet().stream().noneMatch(known::containsKey)) return;
        hold(next);
    }

    /** One book. False for one that is not understood: then the tab list alone counts. */
    private static boolean read(MenuItem book, Map<String, String> known, Map<String, String> next) {
        String name = null, state = null, title = "";
        boolean fresh = true;
        for (String raw : book.lore()) {
            String line = raw.strip();
            // The name opens the block before the rewards.
            if (fresh && line.equals("Rewards") && name == null) name = title;
            if (fresh && !line.isEmpty()) title = line;
            fresh = line.isEmpty();
            if (known.containsKey(line)) name = line;
            if (CallPatterns.CLAIM.compiled().matcher(raw).matches()) state = DONE;
            else if (!DONE.equals(state)) {
                var percent = CallPatterns.PERCENT.compiled().matcher(raw);
                if (percent.matches()) state = percent.group("pct") + "%";
            }
        }
        if (name == null || name.isEmpty() || name.indexOf(':') >= 0 || state == null) return false;
        return next.put(name, state) == null;
    }

    private Map<String, String> known() {
        return ahead.isEmpty() ? tab : ahead;
    }

    private void hold(Map<String, String> next) {
        until = clock.millis() + HOLD;
        say(next);
    }

    private void say(Map<String, String> next) {
        var lines = new LinkedHashMap<>(next);
        // The tab list knows tenths of a percent.
        lines.replaceAll((name, state) -> state.equals(DONE) || tab.getOrDefault(name, DONE).equals(DONE)
                ? state : tab.get(name));
        ahead = lines.equals(tab) ? Map.of() : lines;
        if (ahead.isEmpty()) out.clear();
        else out.set(ahead.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue()).collect(Collectors.joining("\n")));
    }
}
