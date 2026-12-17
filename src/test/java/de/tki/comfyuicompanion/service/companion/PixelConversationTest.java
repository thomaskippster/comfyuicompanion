package de.tki.comfyuicompanion.service.companion;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PixelConversationTest {

    private final PixelConversation conversation = new PixelConversation();

    @Test
    void repliesInEnglishWithoutAModel() {
        assertTrue(conversation.reply("Hello there", List.of(), null, false).toLowerCase().contains("pixel"));
        assertTrue(conversation.reply("", List.of(), null, false).toLowerCase().contains("microphone"));
        RankedHint hint = new RankedHint(new CompanionHint(
                "comfy-missing", CompanionMood.WARNING, "ComfyUI fehlt noch", "deutsch", "", CompanionAction.OPEN_SETTINGS, false),
                100, "Blocker");
        String help = conversation.reply("what should I set up", List.of(hint), null, false);
        assertTrue(help.toLowerCase().contains("comfyui"));
        assertFalse(help.contains("fehlt"));
    }
}
