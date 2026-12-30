package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.platform.chat.ChatPeekHook;
import io.github.maltenn.skyblockultimate.platform.item.MenuScaleHook;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.core.data.GameData;
import io.github.maltenn.skyblockultimate.core.data.RemoteDirectives;
import io.github.maltenn.skyblockultimate.core.diagnostics.DiagnosticsInput;
import io.github.maltenn.skyblockultimate.core.diagnostics.DiagnosticsInput.*;
import io.github.maltenn.skyblockultimate.core.diagnostics.DiagnosticsReport;
import io.github.maltenn.skyblockultimate.core.diagnostics.RecentProblems.Problem;
import io.github.maltenn.skyblockultimate.core.diagnostics.Scrubber;
import io.github.maltenn.skyblockultimate.core.health.HookWatch;
import io.github.maltenn.skyblockultimate.core.preset.PresetCatalog;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import io.github.maltenn.skyblockultimate.platform.chat.CommandCompletion;
import io.github.maltenn.skyblockultimate.platform.item.ItemGuardHook;
import io.github.maltenn.skyblockultimate.platform.item.ItemHooks;
import io.github.maltenn.skyblockultimate.platform.render.HeadSizeHook;
import io.github.maltenn.skyblockultimate.platform.item.CooldownShadeHook;
import io.github.maltenn.skyblockultimate.platform.item.TooltipScrollHost;
import io.github.maltenn.skyblockultimate.platform.render.NameTagTextHook;
import io.github.maltenn.skyblockultimate.platform.render.BlockLookHook;
import io.github.maltenn.skyblockultimate.platform.render.EntityLookHook;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import io.github.maltenn.skyblockultimate.platform.render.VeilHook;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import io.github.maltenn.skyblockultimate.platform.render.CameraViewHook;
import io.github.maltenn.skyblockultimate.platform.render.TeleportHook;
import io.github.maltenn.skyblockultimate.platform.render.ZoomHook;
import io.github.maltenn.skyblockultimate.platform.render.SocialPlayersHook;
import io.github.maltenn.skyblockultimate.platform.item.InventoryColumnHook;
import io.github.maltenn.skyblockultimate.platform.item.InventoryPartsHook;
import io.github.maltenn.skyblockultimate.platform.render.ShulkerLookHook;
import io.github.maltenn.skyblockultimate.platform.render.BodyFadeHook;
import io.github.maltenn.skyblockultimate.platform.render.DropSizeHook;
import io.github.maltenn.skyblockultimate.platform.render.BreakCrackHook;
import io.github.maltenn.skyblockultimate.platform.render.DropOutlineHook;
import io.github.maltenn.skyblockultimate.platform.render.HeldItemHook;
import io.github.maltenn.skyblockultimate.platform.render.GameWindowHook;
import io.github.maltenn.skyblockultimate.platform.render.HeldStillHook;
import io.github.maltenn.skyblockultimate.platform.item.SmoothSwapHook;
import io.github.maltenn.skyblockultimate.platform.render.ItemFlourishHook;
import io.github.maltenn.skyblockultimate.platform.render.ScreenEffectHook;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** One client-thread read. No refresh, file access or network requests. */
final class DiagnosticsGather {
    private static final Set<String> INTERNAL = Set.of(SkyblockUltimateClient.MOD_ID, "minecraft", "java",
            "fabricloader", "fabric-api", "mixinextras");
    private final SkyblockUltimateClient mod;
    private final long now = System.currentTimeMillis();
    private final List<Problem> unavailable = new ArrayList<>();

    DiagnosticsGather(SkyblockUltimateClient mod) {
        this.mod = mod;
    }

    private <T> T read(String source, Supplier<T> getter, T fallback) {
        try {
            return getter.get();
        } catch (RuntimeException | LinkageError | AssertionError e) {
            unavailable.add(new Problem(now, "diagnostics", source, "unavailable: " + e.getClass().getSimpleName(), 1));
            return fallback;
        }
    }

