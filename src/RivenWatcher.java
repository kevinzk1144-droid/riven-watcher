import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class RivenWatcher {
    public static void main(String[] args) throws Exception {
        String url = "https://api.warframe.market/v1/auctions";

        HttpClient client = HttpClient.newHttpClient();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();

        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        System.out.println("Status: " + response.statusCode());

        String body = response.body();
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        JsonObject payload = root.getAsJsonObject("payload");
        JsonArray auctions = payload.getAsJsonArray("auctions");

        System.out.println("Number of auctions: " + auctions.size());

        for (int i = 0; i < auctions.size(); i++) {
            JsonObject auction = auctions.get(i).getAsJsonObject();
            JsonObject item = auction.getAsJsonObject("item");
            String type = item.get("type").getAsString();

            if (type.equals("riven")) {
                System.out.println(
                        "Weapon: " + item.get("weapon_url_name").getAsString()
                        + " | Price: " + auction.get("buyout_price")
                        + " | ID: " + auction.get("id").getAsString()
                );
            }
        }
    }
}