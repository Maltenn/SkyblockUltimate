package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.util.OptionalInt;
import java.util.Set;

/** Offers the party line about an End Stone Sword use on the Share key. Only the player's press sends it. */
@RegisterFeature(id = "combat.kuudra_mana", islands = {"kuudras_hollow", "kuudra"})
public final class KuudraMana implements Feature {
    /** Source: Odin Misc.kt (endStoneRegex); OBSERVED */
    static final TextPattern USED = TextPattern.anchored("chat.combat.extreme_focus", "Used Extreme Focus!",
            "\\s*Used Extreme Focus! \\((?<mana>\\d[\\d,]*) Mana\\)\\s*", "Used Extreme Focus! (1200 Mana)");
    private static final String SWORD = "END_STONE_SWORD";
    private static final String PLAYER = "minecraft:player";
    private static final double REACH = 7;
    /** Old news after this: the line is about a boost that just happened. */
    private static final long OFFER_MILLIS = 15_000;

    private Mobs mobs;
    private InventoryQuery inventory;
    private Subscription need, bodies;
    private boolean seen;
    private long uses;

    @Override
    public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        inventory = context.service(InventoryQuery.class);
        context.own((Subscription) this::stop);
        context.on(MobsUpdated.class, event -> seen = bodies != null && mobs.bodiesAvailable());
        // Players are read only for somebody who carries the sword.
        context.scheduler().every(40, this::watch);
        watch();
        var offers = context.own(context.service(ShareOffers.class).open(context.featureId(), sent -> { }));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), USED, match -> {
            var near = near();
            if (near.isPresent() && near.getAsInt() == 0) {
                offers.clear();
                return;
            }
            String text = "Used " + match.group("mana") + " mana";
            if (near.isPresent()) {
                int count = near.getAsInt();
                text += " (" + count + (count == 1 ? " player nearby)" : " players nearby)");
            }
            offers.set(new ShareOffers.Offer("use" + ++uses, "Mana used", ShareOffers.Channel.PARTY, text, OFFER_MILLIS, true));
        }));
    }

    private void watch() {
        boolean carried = inventory.contains(item -> SWORD.equals(item.id()));
        if (carried == (bodies != null)) return;
        if (carried) {
            need = mobs.need();
            bodies = mobs.watchBodies(Set.of(PLAYER));
        } else stop();
    }

    private void stop() {
        if (bodies != null) bodies.close();
        if (need != null) need.close();
        bodies = null;
        need = null;
        seen = false;
    }

    /** Teammates in reach, without yourself. Empty while no players were read. */
    private OptionalInt near() {
        var self = mobs.player().orElse(null);
        if (!seen || self == null) return OptionalInt.empty();
        int count = 0;
        for (var body : mobs.bodies()) {
            if (body.type().equals(PLAYER) && body.variant().equals("real")
                    && body.position().distanceTo(self) < REACH) count++;
        }
        return OptionalInt.of(count);
    }
}
