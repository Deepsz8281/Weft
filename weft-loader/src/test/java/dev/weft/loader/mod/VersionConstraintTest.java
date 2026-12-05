package dev.weft.loader.mod;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VersionConstraintTest {
    @ParameterizedTest
    @CsvSource({
            "26.1.2, 26.1.2, true",
            "26.1.2, 26.1.3, false",
            "=snapshot-name, snapshot-name, true",
            "*, snapshot-name, true",
            ">=0.1.0, 0.1.0, true",
            ">0.9.0, 0.10.0, true",
            ">=0.1.0, 0.1.0-rc.2, false",
            "<=0.1.0-rc.10, 0.1.0-rc.2, true",
            "<0.1.0-alpha, 0.1.0-2, true",
            ">=0.1.0, 0.1.0+build.1, true",
            ">=0.1.0, snapshot-name, false",
            "<0.1.0, snapshot-name, false",
            ">=0.2.0 <0.3.0, 0.2.5, true",
            ">=0.2.0 <0.3.0, 0.3.0, false",
            "^1.2.3, 1.9.0, true",
            "^1.2.3, 2.0.0, false",
            "^1.2.3, 1.2.2, false",
            "^0.2.3, 0.2.9, true",
            "^0.2.3, 0.3.0, false",
            "^0.0.3, 0.0.4, false",
            "^1.0.0, 2.0.0-alpha, false",
            "~1.4.2, 1.4.9, true",
            "~1.4.2, 1.5.0, false",
            "~1, 1.9, true",
            "1.2.x, 1.2.7, true",
            "1.2.x, 1.3.0, false",
            "1.*, 1.0.1, true",
            "'1.0.0 || >=2.0.0', 2.1.0, true",
            "'1.0.0 || >=2.0.0', 1.5.0, false"
    })
    void compares(String expression, String actual, boolean expected) {
        assertEquals(expected, VersionConstraint.matches(expression, actual));
    }

    @ParameterizedTest
    @CsvSource({"'>=1 snapshot'", "'||'", "'^snapshot'", "'1.*.2'", "'>1.x'"})
    void rejects(String expression) {
        assertThrows(IllegalArgumentException.class, () -> VersionConstraint.validate(expression));
    }
}
