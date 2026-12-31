package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.features.items.AccessoryNeed.State;
import io.github.maltenn.skyblockultimate.features.items.AccessoryRoutes.Craft;
import io.github.maltenn.skyblockultimate.features.items.AccessorySteps.Step;
import io.github.maltenn.skyblockultimate.features.items.AccessorySteps.Way;
import java.util.*;
import java.util.function.Function;

/**
 * Everything about one step to more Accessory Power: what it brings, buying against crafting, what has to be unlocked,
 * the materials with what the player holds, the crafts in order and the other tiers.
 */
final class AccessoryDetails {
    /** The lowest BIN is unusual from here on. */
    private static final double DEAR = 1.5;
    private static final int MATERIALS = 12;
    private static final int NAMES = 12;
    private static final int TIERS = 8;

    private final AccessorySteps steps;
    private final Prices prices;
    private final ItemUpgrades items;
    private final Map<String, Long> held;
    private final Function<String, OptionalLong> balance;
    private final OptionalLong power;
    private final long coins;

    /**
     * @param held what lies in the sacks and the inventory
     * @param balance of a currency that is no item, by its id
     * @param power Accessory Power now, empty when it was not seen
     * @param coins the player can spend, any number while nobody knows
     */
    AccessoryDetails(AccessorySteps steps, Prices prices, ItemUpgrades items, Map<String, Long> held,
                     Function<String, OptionalLong> balance, OptionalLong power, long coins) {
        this.steps = steps;
        this.prices = prices;
        this.items = items;
        this.held = held;
        this.balance = balance;
        this.power = power;
        this.coins = coins;
    }

    /** One step, with the recombobulator that follows it, or several recombobulators. */
    List<Element> of(List<Step> list) {
        var first = list.getFirst();
        if (list.size() == 1) return of(first, null);
        return first.way() == Way.RECOMB ? recombs(list) : of(first, list.get(1));
    }

    private List<Element> of(Step step, Step recombed) {
        var body = new ArrayList<Element>();
        String id = step.target().id();
        boolean known = step.route() != null || step.way() == Way.RECOMB;
        body.add(Ui.header(known ? id : null, known ? steps.name(id) : step.line().name(), rarity(step)));
        if (step.held() != null && !steps.owned.containsKey(step.held().id())) body.add(Ui.row("After", steps.name(step.held().id())));
        if (step.gain() > 0) gain(body, step.gain(), step.coins(), step.open());
        if (step.way() == Way.RECOMB) {
            section(body, "How");
            body.add(Ui.itemRow(AccessoryAdvice.RECOMBOBULATOR, "Recombobulator 3000", price(step.coins())));
            note(body, "In an Anvil with the accessory. It stays when you craft the next tier, not when you buy it.");
        } else if (step.route() != null) {
            ways(body, step);
            needs(body, step);
            materials(body, step);
            notes(body, step);
        }
        if (recombed != null) {
            section(body, "Then");
            body.add(Ui.itemRow(AccessoryAdvice.RECOMBOBULATOR, "Recombobulate it", "+" + recombed.gain() + " AP · " + price(recombed.coins())));
        }
        String hint = step.line().hint();
        if (!hint.isEmpty() && (step.way() == Way.EARN || step.way() == Way.LOCKED || steps.routes.npc)) {
            section(body, "Your bag says");
            note(body, hint);
        }
        tiers(body, step);
        if (step.gain() > 0) worth(body, step.gain());
        return body;
    }

    private List<Element> recombs(List<Step> recombs) {
        var body = new ArrayList<Element>();
        int gain = recombs.stream().mapToInt(Step::gain).sum();
        var each = recombs.getFirst().coins();
        var all = each.isEmpty() ? each : OptionalDouble.of(each.getAsDouble() * recombs.size());
        body.add(Ui.header(AccessoryAdvice.RECOMBOBULATOR, "Recombobulate " + recombs.size() + " accessories", Element.EMPTY));
        gain(body, gain, all, true);
        body.add(Ui.row("Each", price(each) + " · +" + recombs.getFirst().gain() + " AP"));
        section(body, "Which");
        for (var step : recombs.subList(0, Math.min(NAMES, recombs.size()))) {
            body.add(Ui.itemRow(step.target().id(), steps.name(step.target().id()), "+" + step.gain()));
        }
        if (recombs.size() > NAMES) body.add(Ui.hint("+" + (recombs.size() - NAMES) + " more"));
        note(body, "It stays when you craft the next tier, not when you buy it.");
        worth(body, gain);
        return body;
    }

