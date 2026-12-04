package scripts.stages;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import scripts.builders.GameStage;
import scripts.game.gameObjects.Node.ExtractNode;
import scripts.game.gameObjects.Node.MonitorNode;
import scripts.game.gameObjects.Node.Node;
import scripts.game.gameObjects.Node.OnboardingNode;
import scripts.game.gameObjects.Node.OffboardingNode;
import scripts.game.gameObjects.Node.RouterNode;
import scripts.game.gameObjects.Node.ServiceNode;
import scripts.game.gameObjects.Node.TowerNode;
import scripts.game.gameObjects.Node.ValidatorNode;
import scripts.game.Game;
import scripts.game.gameObjects.User;

// Background simulation shown on the main menu when no stage is active.
// It auto-plays: nodes are pre-placed, users spawn and route themselves forever.
public class MenuDemoStage extends GameStage {

    private boolean initialized = false;

    public MenuDemoStage(Skin skin) {
        super(
                0,
                "Menu Demo",
                0,
                new Vector2(6000, 4000),
                new boolean[]{true, true, true, true, true, true, true, true},
                skin
        );
        setAutoSpawn(false);
        setSilent(true); // the demo must not play spawn / tower sounds behind the menu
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
    public void startStage() {
        super.startStage();
        initialized = false;
    }

    @Override
    public void updateStage(float dt) {
        if (isFinished()) return;
        float clampedDt = Math.max(0f, Math.min(dt, 0.1f));
        super.updateStage(clampedDt);

        if (!initialized) {
            buildDemo();
            initialized = true;
        }

        for (Node n : demoNodes) {
            if (n.isBroken()) n.setBroken(false);
        }

        // Spawn a user every 0.6s so the demo stays busy.
        spawnAccumulator += clampedDt;
        while (spawnAccumulator >= 0.6f) {
            spawnAccumulator -= 0.6f;
            int free = 0;
            for (User u : getActiveUsers()) {
                if (u != null && !u.isPlaced()) free++;
            }
            if (free < 10) {
                spawnUserAt(onbX + MathUtils.random(-SPAWN_SPREAD, SPAWN_SPREAD),
                            onbY + MathUtils.random(-SPAWN_SPREAD, SPAWN_SPREAD));
            }
        }

        if (getSatisfiedUsers() >= 999) finishStage(); // never actually finishes
    }

    // Users are spawned around the Onboarding node so they are always within its collect range.
    private int onbX = -2000, onbY = 1000;
    private static final int SPAWN_SPREAD = 700;
    private static final int JITTER = 300;      // how far each node may drift from its base spot
    private static final int MAX_ATTEMPTS = 30; // re-roll the layout until every connection is valid

    private final java.util.List<Node> demoNodes = new java.util.ArrayList<>();

    private <T extends Node> T place(T node, int baseX, int baseY) {
        // Try a few random offsets so a node that lands on another one is just re-rolled.
        for (int i = 0; i < 10; i++) {
            int x = baseX + MathUtils.random(-JITTER, JITTER);
            int y = baseY + MathUtils.random(-JITTER, JITTER);
            if (placeNodeInStage(node, x, y)) {
                demoNodes.add(node);
                node.setStability(1f); // nobody answers error questions on the menu, so demo nodes never break
                return node;
            }
        }
        return null;
    }

    private static boolean linked(Node a, Node b) {
        if (a == null || b == null) return false;
        for (Node c : a.getConnections()) if (c == b) return true;
        return false;
    }

    // Tower and Monitor have capacity 0 (they can't hold users), so they are NOT part of the chain.
    // They sit off to the side as scenery. Positions are randomised a little each launch.
    private void buildDemo() {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            resetStageState(); // clears nodes, connections and users, and restores the node limits
            demoNodes.clear();

            OnboardingNode onb = place(createOnboardingNode(), -700, 800);
            RouterNode r1 = place(createRouterNode(), 240, 800);
            ValidatorNode v = place(createValidatorNode(), 1260, 800);
            ServiceNode svc = place(createServiceNode(), 2200, 150);
            ExtractNode ext = place(createExtractNode(), 1470, -750);
            OffboardingNode off = place(createOffboardingNode(), 240, -750);
            place(createTowerNode(), -700, -450);
            place(createMonitorNode(), 1260, 50);

            if (onb == null || r1 == null || v == null || svc == null || ext == null || off == null) continue;

            // Chain: Onboarding -> Router -> Validator -> Service -> Extract -> Offboarding
            connectNodes(onb, r1);
            connectNodes(r1, v);
            connectNodes(v, svc);
            connectNodes(svc, ext);
            connectNodes(ext, off);

            if (linked(onb, r1) && linked(r1, v) && linked(v, svc) && linked(svc, ext) && linked(ext, off)) {
                onbX = Math.round((onb.getX() - Game.WORLD_WIDTH / 2f));
                onbY = Math.round((onb.getY() - Game.WORLD_HEIGHT / 2f));
                return;
            }
        }
        System.out.println("[MenuDemo] Could not find a valid random layout.");
    }

    private void connectNodes(Node a, Node b) {
        clickNodeForConnection(a);
        clickNodeForConnection(b);
    }

    @Override
    public boolean checkWinCon() {
        return false;
    }
}
