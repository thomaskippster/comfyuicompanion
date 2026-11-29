package de.tki.comfyuicompanion.ui.theme;

import com.formdev.flatlaf.FlatLightLaf;

/**
 * Creative Studio light theme. FlatLaf loads
 * {@code CreativeStudioLightLaf.properties} from this package.
 */
public class CreativeStudioLightLaf extends FlatLightLaf {

    public static boolean setup() {
        return setup(new CreativeStudioLightLaf());
    }

    @Override
    public String getName() {
        return "CreativeStudioLight";
    }

    @Override
    public String getDescription() {
        return "Creative Studio light theme";
    }
}