    private Element rarity(Step step) {
        if (step.route() == null) return Element.EMPTY;
        return tier(step.target().id()).<Element>map(tier -> Ui.flat(Span.of(word(tier), color(tier)))).orElse(Element.EMPTY);
    }

    private Optional<Rarity> tier(String id) {
        return items.facts(id).flatMap(facts -> facts.tier().or(() ->
                facts.category().equals("ACCESSORY") ? Optional.of(Rarity.COMMON) : Optional.empty()));
    }

    static String word(Rarity rarity) {
        String word = rarity.display().toLowerCase(Locale.ROOT);
        return Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }

    static ColorRef color(Rarity rarity) {
        return ColorRef.token("rarity_" + rarity.name().toLowerCase(Locale.ROOT));
    }

    private static void gain(List<Element> body, int gain, OptionalDouble coins, boolean open) {
        body.add(Ui.keyRow("Accessory Power", "+" + gain));
        if (open && coins.isPresent()) body.add(Ui.row("Per AP", Format.shortNumber(coins.getAsDouble() / gain) + " coins"));
    }

    /** What the points are good for. Below what has to be done, which is what the player came for. */
    private void worth(List<Element> body, int gain) {
        section(body, "What it gives");
        if (power.isPresent()) {
            long now = power.getAsLong();
            body.add(Ui.row("Your AP", ShoppingListCard.count(now) + " to " + ShoppingListCard.count(now + gain)));
            double before = PowerStoneMath.multiplier(now);
            if (before > 0) {
                double more = 100 * (PowerStoneMath.multiplier(now + gain) / before - 1);
                body.add(Ui.row("Stats from your Power", "+" + String.format(Locale.ROOT, more < 1 ? "%.2f" : "%.1f", more) + "%"));
            }
        }
        body.add(Ui.row("SkyBlock XP", "+" + gain));
    }

    private void ways(List<Element> body, Step step) {
        var route = step.route();
        var craft = route.craft();
        boolean making = step.way() == Way.CRAFT;
        if (route.offer().isEmpty() && (craft == null || !craft.known())) return;
        section(body, route.offer().isPresent() && craft != null ? "Buy or " + craft.word().toLowerCase(Locale.ROOT) : "How");
        if (route.offer().isPresent()) {
            var offer = route.offer().get();
            body.add(Ui.row("Buy, " + offer.place(), Format.coins(route.back() >= 1 ? offer.coins() : route.buying()),
                    !making && craft != null ? Tone.SUCCESS : Tone.NEUTRAL));
            if (route.back() >= 1) {
                body.add(Ui.row("Sell " + steps.name(route.from()), "−" + Format.coins(route.back())));
                body.add(Ui.row("Left to pay", Format.coins(route.buying())));
            }
            double usual = offer.place().equals("Auction House") ? prices.averageBin(step.target().id(), 3).orElse(0) : 0;
            if (usual > 0 && offer.coins() > DEAR * usual) body.add(Ui.row("Usual price", Format.shortNumber(usual), Tone.WARNING));
        }
        if (craft != null) {
            body.add(Ui.row(craft.word() + (craft.last().kind() == RecipeKind.NPC_SHOP ? ", " + AccessoryRoutes.shop(craft.last()) : ""),
                    craft.known() ? Format.coins(craft.coins()) : "No price",
                    making && route.offer().isPresent() ? Tone.SUCCESS : Tone.NEUTRAL));
            if (craft.known() && route.offer().isPresent()) {
                double saved = Math.abs(route.buying() - craft.coins());
                if (saved >= 1) body.add(Ui.hint((making ? craft.word() + "ing saves " : "Buying saves ").replace("Tradeing", "Trading")
                        .replace("Forgeing", "Forging") + Format.shortNumber(saved)));
            }
        }
    }

    private void needs(List<Element> body, Step step) {
        var needs = step.needs();
        if (needs.isEmpty()) return;
        section(body, "Needs");
        needs.forEach(need -> need(body, need));
    }

