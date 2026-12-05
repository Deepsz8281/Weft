package dev.weft.loader.mod;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Version constraints for {@code depends}, {@code breaks} and {@code recommends}.
 *
 * <p>Grammar: alternatives separated by {@code ||}; each alternative is one or more whitespace-separated
 * comparators that must all match. A comparator is {@code *}, an exact version (optionally {@code =}),
 * {@code >}, {@code >=}, {@code <}, {@code <=}, {@code ^} or {@code ~} followed by a dotted numeric version,
 * or a numeric wildcard such as {@code 1.2.x} / {@code 1.2.*}. Non-numeric exact versions must stand alone.
 */
final class VersionConstraint {
    private static final Pattern COMPARATOR = Pattern.compile("(>=|<=|>|<|=|\\^|~)?([A-Za-z0-9*][A-Za-z0-9._+*-]*)");
    private static final Pattern NUMERIC = Pattern.compile(
            "([0-9]+(?:\\.[0-9]+)*)(?:-([A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*))?(?:\\+[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*)?");
    private static final Pattern WILDCARD = Pattern.compile("((?:[0-9]+\\.)*)[xX*]");

    private VersionConstraint() {}

    static void validate(String expression) {
        parse(expression);
    }

    static boolean matches(String expression, String actual) {
        for (List<Comparator> alternative : parse(expression)) {
            if (alternative.stream().allMatch(comparator -> comparator.test(actual))) {
                return true;
            }
        }
        return false;
    }

    private static List<List<Comparator>> parse(String expression) {
        var alternatives = new ArrayList<List<Comparator>>();
        for (String alternative : expression.split("\\|\\|", -1)) {
            String trimmed = alternative.strip();
            if (trimmed.isEmpty()) {
                throw unsupported(expression);
            }
            var comparators = new ArrayList<Comparator>();
            // Allow "> = 1.0"-style spacing between operator and version, as the old parser did.
            for (String token : trimmed.replaceAll("(>=|<=|>|<|=|\\^|~)\\s+", "$1").split("\\s+")) {
                comparators.add(comparator(expression, token));
            }
            if (comparators.size() > 1 && comparators.stream().anyMatch(c -> c instanceof Exact exact && !exact.numeric())) {
                throw unsupported(expression);
            }
            alternatives.add(List.copyOf(comparators));
        }
        return alternatives;
    }

    private static Comparator comparator(String expression, String token) {
        if (token.equals("*")) {
            return actual -> true;
        }
        Matcher match = COMPARATOR.matcher(token);
        if (!match.matches()) {
            throw unsupported(expression);
        }
        String operator = match.group(1);
        String version = match.group(2);
        Matcher wildcard = WILDCARD.matcher(version);
        if (wildcard.matches()) {
            if (operator != null) {
                throw unsupported(expression);
            }
            String prefix = wildcard.group(1);
            if (prefix.isEmpty()) {
                return actual -> true;
            }
            String[] parts = prefix.substring(0, prefix.length() - 1).split("\\.");
            return actual -> withinPrefix(actual, parts);
        }
        if (version.contains("*")) {
            throw unsupported(expression);
        }
        Matcher numeric = NUMERIC.matcher(version);
        boolean isNumeric = numeric.matches();
        if (operator == null || operator.equals("=")) {
            return new Exact(version, isNumeric);
        }
        if (!isNumeric) {
            throw unsupported(expression);
        }
        String[] release = numeric.group(1).split("\\.");
        return switch (operator) {
            case ">" -> actual -> numeric(actual) && order(actual, version) > 0;
            case ">=" -> actual -> numeric(actual) && order(actual, version) >= 0;
            case "<" -> actual -> numeric(actual) && order(actual, version) < 0;
            case "<=" -> actual -> numeric(actual) && order(actual, version) <= 0;
            // ^1.2.3 := >=1.2.3 <2.0.0; ^0.2.3 := >=0.2.3 <0.3.0; ^0.0.3 := >=0.0.3 <0.0.4
            case "^" -> range(version, caretUpper(release));
            // ~1.2.3 := >=1.2.3 <1.3.0; ~1 := >=1 <2
            case "~" -> range(version, tildeUpper(release));
            default -> throw unsupported(expression);
        };
    }

