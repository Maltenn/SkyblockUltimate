package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Map;

@RegisterFeature(id = "items.guardian_check")
public final class GuardianCheck implements Feature {
    static final ValueKey<String> PET = ValueKey.of("pet.name", String.class);
    public static final ValueKey<String> WRONG = ValueKey.of("items.guardian_check_pet", String.class);
    private static final Id HINT = Id.of("items.guardian_needed");
    private static final class Session {
        boolean suggested;
    }
    private static final AcrossWarps<Session> SESSION = new AcrossWarps<>(Session::new);

    private Session session;
    private Tracker tracker;
    private Values values;
    private ValuePublisher<String> wrong;
    private SkyblockState state;
    private MenuPanels panels;
    private Id owner;
    private Triggers triggers;
    private Subscription panel;
    private boolean open;
    private boolean hinted;
    private boolean pendingGuardian;

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        values = context.service(Values.class);
        session = SESSION.of(values);
        tracker = context.service(Trackers.class).tracker(owner);
        state = context.service(SkyblockState.class);
        panels = context.service(MenuPanels.class);
        triggers = context.service(Triggers.class);
        wrong = context.own(values.publish(WRONG));
        context.own((Subscription) this::hide);
        context.own(values.observe(PET, ignored -> update()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> update()));
        context.on(MenuChanged.class, event -> menu(event.menu().orElse(null)));
        menu(state.menu().orElse(null));
    }

    private boolean table(Menu menu) {
        return state.compiled(ExperimentPatterns.TABLE).matcher(menu.title()).matches();
    }

    private void menu(Menu menu) {
        boolean next = menu != null && table(menu);
        if (open == next && menu != null) return;
        if (!next) hinted = false;
        open = next;
        update();
    }

    private void update() {
        String pet = values.get(PET).orElse("").strip();
        boolean guardian = pet.equalsIgnoreCase("Guardian");
        boolean known = values.get(SkyblockValues.PROFILE_ID).isPresent();
        if (guardian) pendingGuardian = true;
        if (pendingGuardian && known) {
            if (!seen()) tracker.setLabel("seen", "yes");
            pendingGuardian = false;
        }
        if (!open || guardian || pet.isEmpty()) {
            hide();
            return;
        }
        if (!hinted && session.suggested && !pendingGuardian && !(known && seen())) return;
        wrong.set(pet);
        if (panel == null) {
            // Adding/removing the provider invalidates the cached panel even with unchanged slots.
            var hint = Ui.card(Ui.header("Equip Guardian for more XP"));
            panel = panels.add(owner, contents -> contents.menu().filter(this::table).isPresent()
                    ? hint : Element.EMPTY);
        }
        if (!hinted) {
            hinted = session.suggested = true;
            triggers.fire(HINT, Map.of("pet", pet));
        }
    }

    private boolean seen() {
        return tracker.label("seen").filter("yes"::equals).isPresent();
    }

    private void hide() {
        if (panel == null) return;
        panel.close();
        panel = null;
        wrong.clear();
    }
}
