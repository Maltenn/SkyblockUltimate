package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.features.world.GuideCatalog.Guide;
import io.github.maltenn.skyblockultimate.features.world.GuideCatalog.Step;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * {@code /sbu guides}, or its key: the step to do now, every guide, and the steps of the one that was pressed. Words
 * search guides and steps. A press on a step goes on from there.
 */
final class GuideList implements ClientMenus.Model {
    private static final int BACK = 53, PAGE = 100, LINE = 1000;
    /** Steps shown for a search. */
    private static final int FOUND = 12;

    /** What a press or closing does. */
    interface Host {
        void follow(Guide guide);
        void pick(Guide guide, int step);
        void next();
        void stop();
        void close();
        void closed();
    }

    private final List<Guide> guides;
    private final GuideProgress progress;
    private final Host host;
    private final Map<Integer, Runnable> presses = new HashMap<>();
    private final Map<Integer, List<ItemTip>> tips = new HashMap<>();
    private Guide shown;
    private String words = "";
    private ItemPages pages;
    private long version;

    GuideList(List<Guide> guides, GuideProgress progress, Host host) {
        this.guides = guides;
        this.progress = progress;
        this.host = host;
        render();
    }

    @Override public String title() { return "Guides"; }
    @Override public int rows() { return 6; }
    @Override public long version() { return version; }
    @Override public List<MenuItem> items() { return List.of(); }
    @Override public Optional<String> searchText() { return Optional.of(words); }
    @Override public Optional<ItemPages> pages() { return Optional.of(pages); }
    @Override public void closed() { host.closed(); }

    @Override
    public void search(String text) {
        words = text.strip();
        render();
    }

    @Override
    public Optional<ItemTip> tip(int page, int place) {
        var known = tips.getOrDefault(page, List.of());
        return place >= 0 && place < known.size() ? Optional.of(known.get(place)) : Optional.empty();
    }

    @Override
    public void click(int slot, int button) {
        var press = button == 0 ? presses.get(slot) : null;
        if (press != null) press.run();
    }

    void render() {
        version++;
        presses.clear();
        tips.clear();
        var lists = new ArrayList<ItemPages.Page>();
        String key = words.toLowerCase(Locale.ROOT);
        if (!key.isEmpty()) {
            guides(lists, guides.stream().filter(guide -> (guide.title() + " " + guide.words()).toLowerCase(Locale.ROOT).contains(key)).toList());
            found(lists, key);
        } else {
            now(lists);
            if (shown == null) guides(lists, guides);
            else steps(lists);
        }
        boolean back = shown != null && key.isEmpty();
        if (back) presses.put(BACK, () -> show(null));
        pages = new ItemPages(title(), "You do every step yourself", key.isEmpty() ? "No guides" : "No guide with that word", lists,
                back ? Optional.of(new ItemPages.Action(BACK, "All guides")) : Optional.empty());
    }

    private void show(Guide guide) {
        shown = guide;
        words = "";
        render();
    }

    private void leave(Runnable then) {
        host.close();
        then.run();
    }

    private void now(List<ItemPages.Page> lists) {
        var guide = progress.following();
        if (guide == null) return;
        var step = progress.step();
        var page = new Rows();
        page.add(step.title(), "", step.text().getFirst(), "Step done", tip(guide, step), () -> {
            host.next();
            render();
        });
        page.add("Stop this guide", "", "Your place is kept", "Stop", new ItemTip(guide.icon(), "Stop this guide",
                List.of("The card and the line go.", "Go on whenever you like.")), () -> leave(host::stop));
        page.into(lists, "Now: " + guide.title(), count(guide));
    }

    private void guides(List<ItemPages.Page> lists, List<Guide> some) {
        if (some.isEmpty()) return;
        var page = new Rows();
        for (Guide guide : some)
            page.add(guide.icon(), guide.title(), count(guide), guide.summary(), "Show steps",
                    new ItemTip(guide.icon(), guide.title(), List.of(guide.summary(), guide.steps().size() + " steps")), () -> show(guide));
        page.into(lists, "Guides", Integer.toString(some.size()));
    }

    private void steps(List<ItemPages.Page> lists) {
        var page = new Rows();
        int reached = progress.reached(shown);
        boolean followed = shown.equals(progress.following());
        Guide guide = shown;
        if (!followed) page.add(progress.done(shown) ? "Start again" : progress.begun(shown) ? "Go on" : "Start", "",
                progress.begun(shown) && !progress.done(shown) ? "At: " + shown.steps().get(reached).title() : shown.summary(), "Follow this guide",
                new ItemTip(guide.icon(), guide.title(), List.of("One step at a time, on a small card.")), () -> leave(() -> host.follow(guide)));
        for (int i = 0; i < guide.steps().size(); i++) {
            int index = i;
            var step = guide.steps().get(i);
            page.add((i + 1) + ". " + step.title(), i < reached ? "Done" : followed && i == reached ? "Now" : "",
                    step.text().getFirst(), "Go on from here", tip(guide, step), () -> leave(() -> host.pick(guide, index)));
        }
        page.into(lists, guide.title(), count(guide));
    }

    private void found(List<ItemPages.Page> lists, String key) {
        var page = new Rows();
        for (Guide guide : guides) for (int i = 0; i < guide.steps().size() && page.rows.size() < FOUND; i++) {
            int index = i;
            var step = guide.steps().get(i);
            if (!(step.title() + " " + String.join(" ", step.text())).toLowerCase(Locale.ROOT).contains(key)) continue;
            page.add(step.title(), "", guide.title(), "Go on from here", tip(guide, step), () -> leave(() -> host.pick(guide, index)));
        }
        if (!page.rows.isEmpty()) page.into(lists, "Steps", Integer.toString(page.rows.size()));
    }

    private String count(Guide guide) {
        return progress.done(guide) ? "Done" : progress.reached(guide) + "/" + guide.steps().size();
    }

    private static ItemTip tip(Guide guide, Step step) { return new ItemTip(guide.icon(), step.title(), step.text()); }

    private final class Rows {
        private final List<ItemPages.Row> rows = new ArrayList<>();
        private final List<ItemTip> about = new ArrayList<>();

        void add(String name, String count, String where, String press, ItemTip tip, Runnable run) {
            add("", name, count, where, press, tip, run);
        }

        void add(String icon, String name, String count, String where, String press, ItemTip tip, Runnable run) {
            int slot = LINE + presses.size();
            presses.put(slot, run);
            rows.add(new ItemPages.Row(slot, icon, name, count, where, "", Tone.NEUTRAL, press));
            about.add(tip);
        }

        void into(List<ItemPages.Page> lists, String title, String note) {
            int slot = PAGE + lists.size();
            tips.put(slot, about);
            lists.add(ItemPages.Page.list(slot, title, note, Tone.NEUTRAL, rows, note, ""));
        }
    }
}
