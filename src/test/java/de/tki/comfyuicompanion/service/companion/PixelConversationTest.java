package de.tki.comfyuicompanion.service.companion;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PixelConversationTest {

    private final PixelConversation conversation = new PixelConversation();

    @Test
    void repliesInEnglishWithoutAModel() {
        assertTrue(conversation.reply("Hello there", List.of(), null, false).toLowerCase().contains("pixel"));
        String missed = conversation.reply("", List.of(), null, false).toLowerCase();
        assertTrue(missed.contains("microphone") || missed.contains("mikrofon"));
        RankedHint hint = new RankedHint(new CompanionHint(
                "comfy-missing", CompanionMood.WARNING, "ComfyUI fehlt noch", "deutsch", "", CompanionAction.OPEN_SETTINGS, false),
                100, "Blocker");
        String help = conversation.reply("what should I set up", List.of(hint), null, false);
        assertTrue(help.toLowerCase().contains("comfyui"));
        assertFalse(help.contains("fehlt"));
    }

    @Test
    void opensImageLabWhenAskedForAPicture() {
        PixelTurn turn = conversation.turn("I want to generate an image", List.of(), null, false, null);
        assertEquals(CompanionAction.OPEN_IMAGE_LAB, turn.action());
        assertTrue(turn.spoken().toLowerCase().contains("image lab"));
    }

    @Test
    void opensVideoWhenAskedInGerman() {
        PixelTurn turn = conversation.turn("Mach ein Video bitte", List.of(), null, false, null);
        assertEquals(CompanionAction.OPEN_VIDEO_TAB, turn.action());
        assertTrue(turn.spoken().toLowerCase().contains("video"));
    }

    @Test
    void switchesToTheNamedTabAndDoesNotNagAboutWeights() {
        PixelTurn gallery = conversation.turn("switch to the gallery tab", List.of(), null, false, null);
        assertEquals(CompanionAction.OPEN_GALLERY, gallery.action());
        PixelTurn video = conversation.turn("open the video tab", List.of(), null, false, null);
        assertEquals(CompanionAction.OPEN_VIDEO_TAB, video.action());
        PixelTurn tree = conversation.turn("erzeuge ein bild von einem baum", List.of(), null, false, null);
        assertEquals(CompanionAction.GENERATE_IMAGE, tree.action());
        assertTrue(tree.detail().toLowerCase().contains("baum"));
        PixelTurn model = conversation.turn("Pixel, lade das Modell SDXL", List.of(), null, false, null);
        assertEquals(CompanionAction.OPEN_DOWNLOADS, model.action());
        assertTrue(model.detail().toLowerCase().contains("sdxl"));
        PixelTurn parsed = PixelOrders.fromModel("""
                SPEAK: I'll open the gallery.
                ACTION: OPEN_GALLERY
                DETAIL:
                """, "open the gallery");
        assertEquals(CompanionAction.OPEN_GALLERY, parsed.action());
        PixelTurn invalid = PixelOrders.fromModel("ACTION: NOT_A_REAL_ACTION", "hello");
        assertEquals(CompanionAction.NONE, invalid.action());
        PixelTurn dumped = PixelOrders.fromModel(
                "Right, let's see. ACTION: OPEN_WORKFLOW_HUB DETAIL: RID R I VRWAA",
                "RID R I VRWAA");
        assertEquals(CompanionAction.NONE, dumped.action());
        assertFalse(dumped.spoken().contains("ACTION"));
        PixelTurn trusted = PixelOrders.fromModel("""
                SPEAK: I'll make that picture.
                ACTION: GENERATE_IMAGE
                DETAIL: a tree
                """, "RID nonsense");
        assertEquals(CompanionAction.GENERATE_IMAGE, trusted.action());
        assertTrue(trusted.detail().toLowerCase().contains("tree"));
        PixelTurn treePhrase = conversation.turn("erzeuge das Bild eines Baums", List.of(), null, false, null);
        assertEquals(CompanionAction.GENERATE_IMAGE, treePhrase.action());
        assertTrue(treePhrase.detail().toLowerCase().contains("baum"));
        PixelTurn apples = conversation.turn(
                "Erzeuge das Bild von einem Baum mit grünen Äpfeln.", List.of(), null, false, null);
        assertEquals(CompanionAction.GENERATE_IMAGE, apples.action());
        assertTrue(apples.detail().toLowerCase().contains("baum"));
        assertTrue(apples.detail().toLowerCase().contains("äpfel")
                || apples.detail().toLowerCase().contains("apfel"));
        assertTrue(apples.spoken().toLowerCase().contains("image lab")
                || apples.spoken().toLowerCase().contains("generierung"));
        String afterWake = PixelWake.commandAfter("Pixel, erzeuge das Bild von einem Baum mit grünen Äpfeln.");
        PixelTurn spoken = conversation.turn(afterWake, List.of(), null, false, null);
        assertEquals(CompanionAction.GENERATE_IMAGE, spoken.action());
        assertTrue(spoken.detail().toLowerCase().contains("grünen"));
        PixelTurn englishTree = conversation.turn("create a image of a tree", List.of(), null, false, null);
        assertEquals(CompanionAction.GENERATE_IMAGE, englishTree.action());
        assertEquals("a tree", englishTree.detail().toLowerCase());
        PixelTurn properEnglish = conversation.turn("create an image of a tree", List.of(), null, false, null);
        assertEquals(CompanionAction.GENERATE_IMAGE, properEnglish.action());
        assertTrue(properEnglish.detail().toLowerCase().contains("tree"));
        PixelTurn modelJump = PixelOrders.fromModel("""
                SPEAK: I'll open Image Lab.
                ACTION: OPEN_IMAGE_LAB
                DETAIL:
                """, "create a image of a tree");
        assertEquals(CompanionAction.GENERATE_IMAGE, modelJump.action());
        assertTrue(modelJump.detail().toLowerCase().contains("tree"));
        CompanionLanguageModel tabOnly = new CompanionLanguageModel() {
            @Override
            public CompanionLlmBackend backend() {
                return CompanionLlmBackend.GEMMA;
            }

            @Override
            public java.util.Optional<String> complete(String systemPrompt, String userPrompt) {
                return java.util.Optional.of("""
                        SPEAK: I'll open Image Lab.
                        ACTION: OPEN_IMAGE_LAB
                        DETAIL:
                        """);
            }
        };
        PixelTurn despiteModel = conversation.turn("create a image of a tree", List.of(), tabOnly, true, null);
        assertEquals(CompanionAction.GENERATE_IMAGE, despiteModel.action());
        assertTrue(despiteModel.detail().toLowerCase().contains("tree"));
    }
}
