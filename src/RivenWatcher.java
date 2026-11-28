import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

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
        System.out.println(body.substring(0, Math.min(200, body.length())));
    }
}