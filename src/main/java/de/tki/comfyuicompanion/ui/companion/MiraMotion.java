package de.tki.comfyuicompanion.ui.companion;

/**
 * Idle, walk, hop, jump, wave and talk. The clock is pure so tests can step it without Swing.
 */
public final class MiraMotion {

    public enum Pose {
        IDLE, WALK, HOP, JUMP, WAVE, TALK
    }

    private Pose pose = Pose.IDLE;
    private int poseTicks;
    private int cooldown;
    private double walk;
    private int walkDir = 1;
    private int blinkTicks;
    private int blinkCooldown = 40;
    private int flickerTicks;
    private int flickerCooldown = 16;
    private int salt;
    private int lean;
    private boolean cursorNear;
    private double dodge;
    private double dodgeTarget;
    private double dodgeY;
    private double dodgeYTarget;
    private double stride;
    private boolean quiet;
    private int quietIdle;

    /** About 30 seconds at the 33 ms overlay clock. */
    static final int QUIET_STIR_TICKS = 900;

    public void tick(boolean reduceMotion, boolean talking, boolean paused) {
        tick(reduceMotion, talking, paused, false);
    }

    public void tick(boolean reduceMotion, boolean talking, boolean paused, boolean quiet) {
        this.quiet = quiet;
        if (paused) {
            return;
        }
        if (quiet && !talking && !reduceMotion) {
            tickQuiet();
            return;
        }
        quietIdle = 0;
        if (reduceMotion) {
            pose = talking ? Pose.TALK : Pose.IDLE;
            poseTicks++;
            blinkCooldown--;
            if (blinkCooldown <= 0) {
                blinkTicks = 2;
                blinkCooldown = 90;
            } else if (blinkTicks > 0) {
                blinkTicks--;
            }
            easeDodge(true);
            return;
        }
        if (talking && pose != Pose.WAVE && pose != Pose.JUMP) {
            if (pose != Pose.TALK) {
                pose = Pose.TALK;
                poseTicks = 0;
            } else {
                poseTicks++;
            }
            advanceBlink();
            easeDodge(false);
            return;
        }
        poseTicks++;
        if (pose == Pose.WALK) {
            double before = walk;
            walk += 0.012 * walkDir;
            if (walk >= 1) {
                walk = 1;
                walkDir = -1;
            } else if (walk <= 0) {
                walk = 0;
                walkDir = 1;
            }
            stride += Math.abs(walk - before) * 36;
        }
        if (poseTicks > duration(pose) && cooldown <= 0) {
            pose = nextPose();
            poseTicks = 0;
            cooldown = pose == Pose.JUMP ? 80 : 24;
        } else if (cooldown > 0) {
            cooldown--;
        }
        advanceBlink();
        easeDodge(false);
    }

    public void waveOnce() {
        pose = Pose.WAVE;
        poseTicks = 0;
        cooldown = 50;
    }

    public Pose pose() {
        return pose;
    }

    public double walkPosition() {
        return walk;
    }

    public double lift() {
        if (pose == Pose.JUMP) {
            double t = Math.min(1, poseTicks / 28.0);
            return Math.sin(t * Math.PI);
        }
        if (pose == Pose.HOP) {
            double t = Math.min(1, poseTicks / 18.0);
            return Math.sin(t * Math.PI) * 0.45;
        }
        return 0;
    }

    public double squashX() {
        return 1.0;
    }

    public double squashY() {
        return 1.0;
    }

    public void noticeCursor(int deltaX, boolean near) {
        lean = Math.max(-16, Math.min(16, deltaX / 10));
        if (!quiet && near && !cursorNear && pose == Pose.IDLE && cooldown <= 0
                && Math.abs(dodgeTarget) < 1 && Math.abs(dodgeYTarget) < 1) {
            waveOnce();
        }
        cursorNear = near;
    }

    public int leanPixels() {
        return lean;
    }

    /**
     * Slides Pixel away from the patrol spot. Positive X moves right, positive
     * Y moves up. The slide eases over several ticks so it reads as a walk.
     */
    public void aimDodge(int pixels) {
        dodgeTarget = pixels;
    }

