package property_images;

import java.util.Map;

public record ImageJob(String propertyId, String imageId, String image, int width, int height) {
    public String toJson() {
        return Json.stringify(Map.of("property_id", propertyId, "image_id", imageId,
                "image", image, "width", width, "height", height));
    }

    public static ImageJob fromPayload(Object payload) {
        Map<String, Object> data = Json.object(payload);
        return new ImageJob((String) data.get("property_id"), (String) data.get("image_id"),
                (String) data.get("image"), ((Number) data.get("width")).intValue(),
                ((Number) data.get("height")).intValue());
    }
}