    DiagnosticsReport report() {
        // Fail closed if identity cannot be obtained. Never export an unsanitized partial report.
        var client = Minecraft.getInstance();
        var user = client.getUser();
        var server = client.getCurrentServer();
        var scrubber = new Scrubber(user.getName(), user.getProfileId().toString(), System.getProperty("user.home"),
                System.getProperty("user.name"), server == null ? null : server.ip);
        var versions = new Versions(version(SkyblockUltimateClient.MOD_ID), version("minecraft"),
                version("fabricloader"), version("fabric-api"), property("java.version"), property("java.vendor"),
                property("os.name"), property("os.arch"), read("environment",
                () -> FabricLoader.getInstance().isDevelopmentEnvironment(), false));
        var mods = read("mods", this::mods, List.<ModInfo>of());
        var hooks = hooks();
        var directives = read("directives", () -> mod.data().directives(), RemoteDirectives.NONE);
        var data = read("data", () -> data(directives), new DataLine(-1, "unavailable", false, "failed",
                Map.of(), directives.featureKills(), List.of(), List.of()));
        var location = read("location", this::location, new Location(GameContext.NOWHERE, "", "", "", ""));
        var patterns = read("patterns", this::patterns, new Patterns(List.of(), List.of(), Map.of()));
        var session = new Session(read("facts", () -> mod.session().factsSeen(), 0L),
                read("dropped", () -> mod.queue().dropped(), 0),
                read("recorder", () -> mod.recorder().isRecording(), false),
                read("playtest", () -> mod.playtest().running(), false),
                mod.diagnostics().uptime(now), mod.diagnostics().skyblockTime(now));
        var input = new DiagnosticsInput(versions, mods, hooks, data,
                read("features", () -> mod.kernel().features().health(), List.of()),
                read("settings", this::settings, List.of()), location, patterns, session, problems(), hints(), now);
        return new DiagnosticsReport(input, scrubber);
    }

    private List<String> hints() {
        return read("narrator", () -> NarratorLook.muted().stream().toList(), List.<String>of());
    }

    private List<Problem> problems() {
        var recent = read("problems", () -> mod.recentProblems().snapshot(), List.<Problem>of());
        unavailable.addAll(recent);
        return List.copyOf(unavailable);
    }

    private String property(String key) {
        return read(key, () -> System.getProperty(key), "unavailable");
    }

    private String version(String id) {
        return read(id, () -> FabricLoader.getInstance().getModContainer(id)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("missing"), "unavailable");
    }

    private List<ModInfo> mods() {
        var result = new ArrayList<ModInfo>();
        for (var container : FabricLoader.getInstance().getAllMods()) {
            read("mod metadata", () -> {
                var metadata = container.getMetadata();
                String id = metadata.getId();
                boolean apiModule = container.getContainingMod()
                        .map(parent -> parent.getMetadata().getId().equals("fabric-api")).orElse(false);
                if (!INTERNAL.contains(id) && !apiModule) {
                    result.add(new ModInfo(id, metadata.getVersion().getFriendlyString()));
                }
                return true;
            }, false);
        }
        return result;
    }