    private static void need(List<Element> body, AccessoryNeed need) {
        body.add(Ui.row(need.text(), switch (need.state()) {
            case MET -> "Done";
            case MISSING -> need.progress().isEmpty() ? "Not yet" : need.progress();
            case UNKNOWN -> need.progress().isEmpty() ? "Not seen" : need.progress();
        }, need.state() == State.MET ? Tone.SUCCESS : need.state() == State.MISSING ? Tone.WARNING : Tone.NEUTRAL));
        if (need.state() == State.MISSING && need.share() >= 0) body.add(Ui.meter((float) need.share()));
    }

    private void materials(List<Element> body, Step step) {
        var craft = step.route().shown();
        if (craft == null) return;
        var later = step.route().later();
        // Bought for now: what stands between the player and making it, and whether that is worth it.
        boolean cheaper = later != null && later.known() && step.coins().isPresent() && later.coins() < step.coins().getAsDouble();
        if (step.way() == Way.BUY) {
            section(body, craft == later ? cheaper ? "Cheaper once unlocked" : "To " + craft.word().toLowerCase(Locale.ROOT) + " it" : "To "
                    + craft.word().toLowerCase(Locale.ROOT) + " it instead");
            if (craft == later && craft.known()) body.add(Ui.row(craft.word(), Format.coins(craft.coins())));
            for (var need : AccessoryNeed.highest(craft.needs())) if (step.route().use().stream().noneMatch(use -> use.text().equals(need.text()))) need(body, need);
        } else section(body, "Materials");
        if (step.held() != null && craft.steps().stream().flatMap(made -> made.inputs().stream()).anyMatch(input -> input.key().equals(step.held().id()))) {
            boolean own = steps.owned.containsKey(step.held().id());
            body.add(Ui.itemRow(step.held().id(), steps.name(step.held().id()), own ? "In your bag" : "The step before", Tone.SUCCESS));
        }
        var parts = new ArrayList<>(craft.parts().entrySet());
        parts.sort(Comparator.comparingDouble(part -> -Math.max(0, steps.routes.cost(part.getKey())) * part.getValue()));
        double left = 0;
        boolean priced = true;
        int held = 0;
        for (var part : parts) {
            long have = have(part.getKey()), need = part.getValue();
            double each = steps.routes.cost(part.getKey());
            if (have >= need) held++;
            else if (each < 0) priced = false;
            else left += each * (need - have);
        }
        for (var part : parts.subList(0, Math.min(MATERIALS, parts.size()))) material(body, part.getKey(), part.getValue());
        if (parts.size() > MATERIALS) body.add(Ui.hint("+" + (parts.size() - MATERIALS) + " more"));
        long fee = fee(craft);
        if (fee > 0) body.add(Ui.row("Coins", coins < fee ? Format.shortNumber(coins) + " of " + Format.shortNumber(fee)
                : Format.shortNumber(fee), coins < fee ? Tone.WARNING : Tone.NEUTRAL));
        if (held > 0 && held == parts.size()) body.add(Ui.row("Still to buy", "Nothing", Tone.SUCCESS));
        else if (priced && left < cost(parts) && !steps.routes.npc) body.add(Ui.row("Still to buy", Format.coins(left)));
        if (craft.steps().size() > 1) {
            section(body, "In this order");
            int number = 0;
            for (var recipe : craft.steps()) {
                String verb = switch (recipe.kind()) {
                    case FORGE -> "Forge ";
                    case NPC_SHOP -> "Trade for ";
                    default -> "Craft ";
                };
                body.add(Ui.line(++number + ". " + verb + steps.name(recipe.outputs().getFirst().key())));
            }
        }
        if (cheaper && craft != later) {
            section(body, "Cheaper once unlocked");
            body.add(Ui.row(later.word(), Format.coins(later.coins())));
            for (var need : AccessoryNeed.highest(later.needs())) if (need.state() != State.MET) need(body, need);
        }
    }

    private double cost(List<Map.Entry<String, Long>> parts) {
        return parts.stream().mapToDouble(part -> Math.max(0, steps.routes.cost(part.getKey())) * part.getValue()).sum();
    }

    /** How much of the materials the player holds, from 0 to 1. */
    double share(AccessoryRoutes.Route route) {
        var craft = route == null ? null : route.craft();
        if (craft == null || craft.parts().isEmpty()) return 0;
        return craft.parts().entrySet().stream().mapToDouble(part -> Math.min(1, (double) have(part.getKey()) / part.getValue()))
                .average().orElse(0);
    }

    private long have(String id) {
        return id.startsWith("SKYBLOCK_") ? balance.apply(id).orElse(0) : held.getOrDefault(id, 0L);
    }

