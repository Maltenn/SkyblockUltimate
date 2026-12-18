package io.github.maltenn.skyblockultimate.features.items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class ReorderBook {
    private final List<CancelledOrder> orders = new ArrayList<>();

    void add(CancelledOrder order) {
        orders.addFirst(order);
        if (orders.size() > 3) orders.removeLast();
    }

    void clear() {
        orders.clear();
    }

    Optional<CancelledOrder> setup(boolean buy, String product) {
        for (int i = 0; i < orders.size(); i++) {
            var order = orders.get(i);
            if (order.buy() == buy && order.product().equalsIgnoreCase(product)) return Optional.of(orders.remove(i));
        }
        return Optional.empty();
    }

    CancelledOrder active(String product, long now, long minutes) {
        orders.removeIf(order -> now - order.at() >= minutes * 60_000);
        for (var order : orders) if (order.product().equalsIgnoreCase(product)) return order;
        return orders.isEmpty() ? null : orders.getFirst();
    }

    long nextExpiry(long minutes) {
        return orders.isEmpty() ? Long.MAX_VALUE : orders.getLast().at() + minutes * 60_000;
    }
}
