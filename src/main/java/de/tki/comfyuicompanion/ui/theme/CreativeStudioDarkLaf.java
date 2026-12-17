package de.tki.comfyuicompanion.ui.theme;

import com.formdev.flatlaf.FlatDarkLaf;

/**
 * Creative Studio dark theme. FlatLaf loads
 * {@code CreativeStudioDarkLaf.properties} from this package.
 */
public class CreativeStudioDarkLaf extends FlatDarkLaf {

    public static boolean setup() {
        return setup(new CreativeStudioDarkLaf());
    }

    @Override
    public String getName() {
        return "CreativeStudioDark";
    }

    @Override
    public String getDescription() {
        return "Creative Studio dark theme";
    }
}
