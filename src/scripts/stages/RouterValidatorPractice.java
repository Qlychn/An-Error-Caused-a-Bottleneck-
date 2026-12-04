package scripts.stages;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import scripts.builders.GameStage;

// Practice stage focused on the Onboarding, Offboarding, Router, Monitor and Validator nodes.
// Place them, connect them, and route users through the Validator to Standard/Verified/Quarantined types.
public class RouterValidatorPractice extends GameStage {

    public static final int TARGET_COMPLETED_USERS = 10;

    public RouterValidatorPractice(Skin skin) {
        super(
                5,
                "Router & Validator Practice",
                0,
                new Vector2(2000, 2000),
                new boolean[]{true, true, true, true, true, true, true, true},
                skin
        );
        setAutoSpawn(false);
    }

    @Override
    protected void setupDefaultBarAndLimits() {
        super.setupDefaultBarAndLimits();
        setNodeLimit("Onboarding", 999);
        setNodeLimit("Offboarding", 999);
        setNodeLimit("Router", 999);
        setNodeLimit("Monitor", 999);
        setNodeLimit("Validator", 999);
    }

    @Override
    public void startStage() {
        super.startStage();
        runStage();
    }

    private void runStage() {
        // A steady stream of users to route through the validator.
        for (int i = 1; i <= 14; i++) {
            scheduleUser(i * 3f);
        }
    }

    @Override
    public void updateStage(float dt) {
        if (isFinished()) return;
        float clampedDt = Math.max(0f, Math.min(dt, 0.1f));
        super.updateStage(clampedDt);
        if (getSatisfiedUsers() >= TARGET_COMPLETED_USERS) {
            finishStage();
        }
    }

    @Override
    public boolean checkWinCon() {
        return getSatisfiedUsers() >= TARGET_COMPLETED_USERS;
    }

    @Override
    protected String getWinConditionText() {
        return "GOAL: Complete " + TARGET_COMPLETED_USERS + " users";
    }
}
