package dev.weft.loader.mod;

import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.ModDependency;
import net.fabricmc.loader.api.metadata.version.VersionInterval;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;

import java.util.Collection;
import java.util.List;

/** A dependency uses the version grammar of the manifest that declared it. */
public record ModRequirement(ModDependency.Kind kind, String id, String expression,
                             List<VersionPredicate> fabricPredicates) {
    static ModRequirement weft(ModDependency.Kind kind, String id, String expression) {
        return new ModRequirement(kind, id, expression, null);
    }

    static ModRequirement fabric(ModDependency.Kind kind, String id, List<String> alternatives)
            throws VersionParsingException {
        return new ModRequirement(kind, id, alternatives.isEmpty() ? "[]" : String.join(" || ", alternatives),
                List.copyOf(VersionPredicate.parse(alternatives)));
    }

    public boolean matches(String actual) {
        return fabricPredicates == null ? VersionConstraint.matches(expression, actual)
                : matchesFabric(parseVersion(actual));
    }

    public boolean matches(Version actual) {
        return fabricPredicates == null ? VersionConstraint.matches(expression, actual.getFriendlyString())
                : matchesFabric(actual);
    }

    private boolean matchesFabric(Version version) {
        return fabricPredicates.stream().anyMatch(predicate -> predicate.test(version));
    }

    /** The upstream parser also represents non-semantic version strings. */
    public static Version parseVersion(String version) {
        try {
            return Version.parse(version);
        } catch (VersionParsingException e) {
            throw new IllegalArgumentException("Invalid version '" + version + "'", e);
        }
    }

    /** Fabric predicates for metadata consumers; Weft constraints keep their own matching semantics. */
    public Collection<VersionPredicate> predicates() {
        if (fabricPredicates != null) {
            return fabricPredicates;
        }
        try {
            return List.copyOf(VersionPredicate.parse(List.of(expression.split("\\s*\\|\\|\\s*"))));
        } catch (VersionParsingException unrepresentable) {
            return List.of();
        }
    }

    public List<VersionInterval> versionIntervals() {
        List<VersionInterval> intervals = List.of();
        for (VersionPredicate predicate : predicates()) {
            VersionInterval interval = predicate.getInterval();
            if (interval != null) intervals = VersionInterval.or(intervals, interval);
        }
        return List.copyOf(intervals);
    }
}
