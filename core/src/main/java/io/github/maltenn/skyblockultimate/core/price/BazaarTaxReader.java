package io.github.maltenn.skyblockultimate.core.price;

import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.BazaarPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * Reads the tax from the player's Bazaar pages and remembers it per profile. Quad Taxes also raise what the
 * Auction House takes on collecting, so that rate is published here too.
 */
public final class BazaarTaxReader implements BazaarTax {
    private static final String LABEL = "rate";
    private static final double QUADRUPLE = 4;
    /** The highest rate without Quad Taxes is 1.25%, the lowest with them 4%. */
    private static final double SURELY_QUADRUPLE = .03;

    /** @param quadruple whether Quad Taxes ruled when the page was read */
    private record Reading(double rate, boolean quadruple) {
        String encode() {
            return rate + " " + quadruple;
        }

        static Reading decode(String text) {
            String[] parts = text.split(" ");
            if (parts.length != 2) return null;
            try {
                double rate = Double.parseDouble(parts[0]);
                return rate > 0 && rate <= .1 ? new Reading(rate, Boolean.parseBoolean(parts[1])) : null;
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    private final Settings settings;
    private final Tracker tracker;
    private final BooleanSupplier quadTaxes;
    private final ValuePublisher<Double> percent;
    private final ValuePublisher<Double> claim;
    private String profile;
    /** After a warp, until the profile id comes: a page read then may belong to another profile than the last one. */
    private boolean arriving = true;
    private boolean early;
    private String page;
    private Reading reading;
    private double rate;

    /** @param tracker follows the current profile before {@link #profile} is told about it */
    public BazaarTaxReader(Settings settings, Tracker tracker, BooleanSupplier quadTaxes,
                           ValuePublisher<Double> percent, ValuePublisher<Double> claim) {
        this.settings = settings;
        this.tracker = tracker;
        this.quadTaxes = quadTaxes;
        this.percent = percent;
        this.claim = claim;
        settings.onChange(SETTING, ignored -> refresh());
        // The election is not there yet, so nobody rules with Quad Taxes.
        apply(false);
    }

    @Override
    public double rate() {
        return rate;
    }

    @Override
    public boolean read() {
        return reading != null && settings.get(SETTING) > 0;
    }

    /** A warp forgets the profile for a moment; the rate stays the last one's until another is known. */
    public void profile(Optional<String> id) {
        if (id.isEmpty()) {
            arriving = true;
            return;
        }
        arriving = false;
        boolean keep = early;
        early = false;
        if (!keep && id.get().equals(profile)) return;
        profile = id.get();
        page = null;
        if (keep) tracker.setLabel(LABEL, reading.encode());
        else reading = tracker.label(LABEL).map(Reading::decode).orElse(null);
        refresh();
    }

    public void menu(MenuChanged change) {
        String title = change.menu().filter(BazaarTaxReader::bazaar).map(Menu::title).orElse(null);
        if (title == null) {
            page = null;
            return;
        }
        // One reading per page is enough: its other changes are prices.
        if (title.equals(page)) return;
        BazaarPatterns.tax(change.menu().get()).ifPresent(found -> {
            page = title;
            var next = new Reading(found, quadTaxes.getAsBoolean());
            if (arriving) early = true;
            if (next.equals(reading)) return;
            reading = next;
            if (!arriving) tracker.setLabel(LABEL, next.encode());
            refresh();
        });
    }

    /** Titles of the category, product and order pages all name the Bazaar or have its type. */
    private static boolean bazaar(Menu menu) {
        return menu.type().startsWith("bazaar") || menu.title().contains("Bazaar");
    }

    /** Works the rate out again, after a reading, a setting, a profile or a mayor changed. */
    public void refresh() {
        apply(quadTaxes.getAsBoolean());
    }

    private void apply(boolean quadruple) {
        // First, so that whoever hears of the Bazaar tax already finds this one.
        claim.set(AuctionFees.USUAL_CLAIM * 100 * (quadruple ? QUADRUPLE : 1));
        long setting = settings.get(SETTING);
        double next;
        if (setting == 0) {
            next = 0;
        } else if (reading == null) {
            next = setting / 10_000.0 * (quadruple ? QUADRUPLE : 1);
        } else if (reading.quadruple == quadruple) {
            next = reading.rate;
        } else if (quadruple) {
            next = reading.rate >= SURELY_QUADRUPLE ? reading.rate : reading.rate * QUADRUPLE;
        } else {
            next = reading.rate >= SURELY_QUADRUPLE ? reading.rate / QUADRUPLE : reading.rate;
        }
        rate = next;
        // Whole hundredths of a point: 1.25, not 1.2500000000000002.
        percent.set(Math.round(next * 1_000_000) / 10_000.0);
    }
}
