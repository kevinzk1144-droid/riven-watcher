import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class FilterTest {
    public static void main(String[] args) {
        Set<String> required = new HashSet<>(
                Arrays.asList("multishot", "critical_damage")
        );

        WatchRule rule = new WatchRule("boar", 500, required);

        check("Matches all conditions",
                rule.matches(makeRiven("boar", 400, "multishot", "critical_damage")),
                true);

        check("Price equals maximum",
                rule.matches(makeRiven("boar", 500, "multishot", "critical_damage")),
                true);

        check("Price above maximum",
                rule.matches(makeRiven("boar", 501, "multishot", "critical_damage")),
                false);

        check("Missing required attribute",
                rule.matches(makeRiven("boar", 400, "multishot")),
                false);

        check("Wrong weapon",
                rule.matches(makeRiven("dread", 400, "multishot", "critical_damage")),
                false);

        check("No buyout price",
                rule.matches(makeRiven("boar", null, "multishot", "critical_damage")),
                false);

        WatchRule anyWeapon = new WatchRule("*", 500, required);

        check("Any-weapon rule matches a different weapon",
                anyWeapon.matches(makeRiven("dread", 400, "multishot", "critical_damage")),
                true);

        check("Any-weapon rule still checks price",
                anyWeapon.matches(makeRiven("dread", 501, "multishot", "critical_damage")),
                false);

        check("Any-weapon rule still checks attributes",
                anyWeapon.matches(makeRiven("dread", 400, "multishot")),
                false);

        System.out.println("All filter tests passed.");
    }

    private static Riven makeRiven(
            String weapon,
            Integer price,
            String... positiveAttributes
    ) {
        return new Riven(
                "test-id",
                weapon,
                "test-name",
                price,
                "test-seller",
                "ingame",
                new ArrayList<>(),
                new HashSet<>(Arrays.asList(positiveAttributes))
        );
    }

    private static void check(String name, boolean actual, boolean expected) {
        if (actual != expected) {
            throw new AssertionError(
                    name + ": expected " + expected + ", got " + actual
            );
        }

        System.out.println("PASS: " + name);
    }
}