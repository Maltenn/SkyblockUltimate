package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalLong;

/**
 * What the Carnival's permanent perks still cost, shown only beside their own menus: each perk of an open shop,
 * and over all shops which event comes next, what the tokens buy now and how many games the rest takes.
 */
@RegisterFeature(id = "everyday.carnival_perks")
public final class CarnivalPerks implements Feature {
    public static final ValueKey<Long> LEFT = ValueKey.of("carnival.perk_tokens_left", Long.class);
    private static final String LABEL = "perks";

    private Values values;
    private InstantSource clock;
    private Tracker tracker;
    private ValuePublisher<Long> left;
    private PerkShops.Book book = new PerkShops.Book();
    private boolean identified;

    @Override
    public void activate(FeatureContext context) {
        MayorPerks.READING.join(context);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        left = context.own(values.publish(LEFT));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) load(false);
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> load(id.isPresent())));
        context.own(values.observe(Carnival.TOKENS, tokens -> tokens.ifPresent(count -> {
            if (book.owned().equals(OptionalLong.of(count))) return;
            book.own(count);
            save();
        })));
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::learn));
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
    }

    private void load(boolean known) {
        identified = known;
        book = PerkShops.Book.decode(known ? tracker.label(LABEL).orElse("") : "");
        publish();
    }

    private void learn(Menu menu) {
        var page = PerkShops.read(menu);
        if (page.isPresent()) {
            book.learn(page.get());
        } else if (PerkShops.OVERVIEW.compiled().matcher(menu.title().strip()).matches()) {
            PerkShops.owned(menu).ifPresent(book::own);
        } else {
            return;
        }
        save();
    }

    private void save() {
        if (identified) tracker.setLabel(LABEL, book.encode());
        publish();
    }

    /** Only once every shop was opened: part of the sum would read like all of it. */
    private void publish() {
        long sum = 0;
        for (var shop : PerkShops.SHOPS) {
            var cost = book.left(shop);
            if (cost.isEmpty()) {
                left.clear();
                return;
            }
            sum += cost.getAsLong();
        }
        left.set(sum);
    }

    private Element panel(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        if (menu == null || PerkShops.SHOPS.isEmpty()) return Element.EMPTY;
        long perGame = values.get(Carnival.TOKENS_PER_GAME).orElse(0L);
        if (PerkShops.OVERVIEW.compiled().matcher(menu.title().strip()).matches()) {
            return PerkCard.overview(book, upcoming(), perGame);
        }
        return PerkShops.read(menu).map(page -> PerkCard.shop(page, page.owned().isPresent() ? page.owned() : book.owned(),
                perGame)).orElse(Element.EMPTY);
    }

    private List<PerkCard.Upcoming> upcoming() {
        var now = clock.instant();
        return PerkShops.SHOPS.stream().map(shop -> new PerkCard.Upcoming(shop, until(shop, now)))
                .sorted(Comparator.comparingLong(PerkCard.Upcoming::seconds)).toList();
    }

    private long until(PerkShops.Shop shop, Instant now) {
        if (!shop.mayorPerk().isEmpty() && values.get(ValueKey.of("mayor.perk." + shop.mayorPerk() + ".active",
                Boolean.class)).orElse(false)) return 0;
        return shop.event().map(event -> {
            var window = event.current(now);
            return window.isActive(now) ? 0L : window.start().getEpochSecond() - now.getEpochSecond();
        }).orElse(Long.MAX_VALUE);
    }
}
