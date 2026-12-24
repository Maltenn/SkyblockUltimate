package io.github.maltenn.skyblockultimate.api.price;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/**
 * The player's own Bazaar buy orders with goods still to come or to collect, as {@code items.bazaar_buy_orders}. There
 * is no value while a cancelled order could not be told apart. Orders of other co-op members are left out.
 */
@Experimental
public record BuyOrders(List<Order> orders) {
    public BuyOrders {
        orders = List.copyOf(orders);
    }

    /**
     * @param product Bazaar product id, blank when only the name is known
     * @param name product name as the order shows it
     * @param amount items not yet collected, filled or not
     */
    @Experimental
    public record Order(String product, String name, long amount) {}
}