    private List<HookLine> hooks() {
        var result = new ArrayList<HookLine>();
        for (var watch : read("capture", () -> CaptureHooks.watches(), List.<HookWatch>of())) {
            watch(result, watch);
        }
        read("completion", () -> watch(result, CommandCompletion.HOOK), false);
        read("click target", () -> watch(result, io.github.maltenn.skyblockultimate.platform.chat.ClickTarget.HOOK), false);
        flag(result, "Menu scale", MenuScaleHook::menusApplied);
        flag(result, "Tooltip scale", MenuScaleHook::tooltipsApplied);
        detail(result, "Recipe viewer", () -> RecipeAccess.viewer() + ", " + mod.services().recipes().size() + " recipes");
        flag(result, "Item guard", () -> ItemGuardHook.applied());
        flag(result, "Use guard", () -> ItemGuardHook.useHookApplied());
        flag(result, "Held HUD key", () -> mod.services().hudLayer().available());
        flag(result, "Slot key", mod::slotKeyAvailable);
        flag(result, "Chat history", io.github.maltenn.skyblockultimate.platform.chat.ChatHistory::available);
        flag(result, "Block changes", () -> WorldSignals.blockHookApplied());
        flag(result, "Entity limit", () -> RenderLimitHook.entityHookApplied());
        flag(result, "Particle limit", () -> RenderLimitHook.particleHookApplied());
        flag(result, "Sound limit", () -> RenderLimitHook.soundHookApplied());
        flag(result, "Block effects", () -> RenderLimitHook.blockEffectsHookApplied());
        flag(result, "Block looks", BlockLookHook::available);
        flag(result, "Lava view", RenderLimitHook::lavaHookApplied);
        flag(result, "Steady blocks", () -> mod.services().steadyBlocks().available());
        flag(result, "Lava fog", RenderLimitHook::lavaFogHookApplied);
        flag(result, "Fire overlay", () -> RenderLimitHook.fireHookApplied());
        flag(result, "Frost overlay", () -> RenderLimitHook.frostHookApplied());
        detail(result, "Discord presence", () -> mod.services().richPresence().status().name().toLowerCase(java.util.Locale.ROOT));
        detail(result, "Online features", () -> mod.online().status());
        flag(result, "Armor hide", () -> RenderLimitHook.armorHookApplied());
        flag(result, "Night vision", RenderLimitHook::nightVisionHookApplied);
        flag(result, "Full bright", RenderLimitHook::fullBrightHookApplied);
        flag(result, "Clouds", RenderLimitHook::cloudsAvailable);
        flag(result, "Sky fog", RenderLimitHook::skyFogAvailable);
        flag(result, "Stale entities", RenderLimitHook::staleAvailable);
        flag(result, "Dungeon props", RenderLimitHook::propsAvailable);
        flag(result, "Clean end", RenderLimitHook::propsAvailable);
        detail(result, "Dungeon cleanup", RenderLimitHook::cleanupStatus);
        detail(result, "Room cleanup", RenderLimitHook::localStatus);
        flag(result, "Tree debris", RenderLimitHook::treeDebrisAvailable);
        detail(result, "Axe trail", RenderLimitHook::axeTrailStatus);
        detail(result, "Whip trails", RenderLimitHook::whipTrailStatus);
        detail(result, "See-through bodies", VeilHook::status);
        flag(result, "Air fog", VeilHook::airAvailable);
        detail(result, "Dragon hit flash", RenderLimitHook::dragonTintStatus);
        detail(result, "Unridden animals", RenderLimitHook::unriddenStatus);
        detail(result, "Fire on mobs", EntityLookHook::fireStatus);
        detail(result, "Own name tag", EntityLookHook::ownNameStatus);
        flag(result, "Status icons", () -> RenderLimitHook.statusIconsHookApplied());
        flag(result, "Status icon list", () -> RenderLimitHook.statusIconListHookApplied());
        flag(result, "Mouse lock", CameraLock::hookApplied);
        flag(result, "Farming keys", ToolKeyHook::available);
        flag(result, "Menu keys", () -> mod.services().menuKeys().available());
        flag(result, "Zoom FOV", ZoomHook::fovHookApplied);
        flag(result, "Zoom mouse", ZoomHook::mouseHookApplied);
        flag(result, "Camera views", CameraViewHook::applied);
        flag(result, "Smooth teleport", TeleportHook::applied);
        flag(result, "Social players", SocialPlayersHook::applied);
        flag(result, "Screenshot clipboard", ScreenshotHook::available);
        flag(result, "Chat peek", ChatPeekHook::available);
        flag(result, "Inventory parts", InventoryPartsHook::available);
        flag(result, "Equipment slots", InventoryColumnHook::available);
        flag(result, "Shulker colours", ShulkerLookHook::available);
        flag(result, "Block outline", () -> mod.services().blockOutlines().available());
        flag(result, "Dropped item size", DropSizeHook::available);
        flag(result, "See-through mobs", BodyFadeHook::available);
        flag(result, "Reeled-in items", () -> mod.services().reeledItems().available());
        flag(result, "Dropped items", () -> mod.services().groundItems().available());
        flag(result, "Block cracks", BreakCrackHook::available);
        flag(result, "Dropped item outlines", DropOutlineHook::available);
        flag(result, "First-person held item", HeldItemHook::available);
        flag(result, "Frame limit in other windows", GameWindowHook::available);
        flag(result, "Still held item", HeldStillHook::available);
        flag(result, "Smooth swap", SmoothSwapHook::available);
        flag(result, "See-through items", io.github.maltenn.skyblockultimate.platform.ui.ClearItems::available);
        flag(result, "Item animation", ItemFlourishHook::available);
        flag(result, "Screen effects", ScreenEffectHook::available);
        flag(result, "Head icon size", HeadSizeHook::available);
        flag(result, "Shortcut wheel key", mod::radialRegistered);
        flag(result, "Share key", mod::shareRegistered);
        flag(result, "Help key", () -> mod.helpKey() != null && mod.helpKey().registered());
        flag(result, "Yes and No keys", mod::promptKeysRegistered);
        flag(result, "Accept and Send again keys", mod::commandOffersRegistered);
        detail(result, "Prompt commands", () -> io.github.maltenn.skyblockultimate.platform.capture.PromptHook.seen()
                ? "server lines read" : "no server line yet");
        read("render limits", () -> result.add(new HookLine("Render limits",
                RenderLimitHook.failed() ? "FAILED" : "WORKING", RenderLimitHook.hiddenCount() + " entities hidden, "
                + RenderLimitHook.stats().particlesDropped() + " particles dropped, "
                + RenderLimitHook.stats().blockEffectsDropped() + " block effects dropped")), false);
        detail(result, "Smart skip", UnseenWork::status);
        detail(result, "Marks through walls", io.github.maltenn.skyblockultimate.platform.world.ThroughWalls::status);
        detail(result, "Name tags", () -> NameTagTextHook.status());
        detail(result, "Slot backgrounds", () -> ItemHooks.backgroundStatus());
        detail(result, "Tooltip scroll", TooltipScrollHost::status);
        detail(result, "Hotbar marks", () -> ItemHooks.markStatus());
        detail(result, "Cooldown shade", CooldownShadeHook::status);
        detail(result, "Rectangle batches", () -> io.github.maltenn.skyblockultimate.platform.ui.QuadBatch.status());
        read("vanilla HUD", () -> {
            var hud = mod.hud().vanilla();
            return result.add(new HookLine("Vanilla HUD", hud.failures() > 0 ? "FAILED" : "WORKING",
                    hud.state() + ", " + hud.failures() + " failed measurements"));
        }, false);
        detail(result, "Moved game HUD", () -> io.github.maltenn.skyblockultimate.platform.ui.VanillaMover.status(mod.hud().vanilla()));
        return result;
    }

