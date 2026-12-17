package de.tki.comfyuicompanion.ui.companion;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

/**
 * Full-body frames with the magenta backdrop removed. Missing files fall back to a drawn puppet.
 */
public final class MiraSprites {

    public enum Frame {
        IDLE("/companion/fenn-full-idle.jpg"),
        WALK_A("/companion/fenn-full-walk-a.jpg"),
        WALK_B("/companion/fenn-full-walk-b.jpg"),
        HOP("/companion/fenn-full-hop.jpg"),
        JUMP("/companion/fenn-full-jump.jpg"),
        WAVE("/companion/fenn-full-point.jpg"),
        TALK("/companion/fenn-full-talk.jpg");

        final String resource;

        Frame(String resource) {
            this.resource = resource;
        }
    }

    private final Map<Frame, BufferedImage> frames = new EnumMap<>(Frame.class);

    public MiraSprites() {
        for (Frame frame : Frame.values()) {
            BufferedImage image = read(frame.resource);
            if (image != null) {
                frames.put(frame, knockOutMagenta(image));
            }
        }
    }

    public BufferedImage image(Frame frame) {
        BufferedImage found = frames.get(frame);
        return found != null ? found : frames.get(Frame.IDLE);
    }

    public boolean hasFrames() {
        return frames.containsKey(Frame.IDLE);
    }

    static BufferedImage knockOutMagenta(BufferedImage source) {
        BufferedImage out = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                int rgb = source.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                if (r > 210 && g < 90 && b > 140) {
                    continue;
                }
                out.setRGB(x, y, rgb | 0xFF000000);
            }
        }
        return out;
    }

    private static BufferedImage read(String resource) {
        try (var in = MiraSprites.class.getResourceAsStream(resource)) {
            if (in == null) {
                return null;
            }
            return ImageIO.read(in);
        } catch (IOException ex) {
            return null;
        }
    }
}
