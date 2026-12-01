package property_images;

public final class PropertyImageDecisionTest {
    public static void main(String[] args) {
        MaintenanceRequest request = new MaintenanceRequest("UNIT-204", "inspection-204", "image-data", 1600, 1200);
        String payload = request.toImageJob().toJson();
        if (!payload.contains("\"property_id\":\"UNIT-204\"")) throw new AssertionError(payload);
        if (!payload.contains("\"width\":1600") || !payload.contains("\"height\":1200")) throw new AssertionError(payload);
        ImageJob original = new ImageJob("UNIT-\"204", "inspection", "data:image/png;base64,a\nb\\c", 1600, 1200);
        ImageJob decoded = ImageJob.fromPayload(Json.parse(original.toJson()));
        if (!original.equals(decoded)) throw new AssertionError("Queue payload did not round-trip");
        var envelope = Json.object(Json.parse("{ \"ok\": false, \"data\": null, \"error\": {\"message\":\"rejected\"}}"));
        if (!Boolean.FALSE.equals(envelope.get("ok"))) throw new AssertionError("Envelope was not decoded");
        System.out.println("decision test passed: property image jobs keep identity and output dimensions");
    }
}
