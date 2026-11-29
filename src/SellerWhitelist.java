import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class SellerWhitelist {
    public static Set<String> read() throws IOException {
        Set<String> sellers = new HashSet<>();
        try {
            for (String line : Files.readAllLines(Path.of("seller-whitelist.txt"))) {
                String seller = line.trim().toLowerCase(Locale.ROOT);
                if (!seller.isEmpty() && !seller.startsWith("#")) sellers.add(seller);
            }
        } catch (NoSuchFileException e) {
            return sellers;
        }
        return sellers;
    }

    public static boolean allows(Set<String> sellers, String seller) {
        return sellers.isEmpty() || sellers.contains(seller.trim().toLowerCase(Locale.ROOT));
    }
}
