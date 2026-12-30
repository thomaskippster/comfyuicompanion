package de.tki.comfyuicompanion.service.companion;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Records one spoken command from the default microphone as a PCM WAV file.
 * Capture stops after a short silence, or when the time limit is reached.
 */
public final class PixelMicrophone {

    private static final float[] RATES = {16_000f, 44_100f, 48_000f, 22_050f};
    private static final int FRAME_MS = 30;
    private static final int PREROLL_MS = 240;
    private static final int END_SILENCE_MS = 850;
    private static final int MIN_SPEECH_MS = 280;

    private PixelMicrophone() {
    }

    /**
     * Records until the speaker pauses.
     *
     * @param maxSeconds upper bound, including the wait for speech to start
     * @param cancelled  set when wake or shutdown needs the microphone back
     * @return a temporary WAV path
     */
    public static Path recordUtterance(int maxSeconds, AtomicBoolean cancelled) throws Exception {
        TargetDataLine line = openLine();
        AudioFormat format = line.getFormat();
        int frameBytes = Math.max(2, Math.round(format.getFrameRate() * format.getFrameSize() * FRAME_MS / 1000f));
        byte[] frame = new byte[frameBytes];
        ByteArrayOutputStream pcm = new ByteArrayOutputStream();
        ByteArrayOutputStream preroll = new ByteArrayOutputStream();
        int prerollLimit = Math.max(frameBytes, Math.round(format.getFrameRate() * format.getFrameSize() * PREROLL_MS / 1000f));
        long deadline = System.nanoTime() + Math.max(3, maxSeconds) * 1_000_000_000L;
        double noise = 180;
        boolean speaking = false;
        int speechMs = 0;
        int silenceMs = 0;
        line.start();
        try {
            while (System.nanoTime() < deadline && (cancelled == null || !cancelled.get())) {
                int read = line.read(frame, 0, frame.length);
                if (read <= 0) {
                    continue;
                }
                double rms = rms(frame, read, format);
                if (!speaking) {
                    noise = noise * 0.95 + rms * 0.05;
                    writeLimited(preroll, frame, read, prerollLimit);
                    if (rms > Math.max(420, noise * 3.2)) {
                        speaking = true;
                        pcm.write(preroll.toByteArray());
                        speechMs = PREROLL_MS;
                    }
                    continue;
                }
                pcm.write(frame, 0, read);
                if (rms > Math.max(320, noise * 2.2)) {
                    speechMs += FRAME_MS;
                    silenceMs = 0;
                } else {
                    silenceMs += FRAME_MS;
                    if (speechMs >= MIN_SPEECH_MS && silenceMs >= END_SILENCE_MS) {
                        break;
                    }
                }
            }
        } finally {
            line.stop();
            line.close();
        }
        if (cancelled != null && cancelled.get()) {
            throw new IOException("Aufnahme abgebrochen");
        }
        if (pcm.size() < format.getFrameSize() * 8) {
            throw new IOException("no-speech");
        }
        Path wav = Files.createTempFile("pixel-listen-", ".wav");
        byte[] bytes = pcm.toByteArray();
        try (ByteArrayInputStream in = new ByteArrayInputStream(bytes);
             var audio = new javax.sound.sampled.AudioInputStream(in, format, bytes.length / format.getFrameSize())) {
            AudioSystem.write(audio, AudioFileFormat.Type.WAVE, wav.toFile());
        }
        return wav;
    }

    static TargetDataLine openLine() throws LineUnavailableException {
        LineUnavailableException last = null;
        for (float rate : RATES) {
            for (int channels : new int[]{1, 2}) {
                AudioFormat format = new AudioFormat(rate, 16, channels, true, false);
                try {
                    TargetDataLine line = openLine(format);
                    if (line != null) {
                        return line;
                    }
                } catch (LineUnavailableException ex) {
                    last = ex;
                }
            }
        }
        if (last != null) {
            throw last;
        }
        throw new LineUnavailableException("Kein aufnahmefähiges Mikrofon gefunden");
    }

    private static TargetDataLine openLine(AudioFormat format) throws LineUnavailableException {
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
        if (AudioSystem.isLineSupported(info)) {
            TargetDataLine line = (TargetDataLine) AudioSystem.getLine(info);
            line.open(format);
            return line;
        }
        for (Mixer.Info mixerInfo : AudioSystem.getMixerInfo()) {
            Mixer mixer = AudioSystem.getMixer(mixerInfo);
            if (!mixer.isLineSupported(info)) {
                continue;
            }
            TargetDataLine line = (TargetDataLine) mixer.getLine(info);
            line.open(format);
            return line;
        }
        return null;
    }

    static double rms(byte[] frame, int length, AudioFormat format) {
        int sampleSize = Math.max(1, format.getSampleSizeInBits() / 8);
        int channels = Math.max(1, format.getChannels());
        int step = sampleSize * channels;
        if (length < step) {
            return 0;
        }
        double sum = 0;
        int count = 0;
        boolean bigEndian = format.isBigEndian();
        for (int i = 0; i + step <= length; i += step) {
            int sample;
            if (sampleSize == 1) {
                sample = frame[i] - 128;
            } else if (bigEndian) {
                sample = (frame[i] << 8) | (frame[i + 1] & 0xFF);
            } else {
                sample = (frame[i + 1] << 8) | (frame[i] & 0xFF);
            }
            sum += (double) sample * sample;
            count++;
        }
        return count == 0 ? 0 : Math.sqrt(sum / count);
    }

    private static void writeLimited(ByteArrayOutputStream sink, byte[] frame, int length, int limit) {
        sink.write(frame, 0, length);
        byte[] all = sink.toByteArray();
        if (all.length > limit) {
            sink.reset();
            sink.write(all, all.length - limit, limit);
        }
    }
}
