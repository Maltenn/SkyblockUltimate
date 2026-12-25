package io.github.maltenn.skyblockultimate.domain.tab;

import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.profile.ProfileState;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.UnparsedReport;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Publishes what the tab list says: values ({@link SkyblockValues}), one {@link TabWidgetChanged}
 * per widget that changed, and the profile name to {@link ProfileState}. Runs only when the tab
 * list changed, and only on SkyBlock.
 */
public final class TabState {
    private final TabListParser parser;
    private final PublishedValues values;
    private final SimpleEventBus events;
    private final ProfileState profile;
    private final UnparsedReport unparsed;
    private boolean baseline;
    private TabList tabList = TabList.EMPTY;
    private Map<String, TabWidget> widgets = Map.of();

    public TabState(TabListParser parser, PublishedValues values, SimpleEventBus events, ProfileState profile,
            UnparsedReport unparsed) {
        this.parser = Objects.requireNonNull(parser);
        this.values = Objects.requireNonNull(values);
        this.events = Objects.requireNonNull(events);
        this.profile = Objects.requireNonNull(profile);
        this.unparsed = Objects.requireNonNull(unparsed);
    }

    /** Applies a changed tab list. Call only while on SkyBlock. */
    public void accept(Facts.TabList fact) {
        ParsedTabList read = parser.parse(fact);
        read.unknownWidgets().forEach(header -> unparsed.add("tab.widget", header));
        values.setIfPresent(SkyblockValues.TAB_AREA, read.area());
        values.setIfPresent(SkyblockValues.SKYBLOCK_LEVEL, read.skyblockLevel());
        values.setIfPresent(SkyblockValues.GEMS, read.gems());
        values.setIfPresent(SkyblockValues.FAIRY_SOULS, read.fairySouls());
        values.setIfPresent(SkyblockValues.BANK, read.bank());
        values.setIfPresent(SkyblockValues.PERSONAL_BANK, read.personalBank());
        read.profile().ifPresent(profile::seen);

        TabList previous = tabList;
        tabList = read.tabList();
        Map<String, TabWidget> next = new LinkedHashMap<>();
        for (TabWidget widget : tabList.widgets()) {
            next.putIfAbsent(widget.name(), widget);
        }
        if (events.hasSubscribers(TabWidgetChanged.class)) {
            boolean signalled = false;
            for (Map.Entry<String, TabWidget> entry : next.entrySet()) {
                if (!entry.getValue().equals(widgets.get(entry.getKey()))) {
                    signalled = true;
                    events.post(new TabWidgetChanged(entry.getKey(), Optional.of(entry.getValue())));
                }
            }
            for (String name : widgets.keySet()) {
                if (!next.containsKey(name)) {
                    signalled = true;
                    events.post(new TabWidgetChanged(name, Optional.empty()));
                }
            }
            // The first-by-name view misses reordering and changes to a second copy.
            if (!signalled && !next.isEmpty() && (baseline || !previous.widgets().equals(tabList.widgets()))) {
                int i = 0;
                while (i < previous.widgets().size() && i < tabList.widgets().size()
                        && previous.widgets().get(i).equals(tabList.widgets().get(i))) i++;
                TabWidget changed = tabList.widgets().get(Math.min(i, tabList.widgets().size() - 1));
                events.post(new TabWidgetChanged(changed.name(), Optional.of(next.get(changed.name()))));
            }
        }
        baseline = false;
        widgets = next;
    }

    public TabList tabList() {
        return tabList;
    }

    /** Drop a stale widget so even identical lines on the next server are published again. */
    public void forgetWidget(String name) {
        tabList.widget(name).ifPresent(widget -> {
            widgets.remove(widget.name());
            tabList = new TabList(tabList.players(), tabList.widgets().stream()
                    .filter(w -> !w.name().equalsIgnoreCase(name)).toList(), tabList.footer());
            events.post(new TabWidgetChanged(widget.name(), Optional.empty()));
        });
    }

    /** The player left SkyBlock: forget the list and withdraw the values. */
    public void leaveSkyblock() {
        values.withdrawAll();
        tabList = TabList.EMPTY;
        widgets = Map.of();
    }

    /** The island changed: the area is per island. */
    public void changeIsland() {
        baseline = true;
        values.clear(SkyblockValues.TAB_AREA);
    }
}