    /** Coins a shop takes beside the materials. */
    static long fee(Craft craft) {
        return craft.steps().stream().filter(made -> made.kind() == RecipeKind.NPC_SHOP).mapToLong(Recipe::coins).sum();
    }

    /** Whether nothing is missing, the coins of a shop included. */
    boolean ready(Craft craft) { return materials(craft) && fee(craft) <= coins; }

    /** Everything is there but the coins. */
    boolean coinsShort(Craft craft) { return materials(craft) && fee(craft) > coins; }

    private boolean materials(Craft craft) {
        return craft != null && (!craft.parts().isEmpty() || fee(craft) > 0)
                && craft.parts().entrySet().stream().allMatch(part -> have(part.getKey()) >= part.getValue());
    }

    /** What a shop takes that is no item, null for an item. */
    static String currency(String id) {
        return switch (id) {
            case "SKYBLOCK_KERNEL" -> "Kernels";
            case "SKYBLOCK_CARNIVAL_POINT" -> "Carnival Tokens";
            default -> ShopOffer.NAMES.get(id);
        };
    }

    /** {@code 5,000 Brass}, {@code 32× Coal}. */
    String amount(String id, long count) {
        String currency = currency(id);
        if (currency != null) return ShoppingListCard.count(count) + " " + currency;
        if (id.startsWith("ESSENCE_")) {
            String kind = id.substring(8).toLowerCase(Locale.ROOT);
            return ShoppingListCard.count(count) + " " + Character.toUpperCase(kind.charAt(0)) + kind.substring(1) + " Essence";
        }
        return ShoppingListCard.count(count) + "× " + steps.name(id);
    }

    private void material(List<Element> body, String id, long need) {
        long have = have(id);
        String currency = currency(id);
        if (currency != null) {
            body.add(Ui.row(currency, balance.apply(id).isEmpty() ? ShoppingListCard.count(need)
                    : ShoppingListCard.count(have) + " of " + ShoppingListCard.count(need), have >= need ? Tone.SUCCESS : Tone.NEUTRAL));
            return;
        }
        String label = amount(id, need);
        double each = steps.routes.cost(id);
        if (have >= need) body.add(Ui.itemRow(id, label, "You have them", Tone.SUCCESS));
        else body.add(Ui.itemRow(id, label, (have > 0 ? "have " + ShoppingListCard.count(have) + " · " : "")
                + (each < 0 ? steps.routes.npc ? "missing" : "No price" : Format.coins(each * (need - have)))));
    }

    private void notes(List<Element> body, Step step) {
        var notes = new ArrayList<String>();
        if (step.way() == Way.BUY && step.held() != null && step.held().recomb()) {
            notes.add("Your recombobulator does not carry over. This count leaves it out.");
        } else if (step.way() == Way.CRAFT && step.held() != null && step.held().recomb() && !step.route().craft().keeps()) {
            notes.add("Your recombobulator is lost in this one.");
        }
        for (String note : notes) note(body, note);
    }

    private void tiers(List<Element> body, Step step) {
        if (step.route() == null && step.way() != Way.RECOMB) return;
        var family = new ArrayList<>(AccessoryChains.bundled().family(step.target().id()));
        if (family.size() < 2) return;
        family.sort(Comparator.comparingInt((String id) -> AccessoryPower.forecast(items, id)).thenComparing(id -> id));
        section(body, "All tiers");
        int from = Math.max(0, Math.min(family.indexOf(step.target().id()) - TIERS / 2, family.size() - TIERS));
        for (String id : family.subList(from, Math.min(family.size(), from + TIERS))) {
            var own = steps.owned.get(id);
            String power = (own != null ? own.mp() : AccessoryPower.forecast(items, id)) + " AP";
            body.add(Ui.itemRow(id, steps.name(id), own != null ? "Yours · " + power : power,
                    own != null ? Tone.SUCCESS : Tone.NEUTRAL));
        }
    }

    static void section(List<Element> body, String title) {
        body.add(new Element.Flow(false, List.of(new Element.Spacer(0, 4), Ui.flat(Span.of(title, ThemeTokens.ACCENT_TEXT))),
                0, Align.START));
    }

    static void note(List<Element> body, String text) {
        body.add(Ui.hint(text));
    }

    static String price(OptionalDouble coins) {
        return coins.isPresent() ? Format.coins(coins.getAsDouble()) : "No price";
    }
}
