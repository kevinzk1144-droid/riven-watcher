import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class SellerBlacklist {

    private static final Path BLACKLIST_PATH = Path.of("seller-blacklist.txt");

    public static Set<String> read() throws IOException {
        Set<String> sellers = new HashSet<>();

        // A missing blacklist means that no sellers are blocked.
        if (!Files.exists(BLACKLIST_PATH)) {
            return sellers;
        }

        for (String line : Files.readAllLines(BLACKLIST_PATH)) {
            String seller = line.trim().toLowerCase(Locale.ROOT);

            if (!seller.isEmpty() && !seller.startsWith("#")) {
                sellers.add(seller);
            }
        }

        return sellers;
    }

    public static boolean contains(Set<String> blacklist, String seller) {
        return blacklist.contains(seller.trim().toLowerCase(Locale.ROOT));
    }
}