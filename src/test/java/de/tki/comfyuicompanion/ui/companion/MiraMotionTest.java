package de.tki.comfyuicompanion.ui.companion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MiraMotionTest {

    @Test
    void walksAndJumpsWhenMotionIsAllowed() {
        MiraMotion motion = new MiraMotion();
        boolean walked = false;
        boolean jumped = false;
        double start = motion.walkPosition();
        for (int i = 0; i < 400; i++) {
            motion.tick(false, false, false);
            if (motion.pose() == MiraMotion.Pose.WALK) {
                walked = true;
            }
            if (motion.pose() == MiraMotion.Pose.JUMP && motion.lift() > 0.4) {
                jumped = true;
            }
        }
        assertTrue(walked);
        assertTrue(jumped);
        assertNotEquals(start, motion.walkPosition());
    }

    @Test
    void reduceMotionStaysPutAndTalksWithoutTravel() {
        MiraMotion motion = new MiraMotion();
        motion.tick(true, true, false);
        assertEquals(MiraMotion.Pose.TALK, motion.pose());
        assertEquals(0, motion.walkPosition());
        assertTrue(motion.mouthOpen() || motion.pose() == MiraMotion.Pose.TALK);
        motion.tick(true, false, true);
        assertEquals(MiraMotion.Pose.TALK, motion.pose());
    }
}
