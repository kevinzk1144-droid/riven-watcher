import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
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
    private static final Path SEEN_IDS_PATH = Path.of("seen_ids.txt");

    public static void main(String[] args) {
        String webhookUrl = System.getenv("DISCORD_WEBHOOK_URL");

        if (webhookUrl == null || webhookUrl.isBlank()) {
            System.out.println("Error: DISCORD_WEBHOOK_URL is not set.");
            return;
        }

        Set<String> sentIds;

        try {
            sentIds = readSeenIds();
        } catch (IOException e) {
            System.out.println("Could not read seen IDs: " + errorDetails(e));
            return;
        }

        System.out.println("Loaded seen IDs: " + sentIds.size());

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        System.out.println("Watcher started. Press Ctrl+C to stop.");

        while (!Thread.currentThread().isInterrupted()) {
            try {
                List<WatchRule> rules = readWatchlist();
                Set<String> blacklist = SellerBlacklist.read();

                if (rules.isEmpty()) {
                    System.out.println("Watchlist has no valid rules.");
                } else {
                    System.out.println("Loaded watch rules: " + rules.size());
                    System.out.println("Blocked sellers: " + blacklist.size());

                    checkAuctions(
                            client,
                            webhookUrl,
                            rules,
                            sentIds,
                            blacklist
                    );
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (NoSuchFileException e) {
                System.out.println("Required file not found: " + e.getFile());
            } catch (IOException e) {
                System.out.println("Network or file error: " + errorDetails(e));
            } catch (Exception e) {
                System.out.println("Check failed: " + errorDetails(e));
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

    private static String errorDetails(Exception e) {
        String message = e.getMessage();

        if (message == null || message.isBlank()) {
            return e.getClass().getSimpleName();
        }

        return e.getClass().getSimpleName() + " - " + message;
    }

    public static Set<String> readSeenIds() throws IOException {
        Set<String> sentIds = new HashSet<>();

        if (!Files.exists(SEEN_IDS_PATH)) {
            return sentIds;
        }

        for (String line : Files.readAllLines(SEEN_IDS_PATH)) {
            String id = line.trim();

            if (!id.isEmpty()) {
                sentIds.add(id);
            }
        }

        return sentIds;
    }

    public static void saveSeenId(String id) throws IOException {
        Files.writeString(
                SEEN_IDS_PATH,
                id + System.lineSeparator(),
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND
        );
    }

    public static List<WatchRule> readWatchlist() throws IOException {
        List<String> lines = Files.readAllLines(WATCHLIST_PATH);
        List<WatchRule> rules = new ArrayList<>();

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();

            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }

            // Keep the final empty field when no attributes are required.
            String[] parts = line.split(",", -1);

            if (parts.length != 3) {
                System.out.println(
                        "Invalid watchlist line " + (i + 1)
                                + ": expected weapon,max price,attributes"
                );
                continue;
            }

            String weapon = parts[0].trim().toLowerCase(Locale.ROOT);
            String priceText = parts[1].trim();
            String attributesText = parts[2].trim().toLowerCase(Locale.ROOT);

            if (weapon.isEmpty()) {
                System.out.println(
                        "Invalid watchlist line " + (i + 1)
                                + ": weapon is empty"
                );
                continue;
            }

            int maxPrice;

            try {
                maxPrice = Integer.parseInt(priceText);

                if (maxPrice < 0) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException e) {
                System.out.println(
                        "Invalid watchlist line " + (i + 1)
                                + ": max price must be a non-negative integer"
                );
                continue;
            }

            Set<String> requiredAttributes = new HashSet<>();

            if (!attributesText.isEmpty()) {
                for (String attribute : attributesText.split("\\s+")) {
                    requiredAttributes.add(attribute);
                }
            }

            rules.add(new WatchRule(weapon, maxPrice, requiredAttributes));
        }

        return rules;
    }

    public static void checkAuctions(
            HttpClient client,
            String webhookUrl,
            List<WatchRule> rules,
            Set<String> sentIds,
            Set<String> blacklist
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
        int blocked = 0;

        for (JsonElement element : auctions) {
            try {
                JsonObject auction = element.getAsJsonObject();
                JsonObject item = auction.getAsJsonObject("item");

                if (!item.get("type").getAsString().equals("riven")) {
                    continue;
                }

                Riven riven = parseRiven(auction, item);

                if (!matchesAnyRule(riven, rules)) {
                    continue;
                }

                if (SellerBlacklist.contains(blacklist, riven.seller)) {
                    blocked++;
                    continue;
                }

                matches++;

                if (sentIds.contains(riven.id)) {
                    continue;
                }

                boolean sent;

                try {
                    sent = sendDiscordMessage(client, webhookUrl, riven);
                } catch (IOException e) {
                    System.out.println(
                            "Discord request failed for " + riven.id
                                    + ": " + errorDetails(e)
                    );
                    continue;
                }

                if (sent) {
                    // Remember it in this run even if saving to disk fails.
                    sentIds.add(riven.id);
                    newlySent++;

                    System.out.println(
                            "Discord notification sent: " + riven.id
                    );

                    try {
                        saveSeenId(riven.id);
                    } catch (IOException e) {
                        System.out.println(
                                "Could not save ID " + riven.id
                                        + ": " + errorDetails(e)
                        );
                        System.out.println(
                                "This listing may be sent again after restart."
                        );
                    }
                } else {
                    System.out.println(
                            "Discord notification failed: " + riven.id
                    );
                }

            } catch (RuntimeException e) {
                System.out.println(
                        "Skipping invalid auction: " + errorDetails(e)
                );
            }
        }

        System.out.println("Blocked matches: " + blocked);
        System.out.println("Matches: " + matches);
        System.out.println("New notifications: " + newlySent);
    }

    public static boolean matchesAnyRule(
            Riven riven,
            List<WatchRule> rules
    ) {
        for (WatchRule rule : rules) {
            if (rule.matches(riven)) {
                return true;
            }
        }

        return false;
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

        List<String> attributeDescriptions = new ArrayList<>();
        Set<String> positiveAttributes = new HashSet<>();

        for (JsonElement attributeElement : attributes) {
            JsonObject attribute = attributeElement.getAsJsonObject();

            String attributeName = attribute.get("url_name")
                    .getAsString()
                    .toLowerCase(Locale.ROOT);
            double value = attribute.get("value").getAsDouble();
            boolean positive = attribute.get("positive").getAsBoolean();

            String description = (positive ? "[positive] " : "[negative] ")
                    + attributeName + ": " + value;

            attributeDescriptions.add(description);

            if (positive) {
                positiveAttributes.add(attributeName);
            }
        }

        return new Riven(
                id,
                weapon,
                name,
                price,
                seller,
                status,
                attributeDescriptions,
                positiveAttributes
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

class WatchRule {
    String weapon;
    int maxPrice;
    Set<String> requiredAttributes;

    public WatchRule(
            String weapon,
            int maxPrice,
            Set<String> requiredAttributes
    ) {
        this.weapon = weapon;
        this.maxPrice = maxPrice;
        this.requiredAttributes = requiredAttributes;
    }

    public boolean matches(Riven riven) {
        return weapon.equalsIgnoreCase(riven.weapon)
                && riven.price != null
                && riven.price <= maxPrice
                && riven.positiveAttributes.containsAll(requiredAttributes);
    }
}

class Riven {
    String id;
    String weapon;
    String name;
    Integer price;
    String seller;
    String status;
    List<String> attributes;
    Set<String> positiveAttributes;

    public Riven(
            String id,
            String weapon,
            String name,
            Integer price,
            String seller,
            String status,
            List<String> attributes,
            Set<String> positiveAttributes
    ) {
        this.id = id;
        this.weapon = weapon;
        this.name = name;
        this.price = price;
        this.seller = seller;
        this.status = status;
        this.attributes = attributes;
        this.positiveAttributes = positiveAttributes;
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