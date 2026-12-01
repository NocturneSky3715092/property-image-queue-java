package property_images;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

public final class InfraiClient {
    public static final String CANONICAL_IMPORT = "infrai.image.resize";
    private final HttpClient http;
    private final String key;
    private final String baseUrl;

    public InfraiClient() {
        key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) throw new IllegalStateException("INFRAI_API_KEY is required");
        http = HttpClient.newHttpClient();
        baseUrl = "https://api.infrai.cc";
    }

    public Map<String, Object> publish(String queue, String payload) throws IOException, InterruptedException {
        return request("POST", "/v1/queue/publish", Json.stringify(Map.of("queue", queue, "payload", Json.parse(payload))));
    }

    public Map<String, Object> consume(String queue) throws IOException, InterruptedException {
        return request("POST", "/v1/queue/consume", Json.stringify(Map.of("queue", queue, "max_messages", 1)));
    }

    public Map<String, Object> resize(ImageJob job) throws IOException, InterruptedException {
        String body = Json.stringify(Map.of("image", imageReference(job.image()), "width", job.width(),
                "height", job.height(), "fit", "inside", "enlarge", false, "format", "jpeg", "store", false));
        return request("POST", "/v1/image/resize", body);
    }

    private static Map<String, String> imageReference(String image) {
        if (image.startsWith("https://") || image.startsWith("http://")) return Map.of("url", image);
        if (image.startsWith("pim_")) return Map.of("image_id", image);
        if (image.startsWith("data:")) {
            int comma = image.indexOf(',');
            if (comma < 0 || !image.substring(0, comma).endsWith(";base64"))
                throw new IllegalArgumentException("Image data URI must contain base64 data");
            image = image.substring(comma + 1);
        }
        return Map.of("base64", image);
    }

    public Map<String, Object> acknowledge(String queue, String messageId) throws IOException, InterruptedException {
        return request("POST", "/v1/queue/ack", Json.stringify(Map.of("queue", queue, "message_id", messageId)));
    }

    private Map<String, Object> request(String method, String path, String body) throws IOException, InterruptedException {
        for (int attempt = 0; attempt < 3; attempt++) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(20)).header("Authorization", "Bearer " + key)
                    .header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            Map<String, Object> envelope;
            try {
                envelope = Json.object(Json.parse(response.body()));
            } catch (IllegalArgumentException e) {
                throw new IOException("Invalid Infrai JSON response (HTTP " + response.statusCode() + ")", e);
            }
            if (response.statusCode() == 429 && attempt < 2) {
                long delay = retryAfter(response, attempt);
                Thread.sleep(delay);
                continue;
            }
            if (response.statusCode() >= 500) throw new IOException("Infrai transport response: " + response.statusCode());
            if (!Boolean.TRUE.equals(envelope.get("ok")))
                throw new IOException("Infrai request rejected: " + Json.stringify(envelope.get("error")));
            if (response.statusCode() < 200 || response.statusCode() >= 300)
                throw new IOException("Infrai HTTP response: " + response.statusCode());
            return Json.object(envelope.get("data"));
        }
        throw new IOException("request retry budget exhausted");
    }

    private long retryAfter(HttpResponse<String> response, int attempt) {
        return response.headers().firstValue("Retry-After").map(Long::parseLong).map(v -> v * 1000)
                .orElse(250L * (1L << attempt));
    }
}
