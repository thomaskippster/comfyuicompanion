package de.tki.comfyuicompanion.service.pipeline.production;

/**
 * Stream facts collected from ffprobe or from an FFmpeg banner.
 *
 * @param available true when a probe returned stream metadata
 * @param unavailableReason why the probe could not run, or an empty string
 * @param filePresent true when the file exists
 * @param bytes file size
 * @param hasVideo true when a video stream was reported
 * @param hasAudio true when an audio stream was reported
 * @param videoCodec codec name, or an empty string
 * @param audioCodec codec name, or an empty string
 * @param durationSeconds container duration, or null
 * @param meanVolumeDb mean volume from volumedetect, or null
 * @param maxVolumeDb max volume from volumedetect, or null
 * @param width pixel width, or null
 * @param height pixel height, or null
 */
public record MediaInspection(
        boolean available,
        String unavailableReason,
        boolean filePresent,
        long bytes,
        boolean hasVideo,
        boolean hasAudio,
        String videoCodec,
        String audioCodec,
        Double durationSeconds,
        Double meanVolumeDb,
        Double maxVolumeDb,
        Integer width,
        Integer height
) {
    public MediaInspection {
        unavailableReason = unavailableReason == null ? "" : unavailableReason;
        videoCodec = videoCodec == null ? "" : videoCodec;
        audioCodec = audioCodec == null ? "" : audioCodec;
    }

    public static MediaInspection missing(String path) {
        return new MediaInspection(false, "File is missing: " + path, false, 0,
                false, false, "", "", null, null, null, null, null);
    }

    public static MediaInspection unavailable(String reason, boolean filePresent, long bytes) {
        return new MediaInspection(false, reason, filePresent, bytes,
                false, false, "", "", null, null, null, null, null);
    }

    public MediaInspection withLevels(Double meanVolumeDb, Double maxVolumeDb) {
        return new MediaInspection(available, unavailableReason, filePresent, bytes, hasVideo, hasAudio,
                videoCodec, audioCodec, durationSeconds, meanVolumeDb, maxVolumeDb, width, height);
    }
}