    private boolean watch(List<HookLine> result, HookWatch watch) {
        return read("hook", () -> {
            boolean polling = switch (watch.name()) {
                case "sidebar hook", "tab list hook", "menu hook" -> watch.status() != HookWatch.Status.WORKING;
                default -> false;
            };
            String detail = polling ? "(polling every " + HookWatch.FAST_POLL_TICKS + " ticks)" : "";
            return result.add(new HookLine(watch.name(), watch.status().name(), detail));
        }, false);
    }

    private void flag(List<HookLine> result, String name, BooleanSupplier applied) {
        read(name, () -> result.add(new HookLine(name, applied.getAsBoolean() ? "WORKING" : "MISSING", "")), false);
    }

    private void detail(List<HookLine> result, String name, Supplier<String> detail) {
        read(name, () -> {
            String text = detail.get();
            String status = text.contains("failed") ? "FAILED"
                    : text.replace("missing or not drawn yet", "").contains("missing") ? "MISSING"
                    : text.contains("not drawn yet") ? "UNPROVEN" : "WORKING";
            return result.add(new HookLine(name, status, text));
        }, false);
    }

    private DataLine data(RemoteDirectives directives) {
        var service = mod.data();
        var current = service.data();
        // DataService exposes the last attempt only through this local status string.
        String status = service.status();
        String marker = "last check: ";
        int index = status.indexOf(marker);
        String last = index < 0 ? "failed: unavailable" : status.substring(index + marker.length());
        for (String suffix : List.of(", problems: ", ", mod: ")) {
            int end = last.indexOf(suffix);
            if (end >= 0) last = last.substring(0, end);
        }
        boolean trusted = current.origin() != GameData.Origin.EMPTY && !Boolean.getBoolean("sbu.data.allowUnsigned");
        return new DataLine(current.sequence(), current.origin().name(), trusted, last, current.problems(),
                directives.featureKills(), directives.patternKills().stream().map(k -> k.target()).toList(),
                directives.patternOverrides().keySet().stream().map(Object::toString).toList());
    }

    private List<SettingLine> settings() {
        var store = mod.kernel().settings();
        var result = new ArrayList<SettingLine>();
        // What the preset sets stands in its name; the rest is what the player has otherwise.
        var presets = mod.kernel().presets();
        result.add(SettingLine.from(Presets.GLOBAL, presets.global(), false));
        for (String area : PresetCatalog.AREAS) {
            if (presets.apart(area)) result.add(SettingLine.from(presets.areaSetting(area), presets.level(area), false));
        }
        for (var setting : mod.diagnostics().settings()) {
            var value = store.get(setting);
            boolean overridden = store.isOverridden(setting);
            if (overridden || !store.presetValue(setting).equals(value)) {
                result.add(SettingLine.from(setting, value, store.presetValue(setting), overridden));
            }
        }
        return result;
    }

    private Location location() {
        var session = mod.session();
        return session.location().map(l -> new Location(session.context(), l.mode(), l.serverType(),
                l.lobbyName(), l.serverName())).orElseGet(() -> new Location(session.context(), "", "", "", ""));
    }

    private Patterns patterns() {
        var catalog = mod.session().patterns();
        var confidence = new HashMap<String, Long>();
        var overridden = new ArrayList<String>();
        var killed = new ArrayList<String>();
        for (var entry : catalog.entries()) {
            var key = entry.declared().key();
            confidence.merge(entry.confidence().name(), 1L, Long::sum);
            if (catalog.isDisabled(key)) killed.add(key.value());
            if (catalog.get(entry.declared()) != entry.declared()) overridden.add(key.value());
        }
        return new Patterns(overridden, killed, confidence);
    }
}
