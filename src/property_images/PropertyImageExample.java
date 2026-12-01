package property_images;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

public final class PropertyImageExample {
    public static void main(String[] args) throws Exception {
        String image = args.length > 0 && !args[0].isBlank() ? args[0] : sampleImage();
        String queue = args.length > 1 ? args[1] : "property-images";
        MaintenanceRequest request = new MaintenanceRequest("UNIT-204", "inspection-204", image, 1600, 1200);
        InfraiClient client = new InfraiClient();
        client.publish(queue, request.toImageJob().toJson());
        System.out.println("queued maintenance request " + request.propertyId());
        Map<String, Object> consumed = client.consume(queue);
        List<?> items = (List<?>) consumed.get("items");
        if (items.isEmpty()) {
            System.out.println("No message available; retry after the queue delay.");
            return;
        }
        Map<String, Object> message = Json.object(items.get(0));
        ImageJob job = ImageJob.fromPayload(message.get("payload"));
        Map<String, Object> result = client.resize(job);
        Map<String, Object> ack = client.acknowledge(queue, (String) message.get("message_id"));
        if (!Boolean.TRUE.equals(ack.get("acked"))) throw new IllegalStateException("Message was not acknowledged");
        System.out.println("processed " + job.propertyId() + " -> " + result.get("width") + "x" + result.get("height"));
    }

    private static String sampleImage() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1600, 1200, BufferedImage.TYPE_INT_RGB), "png", bytes);
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(bytes.toByteArray());
    }
}
