package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.util.*;
import java.util.stream.Collectors;

/** The Accessory Power page without a game, and what it says as text. */
final class AccessoryPages {
    private AccessoryPages() {}

    static AccessoryPage page(AccessoryBook book, AccessorySteps steps, Prices prices, ItemUpgrades items, long purse, long power,
                              Map<String, Long> sacks) {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var values = new ValueRegistry(thread);
        values.publish(SkyblockValues.PURSE).set(purse);
        values.publish(AccessoryStore.AP).set(power);
        values.publish(SackStock.STOCK).set(new SackStock(sacks.entrySet().stream()
                .map(e -> new SackStock.Entry(e.getKey(), Optional.of(e.getKey()), e.getValue(), true, 0)).toList()));
        var source = new AccessoryPage.Source() {
            @Override public AccessorySteps steps() { return steps; }
            @Override public AccessoryBook book() { return book; }
            @Override public long version() { return 1; }
        };
        return new AccessoryPage(source, values, new SettingsStore(thread), prices, items, match -> false, title -> {});
    }

    static List<String> text(List<Element> elements) {
        return elements.stream().map(AccessoryPages::text).toList();
    }

    static String text(Element element) {
        return switch (element) {
            case Element.Text text -> text.spans().stream().map(Span::text).collect(Collectors.joining()).strip();
            case Element.Box box -> text(box.child());
            case Element.Flex flex -> text(flex.child());
            case Element.Flow flow -> flow.children().stream().map(AccessoryPages::text).filter(part -> !part.isEmpty())
                    .collect(Collectors.joining(flow.horizontal() ? " : " : " | "));
            case Element.Bar bar -> "[bar " + Math.round(bar.progress() * 100) + "%]";
            default -> "";
        };
    }
}