    public void aimDodge(int pixelsX, int pixelsY) {
        dodgeTarget = pixelsX;
        dodgeYTarget = pixelsY;
    }

    public int dodgePixels() {
        return (int) Math.round(dodge);
    }

    public int dodgeYPixels() {
        return (int) Math.round(dodgeY);
    }

    public double stridePhase() {
        return stride;
    }

    public boolean traveling() {
        return Math.abs(dodge - dodgeTarget) > 1.5 || Math.abs(dodge) > 1.5
                || Math.abs(dodgeY - dodgeYTarget) > 1.5 || Math.abs(dodgeY) > 1.5;
    }

    private void tickQuiet() {
        if (pose == Pose.HOP || pose == Pose.WAVE) {
            poseTicks++;
            if (poseTicks > duration(pose)) {
                pose = Pose.IDLE;
                poseTicks = 0;
            }
            advanceBlink();
            easeDodge(false);
            return;
        }
        pose = Pose.IDLE;
        poseTicks++;
        quietIdle++;
        if (quietIdle >= QUIET_STIR_TICKS) {
            pose = Pose.HOP;
            poseTicks = 0;
            quietIdle = 0;
        }
        advanceBlink();
        easeDodge(false);
    }

    private void easeDodge(boolean snap) {
        double beforeX = dodge;
        double beforeY = dodgeY;
        if (snap) {
            dodge = dodgeTarget;
            dodgeY = dodgeYTarget;
        } else {
            double deltaX = dodgeTarget - dodge;
            dodge += deltaX * 0.22;
            if (Math.abs(deltaX) < 0.6) {
                dodge = dodgeTarget;
            }
            double deltaY = dodgeYTarget - dodgeY;
            dodgeY += deltaY * 0.22;
            if (Math.abs(deltaY) < 0.6) {
                dodgeY = dodgeYTarget;
            }
        }
        double moved = Math.hypot(dodge - beforeX, dodgeY - beforeY);
        if (!snap && moved > 0.35) {
            stride += moved / 12.0;
            pose = Pose.WALK;
            poseTicks = Math.max(poseTicks, 1);
        }
    }

    public int bobPixels() {
        if (pose != Pose.WALK) {
            return 0;
        }
        return (int) Math.round(Math.abs(Math.sin(poseTicks * 0.7)) * 6);
    }

    public boolean blinking() {
        return blinkTicks > 0 && pose != Pose.TALK && pose != Pose.JUMP;
    }

    public boolean flickering() {
        return flickerTicks > 0 && blinkTicks == 0 && pose != Pose.JUMP && pose != Pose.HOP;
    }

    public boolean mouthOpen() {
        return pose == Pose.TALK && (poseTicks / 6) % 2 == 0;
    }

    private void advanceBlink() {
        if (blinkTicks > 0) {
            blinkTicks--;
            return;
        }
        blinkCooldown--;
        if (blinkCooldown <= 0 && pose == Pose.IDLE) {
            blinkTicks = 3;
            blinkCooldown = 70 + (salt++ % 20);
        }
        if (flickerTicks > 0) {
            flickerTicks--;
            return;
        }
        flickerCooldown--;
        if (flickerCooldown <= 0 && pose == Pose.IDLE && blinkTicks == 0) {
            flickerTicks = 2;
            flickerCooldown = 20 + (salt % 12);
        }
    }

    private int sequence;

    private Pose nextPose() {
        sequence = (sequence + 1) % 5;
        return switch (sequence) {
            case 1, 4 -> Pose.WALK;
            case 2 -> Pose.HOP;
            case 3 -> Pose.JUMP;
            default -> Pose.IDLE;
        };
    }

    private static int duration(Pose pose) {
        return switch (pose) {
            case WALK -> 90;
            case HOP -> 18;
            case JUMP -> 28;
            case WAVE -> 36;
            case TALK -> 1_000;
            case IDLE -> 50;
        };
    }
}
