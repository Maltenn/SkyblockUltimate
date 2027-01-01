package io.github.maltenn.skyblockultimate.features.everyday.profile;

import io.github.maltenn.skyblockultimate.features.everyday.AccessoryReading;
import io.github.maltenn.skyblockultimate.features.everyday.PetReadings;
import io.github.maltenn.skyblockultimate.features.everyday.SkillReading;
import static io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileCapture.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "everyday.profile")
public final class ProfileViewer implements Feature {
    public static final Id OPEN = Id.of("everyday.profile_open");
    public static final Setting<Long> KEPT = Setting.wholeNumber("everyday.profile.profiles_kept", 12, 1, 30);
    static final Setting<String> SHEETS = Setting.text("everyday.profile.sheets", "");
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("profile.open", Boolean.class);
    public static final ValueKey<Long> SECTIONS = ValueKey.of("profile.sections_known", Long.class);
    public static final ValueKey<Long> PROFILES = ValueKey.of("profile.profiles_known", Long.class);
    public static final ValueKey<Long> WORTH = ValueKey.of("profile.known_worth", Long.class);
    public static final ValueKey<Double> AVERAGE = ValueKey.of("profile.skill_average", Double.class);

    private static final String NW = "everyday.profile.networth";
    public static final Setting<Boolean> NETWORTH = Setting.toggle(NW, true);
    public static final Setting<String> PRICE = Setting.choice(NW + "_price", "auto",
            "auto", "instant_sell", "sell_order", "lowest_bin", "npc").onlyIf(NETWORTH);
    public static final Setting<Boolean> CHESTS = Setting.toggle(NW + "_chests", true).onlyIf(NETWORTH);
    public static final Setting<Boolean> UPGRADES = Setting.toggle(NW + "_upgrades", true).onlyIf(NETWORTH);
    public static final Setting<Boolean> MUSEUM = Setting.toggle(NW + "_museum", false).onlyIf(NETWORTH);
    public static final Setting<Boolean> SOULBOUND = Setting.toggle(NW + "_soulbound", true).onlyIf(NETWORTH);
    public static final Setting<Long> TOP = Setting.wholeNumber(NW + "_top", 5, 1, 10).onlyIf(NETWORTH);
    public static final Setting<Boolean> CARD = Setting.toggle(NW + "_card", false).onlyIf(NETWORTH);
    public static final Setting<Long> STALE = Setting.wholeNumber(NW + "_stale_hours", 72, 1, 720).onlyIf(NETWORTH);
    public static final Setting<Long> STEP = Setting.wholeNumber(NW + "_step", 0, 0, 1000000000000000L).onlyIf(NETWORTH);
    private NetWorthTracker net;
    private ValuePublisher<Boolean> open;
    private ValuePublisher<Long> sections, profiles, worth;
    private ValuePublisher<Double> average;
    private FeatureContext context;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private Tracker tracker;
    /** Which profiles this Minecraft account has under a key of its own. Empty for a player with one account. */
    private Tracker account;
    private ProfileBook book;
    private ProfileCapture capture;
    private Subscription screen, pending;
    private ProfileMenu menu;
    private InventorySnapshot inventory;
    private boolean unsaved;
    /** The capture holds news the book does not have yet, last read at {@code changedAt}. */
    private boolean waiting;
    private long changedAt;

    /** A value the sheet is made of. @param netOnly for the net worth alone, not shown as a row */
    private record Read(String name, Id id, boolean netOnly) { }
    private static final List<Read> READS = reads();

    private static List<Read> reads() {
        var names = new ArrayList<>(HEADERS.keySet());
        names.addAll(WARDROBE_FIELDS.keySet());
        names.addAll(List.of("skyblock.profile_mode", "skyblock.held_item", "items.sack_stock",
                "collection.filled", "collection.size", "pet.name", "pet.level", "pet.rarity", "pet.item",
                "skill.last", "skill.xp_per_hour", "skill.next_level_seconds"));
        ARMOR.forEach(k -> names.add("skyblock.armor_" + k));
        EQUIPMENT.forEach(k -> names.add("items.equipment_" + k));
        for (String k : List.of("zombie", "spider", "wolf", "enderman", "blaze", "vampire")) names.add("slayer.level." + k);
        for (String k : List.of("archer", "berserk", "mage", "healer", "tank")) names.add("dungeons.class_level_" + k);
        var reads = new ArrayList<Read>();
        for (String name : names) reads.add(new Read(name, Id.of(name), false));
        for (String name : List.of("items.island_chest_stock", "items.storage_stock", "items.storage_base_value", "items.museum_value",
                "wardrobe.slot", "items.essence_owned", "foraging.box_value")) reads.add(new Read(name, Id.of(name), true));
        return List.copyOf(reads);
    }

