package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.PiggyPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.EntityAttacked;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.PlayerVitals;
import java.time.Duration;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.Set;

@RegisterFeature(id = "items.piggy_bank")
public final class PiggyBank implements Feature {
    private static final Kept<Set<String>> TOLD = new Kept<>(HashSet::new);
    private static final String PORK = "ENCHANTED_PORK";
    private static final String NAME = "Enchanted Pork";
    private Subscription pending;
    private String damage;
    private Values values;
    private FeatureContext context;
    private long health;
    private PlayerVitals last;
    private int quietTicks;
    private int age;
    private boolean toldHere;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        TOLD.open(context);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), PiggyPatterns.DAMAGE, match -> {
            if (eligible() && !toldHere && !TOLD.of(values).contains(server())) {
                damage = match.group("lost") == null ? "cracked" : "broken";
                health = values.get(SkyblockValues.HEALTH).orElse(-1L);
                last = context.service(PlayerPosition.class).vitals().orElse(null);
                quietTicks = age = 0;
                if (pending == null) pending = context.scheduler().every(5, this::check);
            }
        }));
        context.on(ServerChanged.class, ignored -> {
            cancel();
            toldHere = false;
        });
        context.on(EntityAttacked.class, ignored -> quietTicks = 0);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> cancel()));
        context.own(values.observe(SkyblockValues.HEALTH, hp -> {
            if (damage != null && hp.isPresent()) {
                long next = hp.get();
                if (next <= 0 || next < health || health == 0) quietTicks = 0;
                health = next;
            }
        }));
    }

    private boolean eligible() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id)
                .filter(id -> !id.equals("dungeon") && !id.equals("kuudras_hollow")).isPresent();
    }

    private String server() {
        return values.get(SkyblockValues.SERVER).orElse("");
    }

    private void cancel() {
        if (pending != null) pending.close();
        pending = null;
        damage = null;
    }

    private void check() {
        age += 5;
        if (age > 1200 || !eligible()) {
            cancel();
            return;
        }
        var current = context.service(PlayerPosition.class).vitals().orElse(null);
        boolean hurt = current != null && (current.health() <= 0 || last != null
                && (current.life() != last.life() || current.health() < last.health() || last.health() <= 0));
        last = current;
        if (hurt || health == 0) {
            quietTicks = 0;
            return;
        }
        quietTicks += 5;
        if (quietTicks < 80) return;
        String id = server();
        if (id.isEmpty() || TOLD.of(values).add(id)) {
            toldHere = true;
            String stock = pork(context.service(InventoryQuery.class), values.get(SackStock.STOCK).orElse(null),
                    context.service(InstantSource.class).millis());
            // ShareOffers supports chat channels only. Never send or offer a slash command as chat.
            context.service(Alerts.class).line("Piggy bank " + damage + " · " + stock + " · /gfs enchanted_pork 8", 6);
        }
        cancel();
    }

    static String pork(InventoryQuery inventory, SackStock sacks, long now) {
        int[] held = {0};
        inventory.contains(item -> {
            if (PORK.equals(item.id())) held[0] += item.count();
            return held[0] >= 8;
        });
        if (held[0] >= 8) return "8 " + NAME + " in your inventory";
        var entry = sacks == null ? null : sacks.forItem(PORK)
                .or(() -> sacks.forName(NAME).filter(e -> e.itemId().isEmpty())).orElse(null);
        if (entry == null || !entry.exact() || entry.amount() < 0 || entry.readMillis() < 0
                || entry.readMillis() > now || now - entry.readMillis() > Duration.ofDays(1).toMillis()) {
            return held[0] == 0 ? NAME : "needs 8 " + NAME + " (" + held[0] + " in inventory)";
        }
        if (entry.amount() >= 8) return "8 " + NAME + " in your sacks";
        if (entry.amount() + held[0] >= 8) return "8 " + NAME + " in inventory and sacks";
        return "needs 8 " + NAME;
    }
}
