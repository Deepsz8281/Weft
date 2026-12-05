package dev.weft.loader.mod;

import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.ModDependency.Kind;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FabricVersionTest {
    @Test
    void fabricCaretAndTildeUseMajorAndMinorEvenAtZero() throws VersionParsingException {
        assertTrue(VersionPredicate.parse("^0.2.3").test(Version.parse("0.9.0")));
        assertFalse(VersionConstraint.matches("^0.2.3", "0.9.0"));
        assertFalse(VersionPredicate.parse("~1").test(Version.parse("1.9")));
        assertTrue(VersionPredicate.parse("~26.1-").test(Version.parse("26.1.2")));
        assertFalse(VersionPredicate.parse("~26.1-").test(Version.parse("26.2-rc.1")));
    }

    @Test
    void alternativesAndConjunctionsMatchSemVerAndOpaqueVersions() throws VersionParsingException {
        var dep = ModRequirement.fabric(Kind.DEPENDS, "dependency", List.of(">=1.2 <1.3", "=release candidate"));
        assertTrue(dep.matches("1.2.0+metadata"));
        assertFalse(dep.matches("1.3"));
        assertFalse(dep.matches("1.2.0-rc.1"));
        assertTrue(VersionPredicate.parse("opaque-build").test(Version.parse("opaque-build")));
        assertFalse(VersionPredicate.parse("1.x").test(Version.parse("2")));
        assertTrue(VersionPredicate.parse("1.x").test(Version.parse("1.0-rc.1")));
        assertThrows(VersionParsingException.class, () -> VersionPredicate.parse(">1.x"));
        assertTrue(Version.parse("1.2-rc.10").compareTo(Version.parse("1.2-rc.2")) > 0);
        assertEquals("metadata", SemanticVersion.parse("1.2.0+metadata").getBuildKey().orElseThrow());
    }
}
