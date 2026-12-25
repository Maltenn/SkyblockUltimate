package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * What the current data means for this mod version today: which features and patterns are
 * switched off, which pattern expressions are replaced, which notices to show. Everything here
 * only restricts or corrects; nothing can switch a feature on.
 */
public record RemoteDirectives(List<KillSwitchEntry> featureKills, List<KillSwitchEntry> patternKills,
        Map<Id, PatternOverride> patternOverrides, List<Notice> notices, List<WayFix> ways) {
    public static final RemoteDirectives NONE = new RemoteDirectives(List.of(), List.of(), Map.of(), List.of());

    public RemoteDirectives(List<KillSwitchEntry> featureKills, List<KillSwitchEntry> patternKills,
            Map<Id, PatternOverride> patternOverrides, List<Notice> notices) {
        this(featureKills, patternKills, patternOverrides, notices, List.of());
    }

    public RemoteDirectives {
        featureKills = List.copyOf(featureKills);
        patternKills = List.copyOf(patternKills);
        patternOverrides = Map.copyOf(patternOverrides);
        notices = List.copyOf(notices);
        ways = List.copyOf(ways);
    }

    /** The kill switch entry that switches this feature off, if any (its reason is shown to the player). */
    public Optional<KillSwitchEntry> featureKill(Id feature) {
        return featureKills.stream().filter(e -> e.covers(feature)).findFirst();
    }

    public boolean isFeatureKilled(Id feature) {
        return featureKill(feature).isPresent();
    }

    /** {@link #isPatternKilled} for asking often: quick however long the list is. */
    public Predicate<Id> patternKillTest() {
        var index = KillSwitchEntry.index(patternKills);
        return key -> index.apply(key).isPresent();
    }

    public boolean isPatternKilled(Id key) {
        return patternKills.stream().anyMatch(e -> e.covers(key));
    }
}
