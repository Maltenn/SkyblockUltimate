package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SignSuggestions;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions.Suggestion;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.time.InstantSource;
import java.util.*;

/** Offers a wanted amount in the Bazaar's amount sign, for the product whose page was opened just before. */
final class ShoppingListSign implements SignSuggestions.Provider {
    static final ValueKey<ShoppingListSign> OFFER = ValueKey.of("items.shopping_list_offer", ShoppingListSign.class);
    /** The essence still missing in the last essence shop. */
    static final ValueKey<ShoppingListSign> ESSENCE = ValueKey.of("items.essence_shop_offer", ShoppingListSign.class);

    /** How much of a Bazaar product is wanted, zero for a product that is not. */
    interface Wanted {
        long units(String product);
    }

    private final InstantSource clock;
    private final String label;
    private final Set<String> unstackable = new HashSet<>();
    private String product, name;
    private long until, cap;
    private boolean amount;
    private Wanted plan;
    private boolean enabled;

    ShoppingListSign(InstantSource clock) { this(clock, "List"); }

    ShoppingListSign(InstantSource clock, String label) {
        this.clock = clock;
        this.label = label;
    }

    void update(ShoppingListPlan next, boolean on) {
        want(next == null ? null : product -> {
            var leaf = next.find(product);
            return leaf == null ? 0 : leaf.units();
        }, on);
    }

    void want(Wanted next, boolean on) {
        plan = next;
        enabled = on;
        if (!on || next == null) reset();
    }

    void reset() {
        product = null;
        amount = false;
    }

    void menu(Menu menu, Prices prices) {
        if (menu == null) {
            if (amount) until = Math.min(until, clock.millis() + 10_000);
            return;
        }
        var view = BazaarMenus.view(menu);
        amount = false;
        switch (view.page()) {
            case PRODUCT -> {
                product = BazaarMenus.productId(menu, prices).orElse(null);
                name = view.product().orElseThrow();
                until = clock.millis() + 60_000;
            }
            case INSTANT, ORDER_AMOUNT -> {
                if (product == null || clock.millis() >= until
                        || view.product().filter(n -> !n.equalsIgnoreCase(name)).isPresent()) {
                    reset();
                    return;
                }
                if (view.page() == BazaarMenus.Page.INSTANT && BazaarMenus.instant(menu).stack() == 1)
                    unstackable.add(product);
                cap = Math.min(BazaarMenus.cap(menu).orElse(71_680),
                        product.startsWith("ENCHANTMENT_") || unstackable.contains(product) ? 256 : 71_680);
                amount = true;
            }
            default -> reset();
        }
    }

    @Override public Optional<Suggestion> suggest(List<String> lines) {
        if (!enabled || !amount || plan == null || clock.millis() >= until || cap <= 0) return Optional.empty();
        if (BazaarMenus.priceSign(lines)) {
            reset();
            return Optional.empty();
        }
        long units = plan.units(product);
        return units <= 0 ? Optional.empty()
                : Optional.of(new Suggestion(Long.toString(Math.min(cap, units)), label));
    }

    // The registry stops at the first nonempty provider. Preserve the existing presets in order.
    List<Suggestion> append(List<Suggestion> base, List<String> lines) {
        var extra = suggest(lines);
        if (extra.isEmpty() || base.size() >= 6) return base;
        var result = new ArrayList<>(base);
        result.add(extra.get());
        return List.copyOf(result);
    }
}
