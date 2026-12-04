package scripts.stages;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import scripts.builders.GameStage;

public class testStage1 extends GameStage {

    public static final float STAGE_TIME_LIMIT_SECONDS = 120f; // 2 minutes
    public static final int TOTAL_USERS = 15;
    public static final int TARGET_COMPLETED_USERS = 10; // Satisfied users needed to clear the stage

    private static final float FIRST_SPAWN_TIME = 2f;
    private static final float SPAWN_SPACING = 6f; // 15 users -> the last one spawns at 86s of 120s

    private boolean timedOut = false;

    public testStage1(Skin skin) {
        super(
                1,
                "Onboarding to Offboarding",
                0,
                new Vector2(2000, 2000),
                new boolean[]{true, false, false, false, false, false, false, true},
                skin
        );
        setAutoSpawn(false); // Users come from runStage() below, not from a fixed interval
        setupDefaultBarAndLimits();
    }

    @Override
    protected void setupDefaultBarAndLimits() {
        super.setupDefaultBarAndLimits();
        setNodeLimit("Onboarding", 999);
        setNodeLimit("Offboarding", 999);
    }

    // Called when the stage loads: resets state, then schedules everything that happens during the run
    @Override
    public void startStage() {
        super.startStage();
        runStage();
    }

    // Everything that happens during the stage goes here, by stage time in seconds (0 .. STAGE_TIME_LIMIT_SECONDS).
    //
    //   Users
    //     scheduleUser(t)                  -> a user at a random spot in the stage bounds
    //     scheduleUserAt(t, x, y)          -> a user at offset (x, y) from the world centre
    //     (each one counts toward the score total: a satisfied user is worth 100000 / users scheduled)
    //
    //   Nodes (placed straight into the field by the stage; they don't use the player's node limits)
    //     scheduleNodeAt(t, node, x, y)    -> the node at offset (x, y) from the world centre
    //     scheduleNode(t, node)            -> the node at a random free spot inside the stage bounds
    //     scheduleNode(t, node, area)      -> the node at a random free spot inside area (a Vector2: width, height)
    //     make nodes with createOnboardingNode() / createOffboardingNode()
    //
    //   Anything else
    //     scheduleAt(t, () -> ...)         -> runs any code at time t
    private void runStage() {

        scheduleUser(1);
        scheduleUser(2);
        scheduleUser(3);
        scheduleUser(4);
        scheduleUser(5);
        scheduleUser(6);
        scheduleUser(7);
        scheduleUser(8);
        scheduleUser(9);
        scheduleUser(10);

    }

    @Override
    public void resetStageState() {
        super.resetStageState();
        timedOut = false;
    }

    // Runs until time is up or every user is satisfied. Reaching TARGET_COMPLETED_USERS clears the stage,
    // but the run keeps going so the player can still raise their score.
    @Override
    public void updateStage(float dt) {
        if (isFinished()) {
            return;
        }

        float clampedDt = Math.max(0f, Math.min(dt, 0.1f));
        super.updateStage(clampedDt);

        if (getTotalUsers() > 0 && getSatisfiedUsers() >= getTotalUsers()) {
            endStage();
        } else if (getStageTimer() >= STAGE_TIME_LIMIT_SECONDS) {
            timedOut = true;
            endStage();
        }
    }

    private void endStage() {
        finishStage();
        System.out.println(checkWinCon() ? "[Stage 1] CLEARED" : "[Stage 1] Not cleared");
    }

    public float getRemainingTime() {
        return Math.max(0f, STAGE_TIME_LIMIT_SECONDS - getStageTimer());
    }

    @Override
    public float getTimerDisplaySeconds() {
        return getRemainingTime(); // the HUD counts down to the time limit
    }

    public boolean isTimedOut() {
        return timedOut;
    }

    // Cleared once TARGET_COMPLETED_USERS users have been satisfied
    @Override
    public boolean checkWinCon() {
        return getSatisfiedUsers() >= TARGET_COMPLETED_USERS;
    }

    @Override
    protected String getWinConditionText() {
        return "GOAL: Complete " + TARGET_COMPLETED_USERS + " users";
    }
}