    public static List<String> names(Settings settings) { return ProfileCommand.names(settings.get(SHEETS)); }

    public void activate(FeatureContext ctx) {
        PetReadings.READING.join(ctx);
        SkillReading.READING.join(ctx);
        AccessoryReading.READING.join(ctx);
        context = ctx;
        settings = ctx.service(Settings.class);
        values = ctx.service(Values.class);
        clock = ctx.service(InstantSource.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        book = new ProfileBook(settings.get(SHEETS), settings.get(KEPT).intValue());
        account = ctx.service(Trackers.class).account(ctx.featureId());
        book.mine(key -> account.label(key).isPresent());
        open = ctx.own(values.publish(ACTIVE));
        open.set(false);
        profiles = ctx.own(values.publish(PROFILES));
        sections = ctx.own(values.publish(SECTIONS));
        average = ctx.own(values.publish(AVERAGE));
        worth = ctx.own(values.publish(WORTH));
        ctx.own((Subscription) () -> {
            if (screen != null) screen.close();
            save();
        });
        net = new NetWorthTracker(ctx, tracker, this::ready, this::schedule, this::publish);
        ctx.own(settings.onChange(KEPT, cap -> {
            book.limit(cap.intValue());
            publish();
            schedule();
        }));
        ctx.own(ctx.service(Triggers.class).listen(OPEN, this::show));
        ctx.on(ProfileChanged.class, change -> select(change.current()));
        ctx.own(values.observe(SkyblockValues.ALPHA, ignored -> values.get(SkyblockValues.PROFILE).ifPresent(this::select)));
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(k -> {
            values.get(SkyblockValues.PROFILE).ifPresent(this::select);
        })));
        values.get(SkyblockValues.PROFILE).ifPresent(this::select);
        for (var read : READS) {
            String id = read.name;
            if (capture != null) values.get(read.id).ifPresent(v -> {
                if (!read.netOnly) capture.value(id, v, clock.millis());
                net.value(id, v, true);
            });
            ctx.own(values.observe(read.id, value -> {
                if (!ready()) return;
                if (!read.netOnly) capture.value(id, value.orElse(null), clock.millis());
                net.value(id, value.orElse(null), false);
                changed();
            }));
        }
        if (capture != null) changed();
        else publish();
        ctx.on(PricesUpdated.class, ignored -> {
            if (capture != null) capture.repriced();
        });
        ctx.on(InventorySnapshot.class, snapshot -> {
            if (!ready() || snapshot.equals(inventory)) return;
            net.inventory(snapshot);
            inventory = snapshot;
            capture.inventory(snapshot, clock.millis());
            changed();
        });
        ctx.on(MenuChanged.class, event -> event.menu().ifPresent(m -> {
            if (!ready()) return;
            if (m.type().equals("your_skills")) {
                for (var item : m.items()) SkillReaders.menu(item).ifPresent(s -> capture.skill(s, "Your Skills", clock.millis()));
            } else if (m.type().equals("equipment_and_stats")) capture.equipment(m, clock.millis());
            changed();
        }));
        ctx.on(TabWidgetChanged.class, event -> {
            if (!ready() || !event.name().equalsIgnoreCase("Skills")) return;
            event.widget().ifPresent(w -> w.lines().forEach(line ->
                    SkillReaders.tab(line).ifPresent(s -> capture.skill(s, "Tab skills", clock.millis()))));
            changed();
        });
        ctx.on(SkillXpGained.class, xp -> {
            if (!ready()) return;
            capture.skill(SkillReaders.action(xp, capture.skills.get(xp.skill())), "Action bar", clock.millis());
            changed();
        });
    }

    private boolean ready() {
        return capture != null && values.get(SkyblockValues.PROFILE).filter(book.current().name()::equals).isPresent();
    }

    private void select(String name) {
        String fallback = Profiles.nameKey(values, name);
        String key = values.get(SkyblockValues.PROFILE_ID)
                .filter(k -> Profiles.alpha(k) == Profiles.alpha(fallback)).orElse(fallback);
        if (key.equals(book.current().key())) return;
        if (Profiles.isMember(key) && account.label(key).isEmpty()) account.setLabel(key, "1");
        settle();
        boolean identifying = !key.equals(fallback) && book.current().key().equals(fallback);
        ProfileCapture early = identifying ? capture : null;
        if (!identifying) save();
        if (screen != null) screen.close();
        if (!key.equals(fallback)) book.forget(fallback);
        inventory = null;
        boolean first = capture == null, listed = book.lists(key, name);
        // A name-only sheet from an earlier join is older than the sheet its ID will bring. Do not mix it in.
        boolean nameOnly = key.equals(fallback);
        book.select(key, name, nameOnly ? ProfileSheet.empty("", "")
                : ProfileSheetCodec.load(tracker.label(key).orElse("")), nameOnly);
        net.select(key, identifying, book.current().mode(), nameOnly);
        restore(early);
        if (first) present();
        // Its next save comes on its own. Only a new profile's name is wanted at once: /sbu pv offers it.
        if (!listed) save();
    }

    /**
     * After a warp the sidebar, tab list and worn items can come before the profile name. They belong to
     * this connection. Values of other features may still be the previous profile's until the ID arrives.
     */
    private void present() {
        for (var read : READS) {
            if (read.name.startsWith("skyblock.")) {
                values.get(read.id).ifPresent(v -> {
                    capture.value(read.name, v, clock.millis());
                    net.value(read.name, v, true);
                });
            }
        }
        changed();
    }

    private void restore(ProfileCapture early) {
        capture = new ProfileCapture(book.current(), context.service(Prices.class));
        if (early != null) {
            // The join name can precede the UUID. Preserve readings taken during that gap.
            capture.rows.putAll(early.rows);
            capture.skills.putAll(early.skills);
            capture.facts.putAll(early.facts);
            if (!early.mode.isEmpty()) capture.mode = early.mode;
            if (early.facts.containsKey("items.sack_stock")) capture.sackTotal = early.sackTotal;
        }
        Profiles.key(values).flatMap(context.service(PetHistory.class)::last).ifPresent(p -> {
            if (!p.dismissed()) {
                capture.value("pet.name", p.name(), clock.millis());
                capture.value("pet.level", p.level(), clock.millis());
                capture.value("pet.rarity", p.rarity(), clock.millis());
                capture.value("pet.item", p.item(), clock.millis());
            } else capture.value("pet.name", null, clock.millis());
        });
        capture.dirty = true;
        changed();
    }

    private void changed() {
        if (!capture.dirty) return;
        capture.sum();
        changedAt = clock.millis();
        waiting = true;
        if (menu != null) settle();
        publish();
        schedule();
    }

    /** Copies what was read into the book. An open screen, a save or another profile needs it, a new purse does not. */
    private void settle() {
        if (!waiting) return;
        waiting = false;
        book.update(capture.build(book.current(), changedAt));
    }

    private void publish() {
        var sheet = book.current();
        long total = waiting ? capture.total : sheet.worth();
        var pages = waiting ? ProfilePages.known(capture.rows, total, capture.mode) : ProfilePages.known(sheet);
        profiles.set((long) book.count());
        sections.set((long) pages.size() + (net.visible() ? 1 : 0));
        SkillReaders.average(waiting ? capture.skills : sheet.skills()).ifPresentOrElse(average::set, average::clear);
        if (total > 0) worth.set(total);
        else worth.clear();
        if (menu != null) menu.changed();
    }

    private void schedule() {
        unsaved = true;
        if (pending == null) pending = context.scheduler().after(600, () -> {
            pending = null;
            save();
        });
    }

    private void save() {
        if (!unsaved) return;
        if (pending != null) pending.close();
        pending = null;
        settle();
        var sheet = book.current();
        if (!sheet.key().isEmpty() && !sheet.provisional()) tracker.setLabel(sheet.key(), ProfileSheetCodec.save(sheet));
        net.save();
        settings.set(SHEETS, book.save());
        unsaved = false;
    }

    private void show(Map<String, Object> fields) {
        if (screen != null) return;
        // Until the ID comes, the trackers may hold what no profile owns yet.
        if (ready() && !book.current().provisional()) {
            capture.saved(SavedPages.read(context.service(Trackers.class)));
            changed();
        }
        settle();
        var command = ProfileCommand.run(fields.getOrDefault("profile", "").toString());
        var alerts = context.service(Alerts.class);
        if (!command.error().isEmpty()) {
            alerts.chat(command.error());
            return;
        }
        ProfileSheet target = book.current();
        if (!command.profile().isEmpty() && !command.list()) {
            var others = book.others();
            target = book.profiles().stream().filter(p -> (ProfileCommand.choice(p) + others.get(p.key())).equalsIgnoreCase(command.profile()))
                    .findFirst().orElse(null);
            if (target == null) {
                alerts.chat("No profile \"" + command.profile() + "\". See /sbu pv list");
                return;
            }
        }
        if (target.key().isBlank() || !net.visible() && book.profiles().stream().allMatch(p -> ProfilePages.known(p).isEmpty())) {
            alerts.chat("Nothing to show yet. Open /skills, /wardrobe, /pets, /accessories or /equipment first.");
            return;
        }
        var model = new ProfileMenu(book, target.key(), command.list(), clock::millis, () -> screen.close(), () -> {
            screen = null;
            menu = null;
            open.set(false);
        });
        model.attach(net, command.list());
        context.service(ClientMenus.class).open(context.featureId(), model).ifPresent(handle -> {
            screen = handle;
            menu = model;
            open.set(true);
        });
    }
}
