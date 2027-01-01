package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

/** What all the remaining tiers of Anita's Extra Farming Fortune take, on hovering it in her shop. */
@RegisterFeature(id = "garden.anita_plan")
public final class AnitaPlan implements Feature {
    static final String TICKET = "JACOBS_TICKET";
    private static final ValueKey<Long> GOLD = ValueKey.of("garden.medals_gold", Long.class);

    /** Gold medals and Jacob's Tickets per tier, as in SkyHanni-REPO's AnitaUpgradeCosts.json and docs/game/guides/jacobs-contests.md. */
    private static final int[] MEDALS = {1, 1, 1, 2, 2, 3, 3, 4, 4, 5, 6, 7, 8, 9, 10};
    private static final int[] TICKETS = {0, 50, 50, 100, 100, 150, 150, 200, 200, 250, 300, 350, 400, 450, 1000};

    record Rest(int done, long fortune, long gold, long tickets) {}

    @Override public void activate(FeatureContext ctx) {
        var prices = ctx.service(Prices.class);
        var values = ctx.service(Values.class);
        // The menu keeps a hover card for a second, so nothing needs to be remembered here.
        ctx.own(ctx.service(MenuPanels.class).addHover(ctx.featureId(), (menu, item, shift) ->
                ShopRead.ANITA_MENU.test(menu.title().strip()) && FortuneRead.matches(FortunePatterns.EXTRA, item.name())
                        ? rest(item.lore()).map(r -> card(r, prices, values)).orElse(Element.EMPTY) : Element.EMPTY));
    }

    /** Empty when the upgrade is finished, or when the shown price is not the one the table expects. */
    static Optional<Rest> rest(List<String> lore) {
        var offer = FortuneRead.anita(lore);
        if (offer == null || offer.gain() <= 0) return Optional.empty();
        double tiers = offer.current() / offer.gain();
        int done = (int) Math.round(tiers);
        if (done < 0 || done >= MEDALS.length || Math.abs(tiers - done) > 1e-6
                || !offer.medals().equalsIgnoreCase(MEDALS[done] + " Gold")) return Optional.empty();
        // A cheaper ticket price holds for every tier. The first tier has none to compare.
        double factor = TICKETS[done] > 0 && offer.tickets() > 0 ? (double) offer.tickets() / TICKETS[done] : 1;
        if (TICKETS[done] > 0 && offer.tickets() == 0) return Optional.empty();
        long gold = 0;
        double tickets = 0;
        for (int i = done; i < MEDALS.length; i++) {
            gold += MEDALS[i];
            tickets += TICKETS[i] * factor;
        }
        return Optional.of(new Rest(done, Math.round((MEDALS.length - done) * offer.gain()), gold, Math.round(tickets)));
    }

    /** Coins to buy one Jacob's Ticket now. Nothing where the Bazaar is closed. */
    static OptionalDouble ticket(Prices prices) {
        return prices.valuation() == Valuation.MARKET ? prices.bazaarBuy(TICKET) : OptionalDouble.empty();
    }

    /**
     * What a Jacob's Ticket brings when sold: the Bazaar after its tax, or an NPC where that pays more.
     *
     * @param tax the Bazaar tax in hundredths of a percent, 125 for 1.25%
     */
    static OptionalDouble ticketSale(Prices prices, long tax) {
        double best = Math.max(prices.npcSell(TICKET).orElse(0), prices.bazaarSell(TICKET).orElse(0) * (1 - tax / 10_000.0));
        return best > 0 ? OptionalDouble.of(best) : OptionalDouble.empty();
    }

    /** What Anita gives for a Gold medal: a chip, half an Overdrive Chip or 16 tickets. docs/game/guides/jacobs-contests.md. */
    private static final int GOLD_TICKETS = 16;
    private static final String CHIP = "MECHAMIND_GARDEN_CHIP", CHIP_FOR_TWO = "OVERDRIVE_GARDEN_CHIP";

    /** What a Gold medal brings at once through the best of Anita's trades that always sell, after {@code tax}. */
    static OptionalDouble goldSale(Prices prices, long tax) {
        double chip = Math.max(prices.bazaarSell(CHIP).orElse(0), prices.bazaarSell(CHIP_FOR_TWO).orElse(0) / 2);
        double best = Math.max(chip * (1 - tax / 10_000.0), GOLD_TICKETS * ticketSale(prices, tax).orElse(0));
        return best > 0 ? OptionalDouble.of(best) : OptionalDouble.empty();
    }

    private static Element card(Rest rest, Prices prices, Values values) {
        var rows = new ArrayList<Element>();
        var have = values.get(GOLD);
        rows.add(Ui.symbolRow("Gold medals", have.map(n -> String.format(Locale.ROOT, "%,d/", n)).orElse("")
                + String.format(Locale.ROOT, "%,d", rest.gold),
                have.orElse(0L) >= rest.gold ? Tone.SUCCESS : Tone.NEUTRAL));
        rows.add(Ui.symbolRow("Jacob's Tickets", String.format(Locale.ROOT, "%,d", rest.tickets)));
        var price = ticket(prices);
        if (price.orElse(0) > 0) rows.add(Ui.row("Tickets cost", "~"
                + GardenHud.compact(Math.round(price.getAsDouble() * rest.tickets))));
        long missing = rest.gold - have.orElse(0L);
        if (missing > 0) values.get(ContestRewards.GOLD_RATE).ifPresent(rate -> rows.add(Ui.row("At your medals",
                "~" + ContestCards.contests((long) Math.ceil(missing / rate)))));
        return Ui.card(Ui.header("To the last tier, +" + rest.fortune, Ui.chip(rest.done + "/" + MEDALS.length,
                Tone.ACCENT)), rows);
    }
}
