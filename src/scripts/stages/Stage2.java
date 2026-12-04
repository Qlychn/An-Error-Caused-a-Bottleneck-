package scripts.stages;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import scripts.builders.CutsceneBuilder;
import scripts.builders.GameStage;
import scripts.game.Game;
import scripts.game.gameObjects.User;

public class Stage2 extends GameStage {

    public static final int TARGET_SCORE = 250000;
    public static final int MAX_FREE_USERS = 20;
    public static final float SPAWN_INTERVAL = 0.2f;
    public static final float TIME_LIMIT_SECONDS = 180f;

    private final Skin skin;
    private boolean cleared = false;
    private boolean spawningAllowed = false;
    private CutsceneBuilder.DialogueCutscene introCutscene;

    public Stage2(Skin skin) {
        super(
                2,
                "Score Challenge",
                0,
                new Vector2(2000, 2000),
                new boolean[]{true, true, true, true, true, true, true, true},
                skin
        );
        this.skin = skin;
        setAutoSpawn(true);
        setSpawnInterval(SPAWN_INTERVAL);
    }

    @Override
    protected void setupDefaultBarAndLimits() {
        super.setupDefaultBarAndLimits();
        setNodeLimit("Onboarding", 999);
        setNodeLimit("Offboarding", 999);
        setNodeLimit("Router", 999);
        setNodeLimit("Validator", 999);
        setNodeLimit("Monitor", 999);
        setNodeLimit("ServiceNode", 999);
        setNodeLimit("Tower", 1);
        setNodeLimit("ExtractNode", 999);
    }

    @Override
    public void startStage() {
        super.startStage();
        showIntroCutscene();
    }

    private void showIntroCutscene() {
        CutsceneBuilder b = new CutsceneBuilder(Game.inGameUIStage, skin);
        b.addStep("System", "Try to get as much score as possible! Users will infinitely spawn here!");
        b.onComplete(() -> spawningAllowed = true);
        introCutscene = b.build();
        introCutscene.start();
    }

    @Override
    public void setSpawnInterval(float spawnInterval) {
        // Force the exact 0.2s spawn rate; bypass GameStage's 0.35s minimum.
        this.baseSpawnInterval = Math.max(0.05f, spawnInterval);
        this.spawnInterval = Math.max(0.05f, spawnInterval);
    }

    @Override
    protected void updateSpawnIntervalFromOffboarding() {
        // Keep the fixed 0.2s spawn rate; do not let offboarding efficiency change it.
        this.spawnInterval = Math.max(0.05f, baseSpawnInterval);
    }

    @Override
    protected void spawnScheduledUser() {
        if (!spawningAllowed) return;
        int free = 0;
        for (User u : getActiveUsers()) {
            if (u != null && !u.isPlaced()) free++;
        }
        if (free >= MAX_FREE_USERS) return;
        super.spawnScheduledUser();
    }

    @Override
    public void updateStage(float dt) {
        if (isFinished()) return;
        float clampedDt = Math.max(0f, Math.min(dt, 0.1f));
        super.updateStage(clampedDt);
        if (getStageTimer() >= TIME_LIMIT_SECONDS) {
            cleared = false;
            finishStage();
        } else if (getScore() >= TARGET_SCORE) {
            cleared = true;
            finishStage();
        }
    }

    private void endStage() {
        finishStage();
        System.out.println(checkWinCon() ? "[Stage 2] CLEARED" : "[Stage 2] Not cleared");
    }

    public float getRemainingTime() {
        return Math.max(0f, TIME_LIMIT_SECONDS - getStageTimer());
    }

    @Override
    public float getTimerDisplaySeconds() {
        return getRemainingTime();
    }

    public boolean isSpawningAllowed() {
        return spawningAllowed;
    }

    public int getFreeUsers() {
        int free = 0;
        for (User u : getActiveUsers()) {
            if (u != null && !u.isPlaced()) free++;
        }
        return free;
    }

    @Override
    public boolean checkWinCon() {
        return cleared && getScore() >= TARGET_SCORE;
    }

    @Override
    protected String getWinConditionText() {
        return "GOAL: Reach " + TARGET_SCORE + " points";
    }
}
