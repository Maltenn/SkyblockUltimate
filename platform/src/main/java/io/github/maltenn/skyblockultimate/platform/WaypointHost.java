package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.data.IslandInfo;
import io.github.maltenn.skyblockultimate.core.world.IslandNames;
import io.github.maltenn.skyblockultimate.core.world.WaypointStore;
import io.github.maltenn.skyblockultimate.core.world.WaypointsPage;
import io.github.maltenn.skyblockultimate.platform.chat.PressOnce;
import io.github.maltenn.skyblockultimate.platform.ui.WaypointsScreen;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import org.slf4j.LoggerFactory;

/** The waypoint screen and the two keys for saved waypoints, which are unbound until the player picks them. */
final class WaypointHost implements WaypointsPage.Host {
    /** The colour of a new waypoint. */
    static final int COLOR = 0xFF7AA2F7;
    private static final Id FEATURE = Id.of("world.waypoints");
    private static final Setting<Boolean> LINE = Setting.toggle("world.guide_line.enabled", true);

    private final SkyblockUltimateClient mod;
    private final KeyMapping screen, add;
    private final PressOnce screenOnce = new PressOnce(), addOnce = new PressOnce();

    WaypointHost(SkyblockUltimateClient mod, KeyMapping.Category category) {
        this.mod = mod;
        screen = key("waypoints", category);
        add = key("waypoint_add", category);
    }

    private static KeyMapping key(String name, KeyMapping.Category category) {
        try {
            return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate." + name,
                    InputConstants.UNKNOWN.getValue(), category));
        } catch (RuntimeException | LinkageError e) {
            LoggerFactory.getLogger("skyblockultimate").warn("Key {} unavailable", name, e);
            return null;
        }
    }

    void tick(Minecraft client) {
        if (pressed(client, screen, screenOnce)) {
            if (possible()) open(client);
            else say("Join SkyBlock first");
        }
        if (pressed(client, add, addOnce)) addHere();
    }

    private static boolean pressed(Minecraft client, KeyMapping key, PressOnce once) {
        if (key == null) return false;
        boolean clicked = false;
        while (key.consumeClick()) clicked = true;
        return once.fresh(clicked, client.gui.screen() != null, () -> PressOnce.down(key));
    }

    private void say(String text) {
        mod.services().alerts().forFeature(FEATURE).urgent(text, 3);
    }

    private WaypointStore store() {
        return mod.services().waypoints();
    }

    /** Saves the block the player stands on under the area's name. */
    void addHere() {
        var feet = feet();
        if (here().isEmpty() || feet.isEmpty()) {
            say("Join SkyBlock first");
            return;
        }
        String name = WaypointsPage.free(area(), store().savedOn(here()));
        Vec3 at = feet.get();
        store().place(here(), name, (int) Math.floor(at.x()), (int) Math.floor(at.y()), (int) Math.floor(at.z()), COLOR);
        say("Saved " + name);
    }

    /** Whether there is an island to show. */
    boolean possible() {
        return !here().isEmpty() || !store().islands().isEmpty();
    }

    void open(Minecraft client) {
        String island = here().isEmpty() ? store().islands().getFirst() : here();
        client.gui.setScreen(new WaypointsScreen(mod.hud(), store(), island, this));
    }

    @Override
    public String here() {
        return mod.session().context().island().orElse("");
    }

    @Override
    public Optional<Vec3> feet() {
        return mod.kernel().services().get(PlayerPosition.class).feet();
    }

    @Override
    public String area() {
        String area = mod.session().values().get(SkyblockValues.AREA).orElse("");
        return area.equalsIgnoreCase("None") ? "" : area;
    }

    private List<IslandInfo> known() {
        return mod.data() == null ? List.of() : mod.data().data().islands();
    }

    @Override
    public String name(String island) {
        int layout = island.indexOf('/');
        if (layout > 0) return name(island.substring(0, layout)) + " " + island.substring(layout + 1);
        return known().stream().filter(i -> i.id().value().equals(island) || i.modes().contains(island))
                .map(IslandInfo::name).findFirst().orElse(island);
    }

    @Override
    public IslandNames islands() {
        return new IslandNames(known());
    }

    @Override
    public void chat(String text) {
        Minecraft.getInstance().gui.setScreen(new ChatScreen(text, false));
    }

    @Override
    public void lead(Waypoint to) {
        Minecraft.getInstance().gui.setScreen(null);
        if (!mod.kernel().settings().get(LINE)) {
            say("Guide line is off. /sbu settings guide line");
            return;
        }
        mod.services().triggers().fire(Id.of("world.guide_line_command"),
                Map.of("text", to.x() + " " + to.y() + " " + to.z() + " " + to.name()));
    }
}
