import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Local observations, not a complete market history. */
public class MarketHistory {
    private final Path path;
    private final Set<String> ids = new HashSet<>();
    private final List<Entry> entries = new ArrayList<>();
    private static class Entry {
        String id, weapon; int price;
        Entry(String id, String weapon, int price) { this.id=id; this.weapon=weapon; this.price=price; }
    }
    public MarketHistory(Path path) throws IOException {
        this.path = path;
        if (!Files.exists(path)) return;
        for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            String[] p = line.split(",", -1);
            if (p.length != 4 || p[0].equals("observed_at")) continue;
            try {
                int price = Integer.parseInt(p[3]);
                if (ids.add(p[1])) entries.add(new Entry(p[1], p[2], price));
            } catch (NumberFormatException e) { throw new IOException("Invalid price history row", e); }
        }
    }
    public void record(String id, String weapon, Integer price) throws IOException {
        if (price == null || ids.contains(id)) return;
        if (!id.matches("[A-Za-z0-9_-]+") || !weapon.matches("[A-Za-z0-9_-]+")) throw new IOException("Invalid history fields");
        if (!Files.exists(path) || Files.size(path) == 0) Files.writeString(path, "observed_at,id,weapon,price\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        Files.writeString(path, Instant.now()+","+id+","+weapon+","+price+"\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        ids.add(id); entries.add(new Entry(id, weapon, price));
    }
    public String score(String weapon, int price, String excludeId) {
        long sum=0; int count=0;
        for (Entry e : entries) if (e.weapon.equalsIgnoreCase(weapon) && !e.id.equals(excludeId)) { sum+=e.price; count++; }
        if (count < 3 || sum == 0) return "Insufficient local history (need 3 other listings)";
        double average=(double)sum/count;
        return String.format(Locale.ROOT, "%.1f%% below local average %.1f (%d listings)", (1-price/average)*100, average, count);
    }
    public void export(Path destination) throws IOException {
        if (!Files.exists(path)) { Files.writeString(destination, "observed_at,id,weapon,price\n", StandardCharsets.UTF_8); return; }
        Files.copy(path, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }
}
