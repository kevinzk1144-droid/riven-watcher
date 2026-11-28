import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class RivenWatcher {

    private static final String AUCTIONS_URL =
            "https://api.warframe.market/v1/auctions";

    private static final Path WATCHLIST_PATH = Path.of("watchlist.txt");

    public static void main(String[] args) {
        String webhookUrl = System.getenv("DISCORD_WEBHOOK_URL");

        if (webhookUrl == null || webhookUrl.isBlank()) {
            System.out.println("Error: DISCORD_WEBHOOK_URL is not set.");
            return;
        }

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        Set<String> sentIds = new HashSet<>();

        System.out.println("Watcher started. Press Ctrl+C to stop.");

        while (!Thread.currentThread().isInterrupted()) {
            try {
                Set<String> watchlist = readWatchlist();

                if (watchlist.isEmpty()) {
                    System.out.println("Watchlist is empty.");
                } else {
                    System.out.println("Watching: " + watchlist);
                    checkAuctions(client, webhookUrl, watchlist, sentIds);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                System.out.println("Check failed: " + e.getMessage());
            }

            System.out.println("Waiting 60 seconds...");

            try {
                Thread.sleep(60_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        System.out.println("Watcher stopped.");
    }

    public static Set<String> readWatchlist() throws IOException {
        List<String> lines = Files.readAllLines(WATCHLIST_PATH);
        Set<String> watchlist = new HashSet<>();

        for (String line : lines) {
            String weapon = line.trim().toLowerCase(Locale.ROOT);

            if (!weapon.isEmpty() && !weapon.startsWith("#")) {
                watchlist.add(weapon);
            }
        }

        return watchlist;
    }

    public static void checkAuctions(
            HttpClient client,
            String webhookUrl,
            Set<String> watchlist,
            Set<String> sentIds
    ) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(AUCTIONS_URL))
                .timeout(Duration.ofSeconds(20))
                .GET()
                .build();

        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        System.out.println("Auction status: " + response.statusCode());

        if (response.statusCode() != 200) {
            System.out.println("Failed to fetch auctions.");
            return;
        }

        JsonObject root = JsonParser.parseString(response.body())
                .getAsJsonObject();
        JsonObject payload = root.getAsJsonObject("payload");
        JsonArray auctions = payload.getAsJsonArray("auctions");

        System.out.println("Number of auctions: " + auctions.size());

        int matches = 0;
        int newlySent = 0;

        for (JsonElement element : auctions) {
            try {
                JsonObject auction = element.getAsJsonObject();
                JsonObject item = auction.getAsJsonObject("item");

                if (!item.get("type").getAsString().equals("riven")) {
                    continue;
                }

                String weapon = item.get("weapon_url_name").getAsString();

                if (!watchlist.contains(weapon.toLowerCase(Locale.ROOT))) {
                    continue;
                }

                matches++;

                String id = auction.get("id").getAsString();

                if (sentIds.contains(id)) {
                    continue;
                }

                Riven riven = parseRiven(auction, item);

                try {
                    if (sendDiscordMessage(client, webhookUrl, riven)) {
                        sentIds.add(id);
                        newlySent++;
                        System.out.println("Discord notification sent: " + id);
                    } else {
                        System.out.println("Discord notification failed: " + id);
                    }
                } catch (IOException e) {
                    System.out.println(
                            "Discord request failed for " + id + ": " + e.getMessage()
                    );
                }

            } catch (RuntimeException e) {
                System.out.println("Skipping invalid auction: " + e.getMessage());
            }
        }

        System.out.println("Matches: " + matches);
        System.out.println("New notifications: " + newlySent);
    }

    public static Riven parseRiven(JsonObject auction, JsonObject item) {
        JsonObject owner = auction.getAsJsonObject("owner");
        JsonArray attributes = item.getAsJsonArray("attributes");

        String id = auction.get("id").getAsString();
        String weapon = item.get("weapon_url_name").getAsString();
        String name = item.get("name").getAsString();
        String seller = owner.get("ingame_name").getAsString();
        String status = owner.get("status").getAsString();

        Integer price = null;

        if (auction.has("buyout_price")
                && !auction.get("buyout_price").isJsonNull()) {
            price = auction.get("buyout_price").getAsInt();
        }

        ArrayList<String> attributeDescriptions = new ArrayList<>();

        for (JsonElement attributeElement : attributes) {
            JsonObject attribute = attributeElement.getAsJsonObject();

            String attributeName = attribute.get("url_name").getAsString();
            double value = attribute.get("value").getAsDouble();
            boolean positive = attribute.get("positive").getAsBoolean();

            String description = (positive ? "[positive] " : "[negative] ")
                    + attributeName + ": " + value;

            attributeDescriptions.add(description);
        }

        return new Riven(
                id,
                weapon,
                name,
                price,
                seller,
                status,
                attributeDescriptions
        );
    }

    public static boolean sendDiscordMessage(
            HttpClient client,
            String webhookUrl,
            Riven riven
    ) throws IOException, InterruptedException {
        JsonObject message = new JsonObject();
        message.addProperty("content", riven.toString());

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(webhookUrl))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(message.toString()))
                .build();

        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() >= 200 && response.statusCode() < 300) {
            return true;
        }

        System.out.println("Discord status: " + response.statusCode());
        return false;
    }
}

class Riven {
    String id;
    String weapon;
    String name;
    Integer price;
    String seller;
    String status;
    ArrayList<String> attributes;

    public Riven(
            String id,
            String weapon,
            String name,
            Integer price,
            String seller,
            String status,
            ArrayList<String> attributes
    ) {
        this.id = id;
        this.weapon = weapon;
        this.name = name;
        this.price = price;
        this.seller = seller;
        this.status = status;
        this.attributes = attributes;
    }

    @Override
    public String toString() {
        StringBuilder result = new StringBuilder();

        result.append("------------------------------\n");
        result.append("ID: ").append(id).append("\n");
        result.append("Weapon: ").append(weapon).append("\n");
        result.append("Riven name: ").append(name).append("\n");
        result.append("Price: ")
                .append(price == null ? "No buyout price" : price)
                .append("\n");
        result.append("Seller: ").append(seller).append("\n");
        result.append("Seller status: ").append(status).append("\n");
        result.append("Attributes:\n");

        for (String attribute : attributes) {
            result.append("  ").append(attribute).append("\n");
        }

        return result.toString();
    }
}