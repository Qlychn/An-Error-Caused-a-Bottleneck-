package scripts.stages;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import scripts.builders.GameStage;
import scripts.game.gameObjects.User;

// Free-play sandbox: no timer, no score goal, nothing can be lost. Build and experiment with every
// node type at will. Users spawn infinitely (capped so they never swamp the map).
public class SandboxStage extends GameStage {

    public static final int MAX_FREE_USERS = 40;

    private boolean spawningAllowed = true;

    public SandboxStage(Skin skin) {
        super(
                4,
                "Sandbox",
                0,
                new Vector2(2500, 2500),
                new boolean[]{true, true, true, true, true, true, true, true},
                skin
        );
        setAutoSpawn(true);
        setSpawnInterval(0.5f);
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
        setNodeLimit("Tower", 999);
        setNodeLimit("ExtractNode", 999);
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
        // Sandbox never ends on its own.
    }

    @Override
    public boolean checkWinCon() {
        return false; // never clears: pure free play
    }
}
