package de.tki.comfyuicompanion.service.pipeline.production;

/**
 * One grayscale frame used for black-frame and freeze checks.
 *
 * @param positionSeconds timestamp the frame was taken from
 * @param meanLuminance average sample brightness, 0 to 255
 * @param signature coarse histogram so identical frames compare equal
 */
public record FrameSample(double positionSeconds, double meanLuminance, String signature) {

    public static FrameSample fromGray(double positionSeconds, byte[] gray) {
        if (gray == null || gray.length == 0) {
            return null;
        }
        long sum = 0;
        int[] buckets = new int[8];
        for (byte value : gray) {
            int luminance = value & 0xff;
            sum += luminance;
            buckets[Math.min(7, luminance * 8 / 256)]++;
        }
        StringBuilder signature = new StringBuilder();
        for (int bucket : buckets) {
            signature.append(Integer.toHexString(bucket)).append('.');
        }
        return new FrameSample(positionSeconds, sum / (double) gray.length, signature.toString());
    }
}
