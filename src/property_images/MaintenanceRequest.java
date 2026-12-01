package property_images;

public record MaintenanceRequest(String propertyId, String imageId, String image, int outputWidth, int outputHeight) {
    public ImageJob toImageJob() {
        return new ImageJob(propertyId, imageId, image, outputWidth, outputHeight);
    }
}