    private static Comparator range(String lower, String upper) {
        return actual -> numeric(actual) && order(actual, lower) >= 0 && order(actual, upper + "-0") < 0;
    }

    private static String caretUpper(String[] release) {
        int pivot = 0;
        while (pivot < release.length - 1 && new BigInteger(release[pivot]).signum() == 0) {
            pivot++;
        }
        return bump(release, pivot);
    }

    private static String tildeUpper(String[] release) {
        return bump(release, release.length == 1 ? 0 : 1);
    }

    private static String bump(String[] release, int index) {
        var out = new StringBuilder();
        for (int i = 0; i <= index; i++) {
            if (i > 0) {
                out.append('.');
            }
            out.append(i == index ? new BigInteger(release[i]).add(BigInteger.ONE) : new BigInteger(release[i]));
        }
        return out.toString();
    }

    private static boolean withinPrefix(String actual, String[] prefix) {
        Matcher version = NUMERIC.matcher(actual);
        if (!version.matches() || version.group(2) != null) {
            return false;
        }
        String[] parts = version.group(1).split("\\.");
        for (int i = 0; i < prefix.length; i++) {
            if (numberAt(parts, i).compareTo(new BigInteger(prefix[i])) != 0) {
                return false;
            }
        }
        return true;
    }

    /** Orders two versions: numerically when both are numeric, otherwise equal strings are 0 and others compare lexically. */
    static int compareVersions(String a, String b) {
        if (numeric(a) && numeric(b)) {
            return order(a, b);
        }
        return a.equals(b) ? 0 : a.compareTo(b);
    }

    private static boolean numeric(String version) {
        return NUMERIC.matcher(version).matches();
    }

    /** Orders two numeric versions; callers check {@link #numeric} first. */
    private static int order(String actual, String expected) {
        Matcher version = NUMERIC.matcher(actual);
        Matcher target = NUMERIC.matcher(expected);
        if (!version.matches() || !target.matches()) {
            throw new IllegalStateException("Ordered comparison of non-numeric versions: " + actual + ", " + expected);
        }
        return compare(version, target);
    }

    private static IllegalArgumentException unsupported(String expression) {
        return new IllegalArgumentException("Unsupported version constraint '" + expression
                + "' (expected *, an exact version, comparators such as >=0.1.0 <0.3.0, ^0.2.0, ~1.4, 1.2.x, joined by ||)");
    }

    private static int compare(Matcher a, Matcher b) {
        String[] left = a.group(1).split("\\.");
        String[] right = b.group(1).split("\\.");
        for (int i = 0; i < Math.max(left.length, right.length); i++) {
            int comparison = numberAt(left, i).compareTo(numberAt(right, i));
            if (comparison != 0) {
                return comparison;
            }
        }
        String preA = a.group(2);
        String preB = b.group(2);
        if (preA == null || preB == null) {
            return Boolean.compare(preA == null, preB == null);
        }
        left = preA.split("\\.");
        right = preB.split("\\.");
        for (int i = 0; i < Math.min(left.length, right.length); i++) {
            boolean numberA = left[i].matches("[0-9]+");
            boolean numberB = right[i].matches("[0-9]+");
            int comparison = numberA && numberB ? numberAt(left, i).compareTo(numberAt(right, i))
                    : numberA != numberB ? Boolean.compare(numberB, numberA) : left[i].compareTo(right[i]);
            if (comparison != 0) {
                return comparison;
            }
        }
        return Integer.compare(left.length, right.length);
    }

    private static BigInteger numberAt(String[] parts, int i) {
        return i < parts.length ? new BigInteger(parts[i]) : BigInteger.ZERO;
    }

    @FunctionalInterface
    private interface Comparator {
        boolean test(String actual);
    }

    private record Exact(String version, boolean numeric) implements Comparator {
        @Override
        public boolean test(String actual) {
            return actual.equals(version);
        }
    }
}
