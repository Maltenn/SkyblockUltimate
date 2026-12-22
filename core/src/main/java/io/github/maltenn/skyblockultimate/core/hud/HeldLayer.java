package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import java.util.concurrent.ConcurrentHashMap;

/** Reserved layout scopes for the held HUD. */
public final class HeldLayer {
    public static final Id GLOBAL = Id.of("held");
    private static final ConcurrentHashMap<Id, Id> IDS = new ConcurrentHashMap<>();

    private static final ConcurrentHashMap<Id, Id> PARENTS = new ConcurrentHashMap<>();

    private HeldLayer() {}

    public static Id of(Id context) {
        return context == null ? GLOBAL : IDS.computeIfAbsent(context, id -> Id.of("held." + id.value()));
    }

    public static boolean is(Id context) {
        return context != null && (GLOBAL.equals(context) || context.value().startsWith("held."));
    }

    public static Id parent(Id heldContext) {
        return GLOBAL.equals(heldContext) ? null
                : PARENTS.computeIfAbsent(heldContext, id -> Id.of(id.value().substring("held.".length())));
    }

    public static boolean fromHeld(HudLayout layout, Id widget, Id context) {
        return context != null && layout.at(of(context), widget).isPresent()
                || layout.at(GLOBAL, widget).isPresent();
    }
}
