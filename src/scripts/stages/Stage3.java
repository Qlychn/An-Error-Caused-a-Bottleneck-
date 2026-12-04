package scripts.stages;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import scripts.builders.CutsceneBuilder;
import scripts.builders.GameStage;
import scripts.game.Game;
import scripts.game.gameObjects.Node.OffboardingNode;

// Final stage. 50 users spawn over 1 minute and the player must validate every one of them
// (Standard or Verified) before they reach the Offboarding node. Raw or Quarantined users
// make the stage impossible to clear.
public class Stage3 extends GameStage {

    public static final int TOTAL_USERS = 50;
    public static final float TIME_LIMIT_SECONDS = 60f;

    private final Skin skin;
    private boolean cleared = false;
    private CutsceneBuilder.DialogueCutscene introCutscene;

    public Stage3(Skin skin) {
        super(
                3,
                "Verified Only",
                0,
                new Vector2(2000, 2000),
                new boolean[]{true, true, true, true, true, true, true, true},
                skin
        );
        this.skin = skin;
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
        setNodeLimit("ServiceNode", 999);
    }

    @Override
    public void startStage() {
        super.startStage();
        showIntroCutscene();
        runStage();
    }

    private void showIntroCutscene() {
        CutsceneBuilder b = new CutsceneBuilder(Game.inGameUIStage, skin);
        b.addStep("System", "Final stage: 50 users spawn over 1 minute. Validate every one of them (Standard or Verified) before they reach the exit. Any raw or Quarantined user makes this stage impossible to clear.");
        b.onComplete(() -> spawningAllowed = true);
        introCutscene = b.build();
        introCutscene.start();
    }

    private boolean spawningAllowed = false;
    private int usersSpawned = 0;

    private void runStage() {
        // Spawn 50 users over 60 seconds (one every 1.2s).
        float interval = TIME_LIMIT_SECONDS / TOTAL_USERS;
        for (int i = 1; i <= TOTAL_USERS; i++) {
            scheduleUser(i * interval);
        }
    }

    @Override
    protected void spawnScheduledUser() {
        if (!spawningAllowed) return;
        super.spawnScheduledUser();
        usersSpawned++;
    }

    @Override
    public void updateStage(float dt) {
        if (isFinished()) return;
        float clampedDt = Math.max(0f, Math.min(dt, 0.1f));
        super.updateStage(clampedDt);
        if (getStageTimer() >= TIME_LIMIT_SECONDS) {
            cleared = checkWinCon();
            finishStage();
        } else if (checkWinCon()) {
            cleared = true;
            finishStage();
        }
    }

    private void endStage() {
        finishStage();
        System.out.println(checkWinCon() ? "[Stage 3] CLEARED" : "[Stage 3] Not cleared");
    }

    public float getRemainingTime() {
        return Math.max(0f, TIME_LIMIT_SECONDS - getStageTimer());
    }

    @Override
    public float getTimerDisplaySeconds() {
        return getRemainingTime();
    }

    public int getUsersSpawned() {
        return usersSpawned;
    }

    // Cleared only when every one of the 50 users was offboarded as Standard or Verified.
    @Override
    public boolean checkWinCon() {
        OffboardingNode off = getOffboardingNode();
        if (off == null) return false;
        int total = off.getCompletedUsersCount();
        int standardOrMore = off.getCompletedVerifiedCount();
        return total >= TOTAL_USERS && standardOrMore == total;
    }

    @Override
    protected String getWinConditionText() {
        return "GOAL: All " + TOTAL_USERS + " users Standard or Verified";
    }
}
