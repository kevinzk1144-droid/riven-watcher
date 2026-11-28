import java.util.HashSet;
import java.util.Set;

public class SellerBlacklistTest {
    public static void main(String[] args) {
        Set<String> blacklist = new HashSet<>();
        blacklist.add("exampleseller");

        check("Blocked seller",
                SellerBlacklist.contains(blacklist, "ExampleSeller"),
                true);

        check("Case-insensitive match",
                SellerBlacklist.contains(blacklist, "EXAMPLESELLER"),
                true);

        check("Ignore surrounding spaces",
                SellerBlacklist.contains(blacklist, "  ExampleSeller  "),
                true);

        check("Seller not blocked",
                SellerBlacklist.contains(blacklist, "OtherSeller"),
                false);

        System.out.println("All blacklist tests passed.");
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