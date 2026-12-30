package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.FactionQuest.State.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "combat.crimson_quests", islands = {"crimson_isle", "kuudras_hollow", "kuudra"})
public final class CrimsonQuests implements Feature {
    private static final String ID = "combat.crimson_quests";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> HIDE_CLAIMED = Setting.toggle(ID + ".hide_claimed", true).onlyIf(HUD);
    public static final Setting<Boolean> READY_LINE = Setting.toggle(ID + ".ready_line", true);
    public static final Setting<Boolean> TITLE_LINE = Setting.toggle(ID + ".title_line", true);
    public static final Setting<Boolean> DAILY_ROWS = Setting.toggle(ID + ".daily_rows", true).onlyIf(HUD);
    public static final Setting<Boolean> LEAD = Setting.toggle(ID + ".lead", true);
    public static final Setting<Boolean> PLAN = Setting.toggle(ID + ".plan", true).onlyIf(LEAD);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> OTHERS = Setting.toggle(ID + ".others", false);

    public static final ValueKey<String> FACTION = ValueKey.of("combat.crimson_faction", String.class);
    public static final ValueKey<Long> REPUTATION = ValueKey.of("combat.crimson_reputation", Long.class);
    public static final ValueKey<String> TITLE = ValueKey.of("combat.crimson_title", String.class);
    public static final ValueKey<Long> REP_TO_NEXT = ValueKey.of("combat.crimson_rep_to_next", Long.class);
    public static final ValueKey<Long> REP_TODAY = ValueKey.of("combat.crimson_rep_today", Long.class);
    public static final ValueKey<String> NEXT_KUUDRA_TIER = ValueKey.of("combat.crimson_next_kuudra_tier", String.class);
    public static final ValueKey<Long> REP_TO_KUUDRA = ValueKey.of("combat.crimson_rep_to_kuudra", Long.class);
    public static final ValueKey<Long> QUESTS_OPEN = ValueKey.of("combat.crimson_quests_open", Long.class);
    public static final ValueKey<Long> QUESTS_READY = ValueKey.of("combat.crimson_quests_ready", Long.class);
    public static final ValueKey<Long> QUESTS_CLAIMED = ValueKey.of("combat.crimson_quests_claimed", Long.class);
    public static final ValueKey<Long> DAILY_KUUDRA_LEFT = ValueKey.of("combat.crimson_daily_kuudra_left", Long.class);
    public static final ValueKey<Long> DAILY_MINIBOSSES_LEFT = ValueKey.of("combat.crimson_daily_minibosses_left", Long.class);
    public static final ValueKey<Element> CARD = ValueKey.of("combat.crimson_quests_card", Element.class);
    public static final ValueKey<Boolean> RECENT = ValueKey.of("combat.crimson_quests_recent", Boolean.class);
    static final ValueKey<QuestPlan> NEXT = ValueKey.of("combat.crimson_quests_next", QuestPlan.class);
    private static final ValueKey<String> GUSHER = ValueKey.of("fishing.gusher_window", String.class);
    private static final ValueKey<Long> GUSHER_SECONDS = ValueKey.of("fishing.gusher_seconds", Long.class);
    private static final ValueKey<String> BAIT = ValueKey.of("fishing.bait_type", String.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("fishing.trophy_total", Long.class);
    static final ValueKey<String> LAST = ValueKey.of("fishing.trophy_last", String.class);

    /** A quest that got ready in Kuudra's Hollow, where there is no board. */
    private static final class Finished {
        private Instant at;
        private String profile = "";
    }
    private static final AcrossWarps<Finished> FINISHED = new AcrossWarps<>(Finished::new);
    /** Chests and the way back take a while. Later than this the player came for something else. */
    private static final Duration BACK = Duration.ofMinutes(10);

    /** Where Pomtair stands. The tab list tells of the reputation some seconds later. */
    private static final Vec3 POMTAIR = new Vec3(-569.5, 120, -775.5);
    private static final double BESIDE = 12;
    /** Seconds after walking away from him in which 50 reputation are still his. Short: a quest at the board gives 50 too. */
    private static final int LINGER = 10;
    /** Blocks around a Town Board in which a menu can be its own. */
    private static final double AT_BOARD = 8;

    private ValuePublisher<String> factionOut;
    private ValuePublisher<Long> reputationOut;
    private ValuePublisher<String> titleOut;
    private ValuePublisher<Long> repToNextOut;
    private ValuePublisher<Long> repTodayOut;
    private ValuePublisher<String> nextKuudraTierOut;
    private ValuePublisher<Long> repToKuudraOut;
    private ValuePublisher<Long> questsOpenOut;
    private ValuePublisher<Long> questsReadyOut;
    private ValuePublisher<Long> questsClaimedOut;
    private ValuePublisher<Long> dailyKuudraLeftOut;
    private ValuePublisher<Long> dailyMinibossesLeftOut;
    private ValuePublisher<Element> questsCardOut;
    private ValuePublisher<Boolean> questsRecentOut;
    private ValuePublisher<QuestPlan> nextOut;
    private final Set<String> unknown = new HashSet<>();
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private Alerts alerts;
    private OneVoice voice;
    private Triggers triggers;
    private Prices prices;
    private HelpOffers.Handle help;
    private boolean carrying;
    private PlayerPosition player;
    private Scheduler scheduler;
    private Subscription timer;
    private FactionQuestBook book;
    private InstantSource clock;
    private QuestLead lead;
    private QuestPanel panel;
    /** The quest marked as next beside the Town Board. */
    private String shown;
    private MenuPanels panels;
    private final FactionQuestCard card = new FactionQuestCard();
    private boolean isle, hollow, active, questsSeen, profileKnown;
    private KeyFaction baseline;
    private Long total;
    private InventorySnapshot inventory;
    private List<String> previousLines;
    private TabList lastTab;
    /** Seconds left of {@link #LINGER}. */
    private int lingers;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        help = context.own(context.service(HelpOffers.class).open(context.featureId()));
        player = context.service(PlayerPosition.class);
        scheduler = context.scheduler();
        clock = context.service(InstantSource.class);
        nextOut = context.own(values.publish(NEXT));
        lead = new QuestLead(context, quest -> QuestNeeds.later(quest, now(quest)), this::next);
        panel = new QuestPanel(this::pick);
        panels = context.service(MenuPanels.class);
        context.own(panels.add(context.featureId(), contents -> beside(contents), panel::part));
        context.own(context.service(ModCommands.class).add(context.featureId(), "faction", new ModCommands.Command() {
            @Override public String run(String input) { return command(input); }
            @Override public List<String> suggest(String typed) {
                var words = new ArrayList<>(List.of("next", "stop"));
                if (book != null && questsSeen) for (var quest : book.quests.values())
                    if (quest.state() == TODO) words.add(quest.name());
                return words;
            }
        }));
        factionOut = context.own(values.publish(FACTION));
        reputationOut = context.own(values.publish(REPUTATION));
        titleOut = context.own(values.publish(TITLE));
        repToNextOut = context.own(values.publish(REP_TO_NEXT));
        repTodayOut = context.own(values.publish(REP_TODAY));
        nextKuudraTierOut = context.own(values.publish(NEXT_KUUDRA_TIER));
        repToKuudraOut = context.own(values.publish(REP_TO_KUUDRA));
        questsOpenOut = context.own(values.publish(QUESTS_OPEN));
        questsReadyOut = context.own(values.publish(QUESTS_READY));
        questsClaimedOut = context.own(values.publish(QUESTS_CLAIMED));
        dailyKuudraLeftOut = context.own(values.publish(DAILY_KUUDRA_LEFT));
        dailyMinibossesLeftOut = context.own(values.publish(DAILY_MINIBOSSES_LEFT));
        questsCardOut = context.own(values.publish(CARD));
        questsRecentOut = context.own(values.publish(RECENT));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Faction quests")
                .placement(Placement.below(Id.of("combat.ashfang"), 4)).show(Show.WHEN_ACTIVE)
                .happening(r -> r.get(RECENT).orElse(false) || r.get(QUESTS_OPEN).orElse(0L) > 0
                        || r.get(QUESTS_READY).orElse(0L) > 0)
                .content(r -> r.get(CARD).orElse(Element.EMPTY))
                .preview(CARD, FactionQuestCard.preview()).preview(RECENT, true).build()));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.quest_plan").name("Next faction quest")
                .placement(Placement.below(Id.of("combat.crimson_npcs"), 4)).show(Show.WHEN_ACTIVE)
                .happening(r -> r.get(NEXT).isPresent())
                .content(r -> r.get(NEXT).map(QuestPlan::render).orElse(Element.EMPTY))
                .preview(NEXT, QuestPlan.preview()).build()));
        var state = context.service(SkyblockState.class);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> arrive()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            boolean first = !profileKnown && id.isPresent() && isle;
            boolean late = first && (questsSeen || baseline != null);
            boolean led = first && lead.leading();
            // The name of the profile comes seconds after the items, and they are not sent again.
            var held = first ? inventory : null;
            reload();
            inventory = held;
            if (late) tab(state);
            // A quest got ready in those seconds, so its way to the board began already.
            if (led && !lead.leading() && settings.get(LEAD)) lead.ready(book);
        }));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) reload();
        });
        context.on(TabWidgetChanged.class, event -> {
            if (isle && event.widget().isPresent() && (event.name().endsWith("Reputation")
                    || event.name().equals("Faction Quests"))) tab(state);
        });
        context.on(InventorySnapshot.class, this::inventory);
        context.own(values.observe(SackStock.STOCK, ignored -> stock(true)));
        context.own(values.observe(TOTAL, value -> trophy(value.orElse(null))));
        context.own(values.observe(KuudraSupplies.PHASE, ignored -> run()));
        context.own(values.observe(KuudraHealth.TIER, ignored -> run()));
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), RescuePatterns.DONE, m -> {
            if (isle && questsSeen) change(() -> book.completed(m.group("type")));
        }));
        context.own(chat.on(context.featureId(), CrimsonPatterns.DOWN, m -> {
            if (isle) CrimsonBoss.byName(m.group("name")).ifPresent(boss -> change(() -> book.kill(boss)));
        }));
        // Counts also with every Kuudra feature off. The phase says it as well, sometimes earlier.
        context.own(chat.on(context.featureId(), KuudraPatterns.DOWN, m -> finished()));
        for (var setting : List.of(HUD, HIDE_CLAIMED, DAILY_ROWS))
            context.own(settings.onChange(setting, ignored -> card()));
        context.own(settings.onChange(LEAD, on -> {
            if (!on) lead.stop();
        }));
        context.own(settings.onChange(PLAN, ignored -> next()));
        context.own(scheduler.every(20, this::beside));
        reload();
        if (isle) tab(state);
    }

    private boolean atPomtair() {
        return player.feet().filter(feet -> feet.distanceTo(POMTAIR) <= BESIDE).isPresent();
    }

    /** Once a second, and only for a Barbarian on the isle whose errand is open. */
    private void beside() {
        if (!isle || !book.pomtairLeft()) lingers = 0;
        else if (atPomtair()) lingers = LINGER;
        else if (lingers > 0) lingers--;
    }

    private void reload() {
        profileKnown = values.get(SkyblockValues.PROFILE_ID).isPresent();
        book = FactionQuestBook.decode(tracker.label("book").orElse(""));
        arrive();
    }

    private void arrive() {
        String location = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        isle = location.equals("crimson_isle");
        hollow = location.equals("kuudras_hollow");
        lead.end();
        help.clear();
        lingers = 0;
        carrying = false;
        active = false;
        questsSeen = false;
        previousLines = null;
        lastTab = null;
        baseline = null;
        inventory = null;
        total = values.get(TOTAL).orElse(null);
        if (timer != null) timer.close();
        timer = null;
        for (var publisher : List.of(
                factionOut, reputationOut, titleOut, repToNextOut,
                repTodayOut, nextKuudraTierOut, repToKuudraOut, questsOpenOut,
                questsReadyOut, questsClaimedOut, dailyKuudraLeftOut, dailyMinibossesLeftOut,
                questsCardOut, questsRecentOut)) publisher.clear();
        if (isle && book.faction != null) publish();
    }

    private void tab(SkyblockState state) {
        // TabState posts one event per changed widget, all with the same complete snapshot.
        if (state.tabList() == lastTab) return;
        lastTab = state.tabList();
        var before = Map.copyOf(book.quests);
        boolean live = questsSeen;
        boolean reset = false;
        KeyFaction side = null;
        Long count = null;
        for (var widget : lastTab.widgets()) {
            var header = LineMatcher.once(KuudraKeyPatterns.HEADER, widget.header());
            if (header != null) {
                side = KeyFaction.fromName(header.group("faction"));
                count = KuudraKeyPatterns.reputation(widget.lines());
            }
            if (widget.name().equals("Faction Quests") && !widget.lines().equals(previousLines)) {
                previousLines = widget.lines();
                reset = book.tab(previousLines, name -> {
                    if (unknown.add(name)) System.getLogger(getClass().getName())
                            .log(System.Logger.Level.DEBUG, "Unrecognized faction quest {0}", name);
                });
                questsSeen |= !book.quests.isEmpty() && !previousLines.isEmpty();
                fetch();
            }
        }
        if (reset && live) triggers.fire(Id.of("combat.crimson_quests_new_day"), Map.of());
        if (side != null) {
            book.faction = side;
            if (baseline != side) baseline = null;
            if (count != null) {
                Long old = book.reputation.put(side, count);
                if (!reset && baseline == side && old != null && !old.equals(count)) reputation(old, count);
                baseline = side;
            }
        }
        if (reset) lead.stop();
        if (live && !reset) transitions(before);
        save();
        if (!live && questsSeen) back();
    }

    /** From the Hollow with a finished quest, or on with the plan. */
    private void back() {
        var finished = FINISHED.of(values);
        if (lead.resume(book)) {
            finished.at = null;
            return;
        }
        if (finished.at == null || !finished.profile.equals(profile())) return;
        boolean lately = !clock.instant().isAfter(finished.at.plus(BACK));
        finished.at = null;
        if (lately && settings.get(LEAD)) lead.ready(book);
    }

    private String profile() { return values.get(SkyblockValues.PROFILE_ID).orElse(""); }

    private void reputation(long old, long count) {
        wake();
        book.today += Math.max(0, count - old);
        // No recording has his words, but nothing else beside him gives exactly this. Who walks on at once is still meant.
        if (count - old == FactionQuestBook.POMTAIR && book.pomtairLeft() && (lingers > 0 || atPomtair())) book.pomtair = true;
        String title = FactionTitles.title(count);
        if (count > old && !title.equals(FactionTitles.title(old))) {
            triggers.fire(Id.of("combat.crimson_title"), Map.of("title", title, "reputation", count, "faction", faction()));
            if (settings.get(TITLE_LINE)) alerts.line("Now " + title + " with the " + book.side() + "s", 4);
        }
    }

    private void inventory(InventorySnapshot snapshot) {
        if (!isle) return;
        boolean live = inventory != null;
        inventory = snapshot;
        stock(live);
        if (carrying) offerFetch("");
    }

    private void stock(boolean live) {
        if (!isle || !questsSeen || !book.fetching()) return;
        if (live) change(this::fetch);
        else {
            fetch();
            save();
        }
    }

    private void fetch() {
        if (inventory == null || !book.fetching()) return;
        // Only the names asked for: most changes of the inventory have nothing to do with a quest.
        var counts = new HashMap<String, Long>();
        for (var item : inventory.slots().values()) {
            var quest = book.quests.get(item.name());
            if (quest != null && quest.open(FactionQuest.Category.Fetch)) counts.merge(item.name(), (long) item.count(), Long::sum);
        }
        book.fetch(counts, values.get(SackStock.STOCK).orElse(new SackStock(List.of())));
    }

    /** Offers to take what a Fetch quest still lacks out of the sacks. */
    private void offerFetch(String readyName) {
        carrying = false;
        if (isle && questsSeen && inventory != null) {
            for (var quest : book.quests.values()) {
                if (quest.category() != FactionQuest.Category.Fetch || quest.state() != READY) continue;
                long held = 0;
                for (var item : inventory.slots().values()) if (item.name().equals(quest.name())) held += item.count();
                long missing = book.toCarry(quest, held);
                var entry = values.get(SackStock.STOCK).flatMap(stock -> stock.forName(quest.name()));
                if (missing == 0 || entry.isEmpty() || entry.get().amount() < missing) continue;
                var id = entry.get().itemId().or(() -> prices.idForName(quest.name()));
                if (id.isEmpty()) continue;
                carrying = true;
                help.set(new HelpOffers.Fetch(id.get(), missing), quest.name().equals(readyName)
                        ? quest.name() + " · " + entry.get().amount() + " in sacks" : "", 600_000);
                return;
            }
        }
        help.clear();
    }

    private void trophy(Long next) {
        Long old = total;
        total = next;
        if (!isle || !questsSeen) return;
        if (old != null && next != null && next > old)
            values.get(LAST).ifPresent(fish -> change(() -> book.caught(fish)));
        else if (old == null || next == null) card();
    }

    private void run() {
        if ("done".equals(values.get(KuudraSupplies.PHASE).orElse(""))) finished();
    }

    private void finished() {
        if (!hollow) return;
        var tier = KeyTier.byNumber((int) KuudraPatterns.tier(values));
        if (tier != null) change(() -> book.finish(tier));
    }

    private void menu(Menu menu) {
        if (!isle || !questsSeen || !atBoard()) return;
        menu.item(22).ifPresent(item -> {
            var before = Map.copyOf(book.quests);
            if (book.board(menu.title(), item.lore())) {
                wake();
                transitions(before);
                save();
            }
        });
        if (settings.get(LEAD) && book.page(menu.title())) lead.board(book);
    }

    private boolean atBoard() {
        var feet = player.feet().orElse(null);
        if (feet != null) return Arrays.stream(KeyFaction.values())
                .anyMatch(side -> feet.distanceTo(QuestPlace.board(side).point()) <= AT_BOARD);
        String area = values.get(SkyblockValues.AREA).orElse("");
        return area.equals("Community Center") || area.equals("Dragontail");
    }

    /** The day's quests beside the Town Board. */
    private Element beside(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        if (!isle || menu == null || !settings.get(PANEL) || !atBoard()
                || !FactionQuestPatterns.PAGE.compiled().matcher(menu.title()).matches()) return Element.EMPTY;
        return panel.draw(questsSeen ? book.quests.values().stream().map(this::plan).toList() : List.of(), lead.quest());
    }

    private QuestPlan plan(FactionQuest quest) {
        return new QuestPlan(quest, QuestNeeds.of(quest, now(quest)), book.count(TODO));
    }

    private QuestNeeds.Now now(FactionQuest quest) {
        // Said when it matters: on the way they need it.
        boolean armor = quest.category() == FactionQuest.Category.Dojo && lead.there() && lead.quest() == quest && (values.get(SkyblockValues.ARMOR_HELMET).isPresent() || values.get(SkyblockValues.ARMOR_CHESTPLATE).isPresent()
                || values.get(SkyblockValues.ARMOR_LEGGINGS).isPresent() || values.get(SkyblockValues.ARMOR_BOOTS).isPresent());
        Double buy = null;
        if (quest.open(FactionQuest.Category.Fetch) && prices.valuation() != Valuation.NPC) {
            var each = prices.idForName(quest.name()).map(prices::bazaarBuy).orElse(OptionalDouble.empty());
            if (each.isPresent()) buy = each.getAsDouble() * (quest.amount() - quest.progress());
        }
        return new QuestNeeds.Now(inventory, armor, values.get(SkyblockValues.MAX_MANA).orElse(null),
                values.get(BAIT).orElse(""), values.get(GUSHER).orElse(""), values.get(GUSHER_SECONDS).orElse(null),
                values.get(SkyblockValues.TIME).orElse(""), boss -> values.get(CrimsonMinibosses.state(boss)).orElse(""),
                boss -> values.get(CrimsonMinibosses.seconds(boss)).orElse(null), buy);
    }

    /** The small card on the way: only while a quest is led to, and never beside the card of a rescue mission. */
    private void next() {
        var quest = lead.quest();
        if (!Objects.equals(shown, quest == null ? null : quest.name())) {
            shown = quest == null ? null : quest.name();
            panels.refresh();
        }
        if (quest == null || !settings.get(PLAN) || values.get(Rescue.ACTIVE).orElse(false)) nextOut.clear();
        else {
            var plan = plan(quest);
            if (!plan.equals(values.get(NEXT).orElse(null))) nextOut.set(plan);
        }
    }

    private void pick(FactionQuest quest) {
        lead.pick(book, quest.name());
        panels.refresh();
    }

    private String command(String input) {
        if (!isle) throw new IllegalArgumentException("Only on the Crimson Isle");
        if (!questsSeen) throw new IllegalArgumentException("Turn on Faction Quests in /tab first");
        String word = input.strip().toLowerCase(Locale.ROOT);
        if (word.equals("stop")) {
            lead.stop();
            return "No more way to faction quests";
        }
        if (word.isEmpty()) {
            if (!lead.planning()) lead.board(book);
        } else if (word.equals("next")) lead.skip(book);
        else pick(book.quests.values().stream().filter(q -> q.state() == TODO && q.name().toLowerCase(Locale.ROOT).contains(word))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("No open quest \"" + input.strip() + "\"")));
        if (book.count(TODO) == 0) return book.count(READY) > 0 ? "All done, claim them at the Town Board" : "No faction quests left today";
        var quest = lead.quest();
        return quest == null ? book.count(TODO) + " faction quests open" : "Next: " + quest.requirement();
    }

    private void change(Runnable mutation) {
        var before = Map.copyOf(book.quests);
        int marks = book.runs.size() + book.kills.size();
        mutation.run();
        if (before.equals(book.quests) && marks == book.runs.size() + book.kills.size()) return;
        if (questsSeen || hollow) transitions(before);
        save();
    }

    private void transitions(Map<String, FactionQuest> before) {
        for (var q : book.quests.values()) {
            var old = before.get(q.name());
            if (old == null || old.equals(q)) continue;
            if (isle) wake();
            if (book.faction == null || old.state() == q.state() || q.state() == TODO) continue;
            boolean ready = q.state() == READY;
            if (ready && hollow) {
                var finished = FINISHED.of(values);
                finished.at = clock.instant();
                finished.profile = profile();
            } else if (ready && settings.get(LEAD)) lead.ready(book);
            triggers.fire(Id.of(ready ? "combat.crimson_quest_ready" : "combat.crimson_quest_claimed"),
                    Map.of("category", q.category().name().toLowerCase(Locale.ROOT), "name", q.name(), "faction", faction()));
            boolean told = q.category() == FactionQuest.Category.Dojo
                    && voice.told(OneVoice.DOJO_QUEST, Duration.ofMinutes(1));
            if (ready && isle) offerFetch(settings.get(READY_LINE) ? q.name() : "");
            if (ready && !told && settings.get(READY_LINE)) alerts.line(q.category() + " quest ready · Town Board", 4);
        }
    }

    private String faction() { return book.faction.name().toLowerCase(Locale.ROOT); }

    private void wake() {
        active = true;
        questsRecentOut.set(true);
        if (timer != null) timer.close();
        timer = scheduler.after(400, () -> {
            questsRecentOut.clear();
            timer = null;
            if (book.count(TODO) + book.count(READY) == 0) questsCardOut.clear();
        });
    }

    private void save() {
        tracker.setLabel("book", book.encode());
        lead.update();
        panels.refresh();
        offerFetch("");
        if (isle && book.faction != null) publish();
    }

    private static <T> void set(ValuePublisher<T> out, T value) {
        if (value == null) out.clear();
        else out.set(value);
    }

    private void publish() {
        factionOut.set(faction());
        Long rep = book.rep();
        set(reputationOut, rep);
        set(titleOut, rep == null ? null : FactionTitles.title(rep));
        var next = rep == null ? null : FactionTitles.next(rep);
        set(repToNextOut, rep == null ? null : next == null ? 0L : next.gate - rep);
        repTodayOut.set(book.today);
        var gate = book.reputation.isEmpty() ? null : FactionTitles.next(book.best());
        set(nextKuudraTierOut, gate == null ? null : gate.label);
        set(repToKuudraOut, gate == null ? null : gate.gate - book.best());
        questsOpenOut.set(book.count(TODO));
        questsReadyOut.set(book.count(READY));
        questsClaimedOut.set(book.count(CLAIMED));
        dailyKuudraLeftOut.set((long) book.remaining().size());
        dailyMinibossesLeftOut.set((long) CrimsonBoss.values().length - book.kills.size());
        card();
    }

    private void card() {
        if (!isle || !active || !settings.get(HUD)
                || timer == null && book.count(TODO) + book.count(READY) == 0) {
            questsCardOut.clear();
            return;
        }
        var content = card.draw(book, settings.get(HIDE_CLAIMED), settings.get(DAILY_ROWS),
                total != null && values.get(LAST).isPresent(), inventory != null);
        set(questsCardOut, content.equals(Element.EMPTY) ? null : content);
    }
}
