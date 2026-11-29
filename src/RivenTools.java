import java.nio.file.Path;

/** Command-line operations for managing profiles and exporting history. */
public class RivenTools {
    public static void main(String[] args) {
        try {
            if (args.length == 2 && args[0].equals("save")) {
                new FilterProfiles(Path.of("filter-profiles"), Path.of("watchlist.txt")).save(args[1]);
                System.out.println("Profile saved.");
            } else if (args.length == 2 && args[0].equals("load")) {
                new FilterProfiles(Path.of("filter-profiles"), Path.of("watchlist.txt")).load(args[1]);
                System.out.println("Profile loaded.");
            } else if (args.length == 1 && args[0].equals("export")) {
                new MarketHistory(Path.of("price-history.csv")).export(Path.of("price-history-export.csv"));
                System.out.println("Exported price-history-export.csv.");
            } else {
                System.out.println("Usage: RivenTools save <name> | load <name> | export");
            }
        } catch (Exception e) {
            System.err.println("Operation failed: " + e.getMessage());
            System.exit(1);
        }
    }
}
