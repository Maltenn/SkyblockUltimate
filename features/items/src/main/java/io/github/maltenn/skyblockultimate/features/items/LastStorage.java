package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.command.CommandAliases;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.Kind;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * {@code /last} opens the Ender Chest page or backpack used last, {@code /last 2} the one before it, {@code /last ec}
 * and {@code /last bp} the last of that kind. Pages count however they were opened. One press sends one command.
 */
@RegisterFeature(id = "items.last_storage")
public final class LastStorage implements Feature, CommandAliases.Provider {
    static final String NAME = "last";
    private static final String LABEL = "pages";

    private Tracker tracker;
    /** Newest first, each page once. */
    private List<PageId> pages = List.of();

    @Override public void activate(FeatureContext context) {
        tracker = context.service(Trackers.class).tracker(context.featureId());
        context.own(context.service(Values.class).observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.on(MenuChanged.class, event -> event.menu().flatMap(menu -> StorageLayout.page(menu.title()))
                .ifPresent(this::opened));
        context.own(context.service(CommandAliases.class).add(context.featureId(), this));
        load();
    }

    private void load() {
        pages = tracker.label(LABEL).stream().flatMap(text -> Arrays.stream(text.split(" ")))
                .flatMap(key -> PageId.of(key).stream()).distinct().toList();
    }

    private void opened(PageId page) {
        // No command opens Rift Storage.
        if (page.open().isEmpty() || !pages.isEmpty() && pages.getFirst().equals(page)) return;
        var next = new ArrayList<>(pages);
        next.remove(page);
        next.addFirst(page);
        pages = List.copyOf(next);
        tracker.setLabel(LABEL, pages.stream().map(PageId::key).collect(Collectors.joining(" ")));
    }

    @Override public Optional<String> replace(String name, String rest) {
        if (!name.equals(NAME)) return Optional.empty();
        String which = rest.strip().toLowerCase(Locale.ROOT);
        return switch (which) {
            case "" -> Optional.of(command(pages, 1));
            case "ec" -> Optional.of(command(of(Kind.ENDER), 1));
            case "bp" -> Optional.of(command(of(Kind.BACKPACK), 1));
            default -> which.matches("[1-9]\\d?") ? Optional.of(command(pages, Integer.parseInt(which)))
                    : Optional.empty();
        };
    }

    private List<PageId> of(Kind kind) {
        return pages.stream().filter(page -> page.kind() == kind).toList();
    }

    /** The Storage menu while that page is not known. */
    private static String command(List<PageId> pages, int place) {
        return place > pages.size() ? "storage"
                : pages.get(place - 1).open().map(MenuButton::command).orElse("storage");
    }

    @Override public Map<String, String> names() {
        return Map.of(NAME, command(pages, 1));
    }
}
