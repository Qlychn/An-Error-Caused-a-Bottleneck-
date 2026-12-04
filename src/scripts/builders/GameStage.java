package scripts.builders;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import scripts.game.Game;
import scripts.game.AudioManager;
import scripts.game.SaveData;
import scripts.game.gameObjects.Connection;
import scripts.game.gameObjects.Node.ExtractNode;
import scripts.game.gameObjects.Node.MonitorNode;
import scripts.game.gameObjects.Node.Node;
import scripts.game.gameObjects.Node.OffboardingNode;
import scripts.game.gameObjects.Node.OnboardingNode;
import scripts.game.gameObjects.Node.RouterNode;
import scripts.game.gameObjects.Node.ServiceNode;
import scripts.game.gameObjects.Node.TowerNode;
import scripts.game.gameObjects.Node.ValidatorNode;
import scripts.game.gameObjects.User;

public class GameStage {

    public static final int NODE_BAR_SLOTS = 8;
    public static final int ONBOARDING_SLOT = 0;
    public static final int VALIDATOR_SLOT = 1;
    public static final int OFFBOARDING_SLOT = NODE_BAR_SLOTS - 1;
    public static final float NODE_WORLD_SIZE = 337.5f;
    public static final float PLACEMENT_BOUNDS_MULT = 1.5f;

    public static final int POINTS_PER_PROCESSED_USER = 1000;
    public static final int POINTS_PER_ACTIVE_USER = 250;
    public static final int DELETE_PENALTY = 5000;
    public static final float MIN_SPAWN_INTERVAL = 0.35f;

    public static final class DataBlock {
        private float x;
        private float y;
        private final float size;
        private final float efficiencyBoost;
        private Node currentNode;
        private Node previousNode;
        private boolean inTransit;

        public DataBlock(float x, float y, float size, float efficiencyBoost, Node sourceNode) {
            this.x = x;
            this.y = y;
            this.size = size;
            this.efficiencyBoost = efficiencyBoost;
            this.currentNode = sourceNode;
            this.inTransit = false;
        }

        public float getX() { return x; }
        public float getY() { return y; }
        public float getSize() { return size; }
        public float getEfficiencyBoost() { return efficiencyBoost; }
        public Node getCurrentNode() { return currentNode; }
        public void setCurrentNode(Node n) { this.currentNode = n; }
        public Node getPreviousNode() { return previousNode; }
        public void setPreviousNode(Node n) { this.previousNode = n; }
        public boolean isInTransit() { return inTransit; }
        public void setInTransit(boolean inTransit) { this.inTransit = inTransit; }
        public void setPosition(float x, float y) { this.x = x; this.y = y; }
    }

    private static Texture bgUnplayed, bgPlayed, bgCompleted;
    private static Texture onboardingNodeTex, offboardingNodeTex, routerNodeTex, towerNodeTex, extractNodeTex, monitorNodeTex, validatorNodeTex, serviceNodeTex, fallbackNodeTex;
    private static Texture questionBoxTex, transparentTex;
    private static Texture catThumpTex;
    private static Texture userTex;

    private int entry;
    private String stageDesc;
    private int highScore;
    private float bestTime = -1f;
    private boolean played, cleared;
    private int lastRunScore;
    private float lastRunTime;
    private boolean lastRunCleared, lastRunNewHigh;
    private Vector2 bounds;
    private final Skin skin;
    private boolean[] avalableNodes;
    private ImageButton button;
    private Label label;
    private Label winLabel;

    private final Map<String, Integer> nodeLimits = new HashMap<>();
    private final List<User> activeUsers = new ArrayList<>();
    private final List<Node> placedNodes = new ArrayList<>();
    private final List<DataBlock> dataBlocks = new ArrayList<>();
    private int extractorScoreLoss = 0;

    protected float stageTimer = 0f;
    protected float baseSpawnInterval = 3f;
    protected float spawnInterval = 3f;
    protected float spawnAccumulator = 0f;
    private int spawnedUserCount = 0;
    private OnboardingNode onboardingNode;
    private OffboardingNode offboardingNode;

    private static final class TimedEvent {
        final float time;
        final Runnable action;
        TimedEvent(float time, Runnable action) { this.time = time; this.action = action; }
    }
    private final List<TimedEvent> timedEvents = new ArrayList<>();
    private boolean autoSpawn = true;
    private boolean finished = false;
    private int scheduledUserCount = 0;

    private static final float TRAVEL_SPEED = 700f;
    private static final Color CONNECTION_CYAN = new Color(0f, 1f, 1f, 1f);
    private static final Color CONNECTION_RED = new Color(1f, 0.15f, 0.15f, 1f);
    private static final float HEALTH_CURVE = 2.5f;
    private static final float GRADIENT_BIAS = 2f;
    private static final int GRADIENT_SEGMENTS = 12;
    private static Texture connectionPixel;
    private static final float[] quadVerts = new float[20];
    private static final Color tmpColor = new Color();
    private final List<Connection> connections = new ArrayList<>();
    private Node connectionSource;
    private Connection menuConnection; // connection whose left-click options menu is open
    private final Map<Node, Float> sendAccumulators = new HashMap<>();
    private final Map<Node, Integer> sendRoundRobin = new HashMap<>();
    private int spawnedUsersTotal = 0;

    public static final float HOLD_SECONDS = 2f;
    private Node movingNode;
    private final Set<Node> limitedNodes = new HashSet<>();
    private int deletedNodeCount = 0;
    private int deletedSatisfiedUsers = 0;

    public GameStage(int entry, String stageDesc, int highScore, Vector2 bounds, boolean[] avalableNodes, Skin skin) {
        this.entry = entry;
        this.stageDesc = stageDesc;
        loadSaved();
        this.skin = skin;
        this.bounds = bounds;
        this.avalableNodes = avalableNodes;

        loadTextures();
        button = new ImageButton(buildStyle(pickBackground()));

        label = new Label(buildText(), skin);
        label.setAlignment(Align.left);
        label.setTouchable(Touchable.disabled);

        button.clearChildren();
        button.add(label).expand().left().bottom().pad(15);

        setupDefaultBarAndLimits();
    }

    protected void setupDefaultBarAndLimits() {
        setNodeLimit("Onboarding", 999);
        setNodeLimit("Offboarding", 999);
        setNodeLimit("Validator", 999);
        setNodeLimit("Router", 999);
        setNodeLimit("Tower", 1);
        setNodeLimit("ExtractNode", 999);
        setNodeLimit("Monitor", 999);

        onboardingNode = new OnboardingNode(0f, 0f, 1.5f, 1f, 0.9f, 10, OnboardingNode.DEFAULT_RANGE);
        onboardingNode.setUserProvider(this::getActiveUsers);
        offboardingNode = new OffboardingNode(0f, 0f, 1f, 1.5f, 0.9f, 10);
    }

    protected void setNodeLimit(String nodeType, int limit) {
        nodeLimits.put(nodeType, Math.max(0, limit));
    }

    public int getRemainingNodeCount(String nodeType) {
        return nodeLimits.getOrDefault(nodeType, 0);
    }

    public boolean canPlaceNode(String nodeType) {
        return getRemainingNodeCount(nodeType) > 0;
    }

    public boolean placeNodeInStage(Node node, int offsetX, int offsetY) {
        return placeNodeInternal(node, offsetX, offsetY, true, true);
    }

    private boolean placeNodeInternal(Node node, int offsetX, int offsetY, boolean useLimit, boolean verbose) {
        if (node == null) return false;
        String type = node.getNodeType();
        if (useLimit && !canPlaceNode(type)) {
            if (verbose) System.out.println("[Stage] No remaining limit for node type: " + type);
            return false;
        }
        if (!isPlacementFree(node.getSize(), offsetX, offsetY)) {
            if (verbose) System.out.println("[Stage] Can't place " + type + " at (" + offsetX + ", " + offsetY + "): it would overlap another node or a connection.");
            return false;
        }
        if (!node.place(offsetX, offsetY, null)) return false;

        if (useLimit) {
            nodeLimits.put(type, getRemainingNodeCount(type) - 1);
            limitedNodes.add(node);
        }
        if (!placedNodes.contains(node)) placedNodes.add(node);
        if (node instanceof OnboardingNode) {
            onboardingNode = (OnboardingNode) node;
            onboardingNode.setUserProvider(this::getActiveUsers);
        } else if (node instanceof OffboardingNode) {
            offboardingNode = (OffboardingNode) node;
        } else if (node instanceof TowerNode) {
            ((TowerNode) node).setPuller(towerPuller);
        } else if (node instanceof ExtractNode) {
            wireExtractNode((ExtractNode) node);
        }
        return true;
    }

    private void wireExtractNode(ExtractNode ext) {
        ext.setOnUserExtracted(user -> extractorScoreLoss += POINTS_PER_PROCESSED_USER);
        ext.setOnDataBlockSpawned(() -> {
            DataBlock block = new DataBlock(
                    ext.getX(),
                    ext.getY(),
                    ext.getSize() * 0.28f,
                    ext.getEfficiencyGainPerBlock(),
                    ext
            );
            dataBlocks.add(block);
        });
    }

    private void consumeDataBlockOnTouch(DataBlock block, Node target) {
        if (block == null || target == null || !target.canAcceptDataBlock()) return;
        float nextEff = Math.min(ExtractNode.MAX_NODE_EFFICIENCY, target.getEfficiency() + block.getEfficiencyBoost());
        target.setEfficiency(nextEff);
        dataBlocks.remove(block);
    }

    private float getOffboardingEfficiencyMultiplier() {
        float eff = 1f;
        for (Node n : placedNodes) {
            if (n instanceof OffboardingNode) {
                eff = Math.max(eff, n.getEfficiency());
            }
        }
        if (offboardingNode != null) {
            eff = Math.max(eff, offboardingNode.getEfficiency());
        }
        return Math.max(0.1f, eff);
    }

    protected void updateSpawnIntervalFromOffboarding() {
        float offEff = getOffboardingEfficiencyMultiplier();
        spawnInterval = Math.max(MIN_SPAWN_INTERVAL, baseSpawnInterval / offEff);
    }

    // ---- Node factories ----

    public OnboardingNode createOnboardingNode() {
        OnboardingNode node = new OnboardingNode(0f, 0f, 1.5f, 1f, 0.9f, 10, OnboardingNode.DEFAULT_RANGE);
        node.setSize(NODE_WORLD_SIZE);
        node.setTexture(nodeTextureFor("Onboarding"));
        return node;
    }

    public OffboardingNode createOffboardingNode() {
        OffboardingNode node = new OffboardingNode(0f, 0f, 1f, 1.5f, 0.9f, 10);
        node.setSize(NODE_WORLD_SIZE);
        node.setTexture(nodeTextureFor("Offboarding"));
        return node;
    }

    public TowerNode createTowerNode() {
        TowerNode node = new TowerNode(0f, 0f, 0.9f);
        node.setSize(NODE_WORLD_SIZE);
        node.setTexture(nodeTextureFor("Tower"));
        node.setPuller(towerPuller);
        return node;
    }

    public RouterNode createRouterNode() {
        RouterNode node = new RouterNode(0f, 0f, 1f, 1.5f, 0.9f, 10);
        node.setSize(NODE_WORLD_SIZE);
        node.setTexture(nodeTextureFor("Router"));
        return node;
    }

    public MonitorNode createMonitorNode() {
        MonitorNode node = new MonitorNode(0f, 0f, 0.9f);
        node.setSize(NODE_WORLD_SIZE);
        node.setTexture(nodeTextureFor("Monitor"));
        return node;
    }

    public ValidatorNode createValidatorNode() {
        ValidatorNode node = new ValidatorNode(0f, 0f, 0.85f, 1.5f, 0.75f, 8);
        node.setSize(NODE_WORLD_SIZE);
        node.setTexture(nodeTextureFor("Validator"));
        return node;
    }

    public ServiceNode createServiceNode() {
        ServiceNode node = new ServiceNode(0f, 0f, 0.8f, 1.2f, 0.7f, 6);
        node.setSize(NODE_WORLD_SIZE);
        node.setTexture(nodeTextureFor("ServiceNode"));
        return node;
    }

    public ExtractNode createExtractNode() {
        ExtractNode node = new ExtractNode(0f, 0f, ExtractNode.DEFAULT_PROCESS_RATE, 1.4f, 0.75f, 8);
        node.setSize(NODE_WORLD_SIZE);
        node.setTexture(nodeTextureFor("ExtractNode"));
        wireExtractNode(node);
        return node;
    }

    private static Texture loadTextureIfExists(String path) {
        return Gdx.files.internal(path).exists() ? new Texture(Gdx.files.internal(path)) : null;
    }

    private static Texture userTexture() {
        if (userTex == null) {
            userTex = loadTextureIfExists("src/assets/User.png");
            if (userTex == null) userTex = loadTextureIfExists("src/assets/placeholderUser.png");
        }
        return userTex;
    }

    private static Texture dataBlockTexture() {
        if (catThumpTex == null) {
            catThumpTex = loadTextureIfExists("src/assets/CatThumb.png");
        }
        return catThumpTex;
    }

    public static Texture questionBoxTexture() {
        if (questionBoxTex == null) {
            questionBoxTex = loadTextureIfExists("src/assets/questionBox.png");
        }
        return questionBoxTex;
    }

    public static Texture transparentTexture() {
        if (transparentTex == null) {
            transparentTex = loadTextureIfExists("src/assets/Transparent.png");
        }
        return transparentTex;
    }

    public static Texture nodeTextureFor(String nodeType) {
        if (fallbackNodeTex == null) fallbackNodeTex = loadTextureIfExists("src/assets/placeholderNode.png");
        if ("Onboarding".equals(nodeType)) {
            if (onboardingNodeTex == null) onboardingNodeTex = loadTextureIfExists("src/assets/Onboarding.png");
            if (onboardingNodeTex != null) return onboardingNodeTex;
        } else if ("Offboarding".equals(nodeType)) {
            if (offboardingNodeTex == null) offboardingNodeTex = loadTextureIfExists("src/assets/Offboarding.png");
            if (offboardingNodeTex != null) return offboardingNodeTex;
        } else if ("Router".equals(nodeType)) {
            if (routerNodeTex == null) routerNodeTex = loadTextureIfExists("src/assets/Router.png");
            if (routerNodeTex != null) return routerNodeTex;
        } else if ("Tower".equals(nodeType)) {
            if (towerNodeTex == null) towerNodeTex = loadTextureIfExists("src/assets/Tower.png");
            if (towerNodeTex != null) return towerNodeTex;
        } else if ("ExtractNode".equals(nodeType)) {
            if (extractNodeTex == null) extractNodeTex = loadTextureIfExists("src/assets/Extract.png");
            if (extractNodeTex != null) return extractNodeTex;
        } else if ("Monitor".equals(nodeType)) {
            if (monitorNodeTex == null) monitorNodeTex = loadTextureIfExists("src/assets/Monitor.png");
            if (monitorNodeTex != null) return monitorNodeTex;
        } else if ("Validator".equals(nodeType)) {
            if (validatorNodeTex == null) validatorNodeTex = loadTextureIfExists("src/assets/Validate.png");
            if (validatorNodeTex != null) return validatorNodeTex;
        } else if ("ServiceNode".equals(nodeType)) {
            if (serviceNodeTex == null) serviceNodeTex = loadTextureIfExists("src/assets/Service.png");
            if (serviceNodeTex != null) return serviceNodeTex;
        }
        return fallbackNodeTex;
    }

    // ---- Stage-script nodes ----

    private static final int RANDOM_PLACE_TRIES = 100;

    protected void scheduleNodeAt(float t, final Node node, final int x, final int y) {
        scheduleAt(t, () -> placeScriptedNode(node, x, y));
    }

    protected void scheduleNode(float t, Node node) {
        scheduleNode(t, node, bounds);
    }

    protected void scheduleNode(float t, final Node node, final Vector2 area) {
        scheduleAt(t, () -> placeScriptedNodeRandom(node, area));
    }

    private boolean placeScriptedNode(Node node, int x, int y) {
        if (node == null) return false;
        if (node.getTexture() == null) node.setTexture(nodeTextureFor(node.getNodeType()));
        return placeNodeInternal(node, x, y, false, true);
    }

    private boolean placeScriptedNodeRandom(Node node, Vector2 area) {
        if (node == null) return false;
        Vector2 a = area != null ? area : bounds;
        if (a == null) return false;
        if (node.getTexture() == null) node.setTexture(nodeTextureFor(node.getNodeType()));

        int maxX = (int) (a.x / 2f), maxY = (int) (a.y / 2f);
        for (int i = 0; i < RANDOM_PLACE_TRIES; i++) {
            int ox = maxX > 0 ? MathUtils.random(-maxX, maxX) : 0;
            int oy = maxY > 0 ? MathUtils.random(-maxY, maxY) : 0;
            if (isPlacementFree(node.getSize(), ox, oy)
                    && placeNodeInternal(node, ox, oy, false, false)) {
                return true;
            }
        }
        System.out.println("[Stage] Couldn't find a free spot for " + node.getNodeType() + " inside " + (int) a.x + " x " + (int) a.y + ".");
        return false;
    }

    public boolean isWithinPlacementBounds(int offsetX, int offsetY) {
        if (bounds == null) return false;
        return Math.abs(offsetX) <= bounds.x * PLACEMENT_BOUNDS_MULT / 2f && Math.abs(offsetY) <= bounds.y * PLACEMENT_BOUNDS_MULT / 2f;
    }

    public boolean isPlacementFree(float size, int offsetX, int offsetY) {
        float cx = Game.WORLD_WIDTH / 2f + offsetX;
        float cy = Game.WORLD_HEIGHT / 2f + offsetY;
        for (Node n : placedNodes) {
            if (n == null) continue;
            float minDist = (size + n.getSize()) / 2f;
            if (Math.abs(cx - n.getX()) < minDist && Math.abs(cy - n.getY()) < minDist) return false;
        }
        float[] e = new float[4];
        for (Connection c : connections) {
            if (c.endpoints(e) && Connection.segmentHitsBox(e[0], e[1], e[2], e[3], cx, cy, size / 2f)) return false;
        }
        return true;
    }

    public float getEffectiveStability(Node target) {
        if (target == null) return 0f;
        float bonus = 0f;
        for (Node n : placedNodes) {
            if (n instanceof MonitorNode) {
                MonitorNode m = (MonitorNode) n;
                if (m.covers(target)) {
                    bonus += m.getStabilityBonus();
                }
            }
        }
        return Math.min(MonitorNode.MAX_EFFECTIVE_STABILITY, Math.max(0f, target.getStability() + bonus));
    }

    public void updateStage(float dt) {
        if (finished) return;
        stageTimer += dt;
        updateSpawnIntervalFromOffboarding();

        if (winLabel != null) {
            winLabel.setText(getWinConditionText());
        }

        if (autoSpawn) {
            spawnAccumulator += dt;
            while (spawnAccumulator >= spawnInterval) {
                spawnAccumulator -= spawnInterval;
                spawnScheduledUser();
            }
        }

        for (int i = 0; i < timedEvents.size(); ) {
            TimedEvent e = timedEvents.get(i);
            if (e.time <= stageTimer) {
                timedEvents.remove(i);
                e.action.run();
            } else {
                i++;
            }
        }

        for (Node n : new ArrayList<>(placedNodes)) {
            if (n != null) {
                n.update(dt);
            }
        }
        updateConnections(dt);
        activeUsers.removeIf(User::isCompleted);
    }

    // ---- Scheduling API ----

    protected void scheduleAt(float t, Runnable action) {
        if (action == null) return;
        TimedEvent ev = new TimedEvent(Math.max(0f, t), action);
        int idx = timedEvents.size();
        while (idx > 0 && timedEvents.get(idx - 1).time > ev.time) idx--;
        timedEvents.add(idx, ev);
    }

    protected void scheduleUser(float t) {
        scheduledUserCount++;
        scheduleAt(t, this::spawnScheduledUser);
    }

    protected void scheduleUserAt(float t, final int x, final int y) {
        scheduledUserCount++;
        scheduleAt(t, () -> spawnUserAt(x, y));
    }

    protected void setAutoSpawn(boolean autoSpawn) { this.autoSpawn = autoSpawn; }

    // A silent stage (the main menu demo) never plays sound effects
    private boolean silent = false;
    protected void setSilent(boolean silent) { this.silent = silent; }

    // ---- Progress / finish ----

    public int getTotalUsers() { return scheduledUserCount > 0 ? scheduledUserCount : spawnedUsersTotal; }

    public int getSatisfiedUsers() {
        int total = 0;
        for (Node n : placedNodes) {
            if (n instanceof OffboardingNode) total += ((OffboardingNode) n).getCompletedUsersCount();
        }
        return total + deletedSatisfiedUsers;
    }

    public boolean isFinished() { return finished; }

    protected void finishStage() {
        if (finished) return;
        finished = true;
        int score = getScore();
        float time = getStageTimer();
        boolean win = checkWinCon();
        boolean newHigh = SaveData.recordResult(entry, score, time, win);
        lastRunScore = score;
        lastRunTime = time;
        lastRunCleared = win;
        lastRunNewHigh = newHigh;
        System.out.println("[Stage " + entry + "] Finished: score " + score + ", time " + formatTime(time)
                + (win ? ", CLEARED" : ", not cleared") + (newHigh ? " - new high score!" : ""));
        loadSaved();
        refreshButton();
    }

    private void loadSaved() {
        highScore = SaveData.getHighScore(entry);
        bestTime = SaveData.getBestTime(entry);
        cleared = SaveData.isCleared(entry);
        played = SaveData.isPlayed(entry) || highScore > 0 || cleared;
    }

    private void refreshButton() {
        button.setStyle(buildStyle(pickBackground()));
        label.setText(buildText());
    }

    public int getLastRunScore() { return lastRunScore; }
    public float getLastRunTime() { return lastRunTime; }
    public boolean wasLastRunCleared() { return lastRunCleared; }
    public boolean wasLastRunNewHighScore() { return lastRunNewHigh; }

    public static String formatTime(float seconds) {
        int s = Math.max(0, Math.round(seconds));
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }

    public int getScore() {
        int active = activeUsers.size();
        int bonus = 0;
        for (User u : activeUsers) {
            if (u != null) bonus += u.getBonusPoints();
        }
        float processedPoints = deletedSatisfiedUsers * POINTS_PER_PROCESSED_USER;
        for (Node n : placedNodes) {
            if (n instanceof OffboardingNode) {
                processedPoints += ((OffboardingNode) n).getCompletedScoreSum() * POINTS_PER_PROCESSED_USER;
            }
        }
        int raw = Math.round(processedPoints) + active * POINTS_PER_ACTIVE_USER + bonus;
        int totalDeductions = extractorScoreLoss + deletedNodeCount * DELETE_PENALTY;
        return Math.max(0, raw - totalDeductions);
    }

    public float getTimerDisplaySeconds() {
        return getStageTimer();
    }

    protected void spawnScheduledUser() {
        int maxX = bounds != null ? (int) (bounds.x / 2f) : 300;
        int maxY = bounds != null ? (int) (bounds.y / 2f) : 200;
        int ox = maxX > 0 ? MathUtils.random(-maxX, maxX) : 0;
        int oy = maxY > 0 ? MathUtils.random(-maxY, maxY) : 0;
        spawnUserAt(ox, oy);
    }

    protected void spawnUserAt(int offsetX, int offsetY) {
        spawnedUserCount++;
        spawnedUsersTotal++;
        User user = new User("User #" + spawnedUserCount, new Vector2());
        if (bounds != null && (Math.abs(offsetX) > bounds.x / 2f || Math.abs(offsetY) > bounds.y / 2f)) {
            System.out.println("[Stage] Can't spawn user at (" + offsetX + ", " + offsetY + "): out of stage bounds.");
            return;
        }
        user.setPosition(Game.WORLD_WIDTH / 2f + offsetX, Game.WORLD_HEIGHT / 2f + offsetY);
        user.setUserPlaceholderTexture(userTexture());
        activeUsers.add(user);
        if (!silent) AudioManager.playSfx("user_spawn");
    }

    public List<User> getActiveUsers() {
        return Collections.unmodifiableList(activeUsers);
    }

    public List<Node> getPlacedNodes() {
        return Collections.unmodifiableList(placedNodes);
    }

    public float getStageTimer() { return stageTimer; }

    /** Override in subclasses to show a win condition on the left side during gameplay. */
    protected String getWinConditionText() {
        return "";
    }
    public void setSpawnInterval(float spawnInterval) {
        this.baseSpawnInterval = Math.max(0.1f, spawnInterval);
        updateSpawnIntervalFromOffboarding();
    }
    public Vector2 getBounds() { return bounds; }
    public OnboardingNode getOnboardingNode() { return onboardingNode; }
    public OffboardingNode getOffboardingNode() { return offboardingNode; }

    // ================= Hold to move / hold to delete =================

    public boolean isMoving() { return movingNode != null; }
    public Node getMovingNode() { return movingNode; }
    public void cancelMove() { movingNode = null; }

    public boolean beginMove(Node node) {
        if (node == null || !placedNodes.contains(node)) return false;
        if (!node.isMoveReady()) {
            System.out.println("[Move] " + node.getNodeType() + " can be moved again in " + (int) Math.ceil(node.getMoveCooldown()) + "s.");
            return false;
        }
        connectionSource = null;
        movingNode = node;
        System.out.println("[Move] Click a free spot to move the " + node.getNodeType() + " (right-click or ESC to cancel).");
        return true;
    }

    public boolean isMoveFree(Node node, int offsetX, int offsetY) {
        if (node == null) return false;
        float oldX = node.getX(), oldY = node.getY();
        node.setPosition(Game.WORLD_WIDTH / 2f + offsetX, Game.WORLD_HEIGHT / 2f + offsetY);
        try {
            for (Node n : placedNodes) {
                if (n == null || n == node) continue;
                float minDist = (node.getSize() + n.getSize()) / 2f;
                if (Math.abs(node.getX() - n.getX()) < minDist && Math.abs(node.getY() - n.getY()) < minDist) return false;
            }
            float[] e = new float[4];
            for (Connection c : connections) {
                boolean mine = c.getFrom() == node || c.getTo() == node;
                if (!c.endpoints(e)) { if (mine) return false; else continue; }
                for (Node n : placedNodes) {
                    if (n == null || n == c.getFrom() || n == c.getTo()) continue;
                    if (Connection.segmentHitsBox(e[0], e[1], e[2], e[3], n.getX(), n.getY(), n.getSize() / 2f)) return false;
                }
                if (!mine && Connection.segmentHitsBox(e[0], e[1], e[2], e[3], node.getX(), node.getY(), node.getSize() / 2f)) return false;
            }
            return true;
        } finally {
            node.setPosition(oldX, oldY);
        }
    }

    public boolean finishMoveAt(float worldX, float worldY) {
        if (movingNode == null) return false;
        int ox = Math.round(worldX - Game.WORLD_WIDTH / 2f);
        int oy = Math.round(worldY - Game.WORLD_HEIGHT / 2f);
        if (!isMoveFree(movingNode, ox, oy)) {
            System.out.println("[Move] Can't move it there: out of bounds, overlapping a node, or a connection would hit a node.");
            return false;
        }
        movingNode.setPosition(Game.WORLD_WIDTH / 2f + ox, Game.WORLD_HEIGHT / 2f + oy);
        movingNode.startMoveCooldown();
        System.out.println("[Move] Moved " + movingNode.getNodeType() + ". It can be moved again in " + (int) movingNode.getMoveCooldownDuration() + "s.");
        movingNode = null;
        return true;
    }

    // ================= Tower pulls =================

    private static final float PULL_SUBSTEP = 25f;

    private final TowerNode.Puller towerPuller = new TowerNode.Puller() {
        @Override
        public void pullNodes(TowerNode tower, float distance, boolean includeFixed) {
            pullNodesToward(tower, distance, includeFixed);
        }

        @Override
        public void pullUsers(TowerNode tower, float sliceDistance, float burstProgress) {
            pullUsersToward(tower, sliceDistance, burstProgress);
        }
    };

    private void pullNodesToward(TowerNode tower, float distance, boolean includeFixed) {
        if (tower == null || !placedNodes.contains(tower)) return;
        List<Node> order = new ArrayList<>();
        for (Node n : placedNodes) {
            if (n == null || n == tower || n == movingNode) continue;
            if (!includeFixed && (n instanceof OnboardingNode || n instanceof OffboardingNode)) continue;
            order.add(n);
        }
        order.sort(java.util.Comparator.comparingDouble(
                n -> Math.hypot(tower.getX() - n.getX(), tower.getY() - n.getY())));

        for (Node n : order) {
            float moved = 0f;
            while (moved < distance - 0.01f) {
                float dx = tower.getX() - n.getX(), dy = tower.getY() - n.getY();
                float d = (float) Math.hypot(dx, dy);
                if (d < 1f) break;
                float step = Math.min(PULL_SUBSTEP, Math.min(distance - moved, d));
                int ox = Math.round(n.getX() + dx / d * step - Game.WORLD_WIDTH / 2f);
                int oy = Math.round(n.getY() + dy / d * step - Game.WORLD_HEIGHT / 2f);
                if (!isMoveFree(n, ox, oy)) break;
                n.setPosition(Game.WORLD_WIDTH / 2f + ox, Game.WORLD_HEIGHT / 2f + oy);
                moved += step;
            }
        }
    }

    private void pullUsersToward(TowerNode tower, float sliceDistance, float burstProgress) {
        if (tower == null || !placedNodes.contains(tower) || sliceDistance <= 0f) return;
        if (!silent) AudioManager.towerDrag();
        float stopDist = tower.getSize() * 0.25f;

        for (User u : activeUsers) {
            if (u == null || u.isPlaced() || u.isDrifting() || u.isCompleted()) continue;
            float dx = tower.getX() - u.getX();
            float dy = tower.getY() - u.getY();
            float dist = (float) Math.hypot(dx, dy);
            if (dist <= stopDist) continue;

            float step = Math.min(sliceDistance, dist - stopDist);
            u.setPosition(u.getX() + (dx / dist) * step, u.getY() + (dy / dist) * step);
        }
    }

    public boolean removeNode(Node node) {
        if (node == null || !placedNodes.remove(node)) return false;
        if (movingNode == node) movingNode = null;
        if (connectionSource == node) connectionSource = null;

        for (Iterator<Connection> it = connections.iterator(); it.hasNext(); ) {
            Connection c = it.next();
            if (c.getFrom() != node && c.getTo() != node) continue;
            Node other = c.getFrom() == node ? c.getTo() : c.getFrom();
            for (Connection.Transit t : c.getTransit()) {
                Node origin = t.target == c.getTo() ? c.getFrom() : c.getTo();
                if (origin == node) {
                    t.user.release(node.getX(), node.getY());
                } else if (!origin.addUser(t.user)) {
                    t.user.release(origin.getX(), origin.getY());
                } else {
                    t.user.setPosition(origin.getX(), origin.getY());
                }
            }
            c.getTransit().clear();
            c.getDataTransit().clear();
            other.removeConnection(node);
            it.remove();
        }

        for (User u : new ArrayList<>(node.getUsers())) {
            node.removeUser(u);
            u.release(node.getX(), node.getY());
        }
        if (node instanceof OffboardingNode) deletedSatisfiedUsers += ((OffboardingNode) node).getCompletedUsersCount();
        node.onRemovedFromStage();
        deletedNodeCount++;

        if (limitedNodes.remove(node)) {
            nodeLimits.put(node.getNodeType(), getRemainingNodeCount(node.getNodeType()) + 1);
        }
        sendAccumulators.remove(node);
        sendRoundRobin.remove(node);
        if (onboardingNode == node) onboardingNode = null;
        if (offboardingNode == node) offboardingNode = null;
        System.out.println("[Delete] Removed " + node.getNodeType() + ".");
        return true;
    }

    public void drawMoveGhost(SpriteBatch batch, float cursorX, float cursorY) {
        Node n = movingNode;
        if (n == null || n.getTexture() == null) return;
        int ox = Math.round(cursorX - Game.WORLD_WIDTH / 2f);
        int oy = Math.round(cursorY - Game.WORLD_HEIGHT / 2f);
        boolean ok = isMoveFree(n, ox, oy);
        float size = n.getSize();
        float cx = Game.WORLD_WIDTH / 2f + ox, cy = Game.WORLD_HEIGHT / 2f + oy;
        if (ok) batch.setColor(0.4f, 1f, 0.4f, 0.65f);
        else batch.setColor(1f, 0.3f, 0.3f, 0.65f);
        batch.draw(n.getTexture(), cx - size / 2f, cy - size / 2f, size, size);
        batch.setColor(Color.WHITE);
    }

    public void drawHoldBar(SpriteBatch batch, Node n, float progress, Color color) {
        if (n == null) return;
        ensureConnectionPixel();
        float w = n.getSize() * 0.8f, h = n.getSize() * 0.07f;
        float x = n.getX() - w / 2f, y = n.getY() - n.getSize() / 2f - h * 2.5f;
        float pad = h * 0.15f;
        fillRect(batch, x - pad, y - pad, w + 2f * pad, h + 2f * pad, new Color(0f, 0f, 0f, 0.7f).toFloatBits());
        fillRect(batch, x, y, w * Math.max(0f, Math.min(1f, progress)), h, color.toFloatBits());
        batch.setColor(Color.WHITE);
    }

    // ================= Connections & Router Filter Menu =================

    public List<Connection> getConnections() { return Collections.unmodifiableList(connections); }
    public Node getConnectionSource() { return connectionSource; }
    public void clearConnectionSource() { connectionSource = null; }

    public Connection findConnectionAt(float worldX, float worldY, float tolerance) {
        Connection best = null;
        float bestDist = tolerance;
        float[] e = new float[4];
        for (Connection c : connections) {
            if (!c.endpoints(e)) continue;
            float d = Connection.distanceToSegment(worldX, worldY, e[0], e[1], e[2], e[3]);
            if (d <= bestDist) { bestDist = d; best = c; }
        }
        return best;
    }

    public boolean beginRouterConnectionEditAt(float worldX, float worldY, float tolerance) {
        Connection conn = findConnectionAt(worldX, worldY, tolerance);
        if (conn == null) return false;
        RouterNode router = null;
        if (conn.getFrom() instanceof RouterNode) router = (RouterNode) conn.getFrom();
        else if (conn.getTo() instanceof RouterNode) router = (RouterNode) conn.getTo();
        if (router == null) return false;

        closeAllRouterMenus();
        return router.beginEditConnection(conn, worldX, worldY);
    }

    public void closeAllRouterMenus() {
        for (Node n : placedNodes) {
            if (n instanceof RouterNode) ((RouterNode) n).closeFilterMenu();
        }
    }

    public boolean hasOpenRouterMenu() {
        for (Node n : placedNodes) {
            if (n instanceof RouterNode && ((RouterNode) n).isEditingConnection()) return true;
        }
        return false;
    }

    public boolean handleRouterWorldClick(float worldX, float worldY) {
        for (Node n : placedNodes) {
            if (n instanceof RouterNode && ((RouterNode) n).isEditingConnection()) {
                return ((RouterNode) n).handleWorldClick(worldX, worldY);
            }
        }
        for (int i = placedNodes.size() - 1; i >= 0; i--) {
            Node n = placedNodes.get(i);
            if (n instanceof RouterNode && ((RouterNode) n).handleWorldClick(worldX, worldY)) {
                return true;
            }
        }
        return false;
    }

    // ================= Connection options menu =================

    public boolean hasOpenConnectionMenu() { return menuConnection != null; }
    public Connection getMenuConnection() { return menuConnection; }

    public void closeConnectionMenu() { menuConnection = null; }

    /** Left-click on a connection line: open its options menu (direction + router sorting). */
    public boolean openConnectionMenuAt(float worldX, float worldY, float tolerance) {
        Connection conn = findConnectionAt(worldX, worldY, tolerance);
        if (conn == null) return false;
        closeAllRouterMenus();
        menuConnection = conn;
        return true;
    }

    /** Handles a click while the connection menu is open. Returns true if the click was consumed. */
    public boolean handleConnectionMenuClick(float worldX, float worldY) {
        if (menuConnection == null) return false;
        // Clicking the sorting button hands off to the router's filter grid (it closes this menu).
        if (menuConnection.hasRouterEndpoint() && hitSortingButton(worldX, worldY)) {
            RouterNode router = menuConnection.getAttachedRouter();
            Connection conn = menuConnection;
            menuConnection = null;
            if (router != null) router.beginEditConnection(conn, worldX, worldY);
            return true;
        }
        if (hitDirectionButton(worldX, worldY)) {
            menuConnection.setBidirectional(!menuConnection.isBidirectional());
            System.out.println("[Connect] Connection is now "
                    + (menuConnection.isBidirectional() ? "two-way." : "one-way."));
            return true;
        }
        // Clicking anywhere else dismisses the menu.
        menuConnection = null;
        return true;
    }

    private float menuRefSize() {
        return Math.min(menuConnection.getFrom().getSize(), menuConnection.getTo().getSize());
    }
    private float menuButtonW() { return menuRefSize() * 0.5f; }
    private float menuButtonH() { return menuRefSize() * 0.14f; }
    private float menuGap() { return menuRefSize() * 0.05f; }
    private float menuPad() { return menuRefSize() * 0.05f; }

    private float menuPanelLeft(float midX) {
        int buttons = menuConnection.hasRouterEndpoint() ? 2 : 1;
        float totalW = buttons * menuButtonW() + (buttons - 1) * menuGap();
        return midX - totalW / 2f;
    }

    private float menuPanelBottom(float midY) {
        return midY - menuButtonH() / 2f - menuPad();
    }

    private boolean hitDirectionButton(float wx, float wy) {
        float left = menuPanelLeft(menuMidX());
        float bottom = menuPanelBottom(menuMidY()) + menuPad();
        return wx >= left && wx <= left + menuButtonW()
                && wy >= bottom && wy <= bottom + menuButtonH();
    }

    private boolean hitSortingButton(float wx, float wy) {
        float left = menuPanelLeft(menuMidX()) + menuButtonW() + menuGap();
        float bottom = menuPanelBottom(menuMidY()) + menuPad();
        return wx >= left && wx <= left + menuButtonW()
                && wy >= bottom && wy <= bottom + menuButtonH();
    }

    private float[] menuEnds = new float[4];
    private float menuMidX() {
        menuConnection.endpoints(menuEnds);
        return (menuEnds[0] + menuEnds[2]) * 0.5f;
    }
    private float menuMidY() {
        menuConnection.endpoints(menuEnds);
        return (menuEnds[1] + menuEnds[3]) * 0.5f;
    }

    /** Draws the connection options menu near the connection midpoint. */
    public void drawConnectionMenu(SpriteBatch batch) {
        if (menuConnection == null) return;
        ensureConnectionPixel();
        float midX = menuMidX();
        float midY = menuMidY();
        float left = menuPanelLeft(midX);
        float bottom = menuPanelBottom(midY);
        float w = menuButtonW();
        float h = menuButtonH();
        float gap = menuGap();
        float pad = menuPad();

        boolean hasRouter = menuConnection.hasRouterEndpoint();
        int buttons = hasRouter ? 2 : 1;
        float totalW = buttons * w + (buttons - 1) * gap;

        // Panel backdrop
        fillRect(batch, left - pad, bottom, totalW + 2f * pad, h + 2f * pad,
                new Color(0.08f, 0.08f, 0.08f, 0.85f).toFloatBits());

        // Direction button (single <-> double arrow)
        float by = bottom + pad;
        fillRect(batch, left, by, w, h, new Color(0f, 0f, 0f, 0.78f).toFloatBits());
        String dirText = menuConnection.isBidirectional() ? "Double arrow" : "Single arrow";
        drawCenteredText(batch, dirText, left + w / 2f, by + h / 2f, h * 0.28f, Color.CYAN);

        if (hasRouter) {
            float sx = left + w + gap;
            fillRect(batch, sx, by, w, h, new Color(0f, 0f, 0f, 0.78f).toFloatBits());
            drawCenteredText(batch, "Sorting", sx + w / 2f, by + h / 2f, h * 0.28f, Color.GOLD);
        }
        batch.setColor(Color.WHITE);
    }

    private static void drawCenteredText(SpriteBatch batch, String text, float cx, float cy, float textH, Color c) {
        Node.drawUiText(batch, text, cx, cy, textH, c);
    }

    public Node getNodeAt(float worldX, float worldY) {
        for (int i = placedNodes.size() - 1; i >= 0; i--) {
            Node n = placedNodes.get(i);
            if (n == null) continue;
            float half = n.getSize() / 2f;
            if (Math.abs(worldX - n.getX()) <= half && Math.abs(worldY - n.getY()) <= half) return n;
        }
        return null;
    }

    private Connection findConnection(Node a, Node b) {
        for (Connection c : connections) if (c.connects(a, b)) return c;
        return null;
    }

    public void clickNodeForConnection(Node clicked) {
        if (clicked == null) return;
        if (connectionSource == null) {
            connectionSource = clicked;
            System.out.println("[Connect] From " + clicked.getNodeType() + ": click another node to connect to it "
                    + "(click this node again or right-click to cancel).");
            return;
        }
        if (clicked == connectionSource) {
            connectionSource = null;
            System.out.println("[Connect] Cancelled.");
            return;
        }

        Node from = connectionSource;
        Connection existing = findConnection(from, clicked);
        if (existing != null) {
            if (existing.targetFrom(from) == clicked) {
                System.out.println("[Connect] Users can already travel from " + from.getNodeType() + " to " + clicked.getNodeType() + ".");
            } else {
                existing.setBidirectional(true);
                System.out.println("[Connect] Connection is now two-way.");
            }
            connectionSource = null;
            return;
        }

        float[] e = new float[4];
        if (!Connection.endpoints(from, clicked, e)) {
            System.out.println("[Connect] Those nodes are too close together to connect (need a gap of at least " + Connection.MIN_GAP + ").");
            return;
        }
        for (Node n : placedNodes) {
            if (n == null || n == from || n == clicked) continue;
            if (Connection.segmentHitsBox(e[0], e[1], e[2], e[3], n.getX(), n.getY(), n.getSize() / 2f)) {
                System.out.println("[Connect] Blocked: the connection would pass through another node. Pick a different node.");
                return;
            }
        }

        connections.add(new Connection(from, clicked));
        from.addConnection(clicked);
        clicked.addConnection(from);
        connectionSource = null;
        System.out.println("[Connect] Connected " + from.getNodeType() + " -> " + clicked.getNodeType() + ".");
    }

    public boolean toggleConnectionAt(float worldX, float worldY, float tolerance) {
        Connection best = findConnectionAt(worldX, worldY, tolerance);
        if (best == null) return false;
        best.setBidirectional(!best.isBidirectional());
        System.out.println("[Connect] Connection is now " + (best.isBidirectional() ? "two-way." : "one-way."));
        return true;
    }

    public boolean removeConnectionAt(float worldX, float worldY, float tolerance) {
        Connection best = findConnectionAt(worldX, worldY, tolerance);
        if (best == null) return false;

        for (Connection.Transit t : best.getTransit()) {
            Node origin = t.target == best.getTo() ? best.getFrom() : best.getTo();
            if (!origin.addUser(t.user)) t.user.release(origin.getX(), origin.getY());
            else t.user.setPosition(origin.getX(), origin.getY());
        }
        best.getTransit().clear();
        best.getDataTransit().clear();
        connections.remove(best);
        if (menuConnection == best) menuConnection = null;
        best.getFrom().removeConnection(best.getTo());
        best.getTo().removeConnection(best.getFrom());
        System.out.println("[Connect] Removed connection " + best.getFrom().getNodeType() + " -> " + best.getTo().getNodeType() + ".");
        return true;
    }

    private void updateConnections(float dt) {
        if (connections.isEmpty()) return;
        float[] e = new float[4];

        for (Connection c : connections) {
            if (c.getTransit().isEmpty() || !c.endpoints(e)) continue;
            float length = (float) Math.hypot(e[2] - e[0], e[3] - e[1]);
            float step = length > 0f ? TRAVEL_SPEED * dt / length : 1f;
            Iterator<Connection.Transit> it = c.getTransit().iterator();
            while (it.hasNext()) {
                Connection.Transit t = it.next();
                t.progress = Math.min(1f, t.progress + step);
                if (t.progress >= 1f && t.target.addUser(t.user)) {
                    t.user.setPosition(t.target.getX(), t.target.getY());
                    it.remove();
                    // Roll an error when a user enters a node: user's error-cause rate reduced by node stability.
                    t.target.simulateError(t.user.getErrorCauseRate(), t.target.getStability());
                }
            }
        }

        for (Connection c : connections) {
            if (c.getDataTransit().isEmpty() || !c.endpoints(e)) continue;
            float length = (float) Math.hypot(e[2] - e[0], e[3] - e[1]);
            float step = length > 0f ? TRAVEL_SPEED * dt / length : 1f;
            Iterator<Connection.DataTransit> dIt = c.getDataTransit().iterator();
            while (dIt.hasNext()) {
                Connection.DataTransit dtBlock = dIt.next();
                dtBlock.progress = Math.min(1f, dtBlock.progress + step);
                float px = e[0] + (e[2] - e[0]) * dtBlock.progress;
                float py = e[1] + (e[3] - e[1]) * dtBlock.progress;
                dtBlock.block.setPosition(px, py);
                if (dtBlock.progress >= 1f) {
                    dtBlock.block.setInTransit(false);
                    dIt.remove();
                    if (dtBlock.target instanceof RouterNode) {
                        // Router passes through: block stays at router to continue routing next frame
                        dtBlock.block.setCurrentNode(dtBlock.target);
                    } else {
                        consumeDataBlockOnTouch(dtBlock.block, dtBlock.target);
                    }
                }
            }
        }

        for (DataBlock db : new ArrayList<>(dataBlocks)) {
            if (db == null || db.isInTransit() || db.getCurrentNode() == null) continue;
            Node from = db.getCurrentNode();
            RouterNode router = (from instanceof RouterNode) ? (RouterNode) from : null;
            for (Connection c : connections) {
                Node target = c.targetFrom(from);
                if (target == null || target == db.getPreviousNode() || !target.canAcceptDataBlock()) continue;
                if (router != null && !router.allowsDataBlock(c)) continue;
                db.setPreviousNode(from);
                db.setCurrentNode(null);
                db.setInTransit(true);
                c.addDataTransit(db, target);
                break;
            }
        }

        for (Node n : new ArrayList<>(placedNodes)) {
            if (n != null) sendFrom(n, dt);
        }
    }

    private void sendFrom(Node n, float dt) {
        float rate = Math.max(0f, n.getProcessRate()) * n.getWorkRate();
        float acc = sendAccumulators.containsKey(n) ? sendAccumulators.get(n) : 0f;
        acc += rate * dt;
        while (acc >= 1f) {
            if (!trySend(n)) break;
            acc -= 1f;
        }
        sendAccumulators.put(n, Math.min(acc, 1f));
    }

    private boolean canForward(Node from, User u, Connection c, Node target) {
        if (target == null || u.getPreviousNode() == target) return false;
        if (!from.canSendTo(target)) return false;
        return target.getUserCount() + reservedFor(target) < target.getUserCapacity();
    }

    private boolean trySend(Node n) {
        if (n.getUserCount() == 0) return false;
        List<Connection> outs = new ArrayList<>();
        float[] e = new float[4];
        for (Connection c : connections) {
            if (c.targetFrom(n) != null && c.endpoints(e)) outs.add(c);
        }
        if (outs.isEmpty()) return false;

        if (n instanceof RouterNode) {
            return trySendFromRouter((RouterNode) n, outs);
        }

        int rr = sendRoundRobin.containsKey(n) ? sendRoundRobin.get(n) : 0;
        for (User u : new ArrayList<>(n.getUsers())) {
            if (n instanceof ExtractNode && !((ExtractNode) n).isUserReadyToSend(u)) continue;
            if (n instanceof ValidatorNode && !((ValidatorNode) n).isUserReadyToSend(u)) continue; // only validated users leave
            if (n instanceof ServiceNode && !((ServiceNode) n).isUserReadyToSend(u)) continue;     // special users wait until converted
            for (int k = 0; k < outs.size(); k++) {
                int idx = (rr + k) % outs.size();
                Connection c = outs.get(idx);
                Node target = c.targetFrom(n);
                if (!canForward(n, u, c, target)) continue;
                if (!n.removeUser(u)) continue;
                u.setPreviousNode(n);
                c.addTransit(u, target);
                sendRoundRobin.put(n, idx + 1);
                return true;
            }
        }
        return false;
    }

    private boolean trySendFromRouter(RouterNode router, List<Connection> outs) {
        int start = router.getEvenCursor();
        for (User u : new ArrayList<>(router.getUsers())) {
            for (int k = 0; k < outs.size(); k++) {
                int idx = (start + k) % outs.size();
                Connection c = outs.get(idx);
                if (!router.allowsUser(c, u)) continue;
                Node target = c.targetFrom(router);
                if (!canForward(router, u, c, target)) continue;
                if (!router.removeUser(u)) continue;
                u.setPreviousNode(router);
                c.addTransit(u, target);
                router.advanceEvenCursor(idx + 1);
                return true;
            }
        }
        return false;
    }

    private int reservedFor(Node target) {
        int count = 0;
        for (Connection c : connections) {
            for (Connection.Transit t : c.getTransit()) if (t.target == target) count++;
        }
        return count;
    }

    // ---- drawing ----

    private static float nodeHealth(Node n) {
        if (n.isBroken()) return 0f;
        float t = MathUtils.clamp((n.getEfficiency() - 0.1f) / 0.9f, 0f, 1f);
        return (float) Math.pow(t, HEALTH_CURVE);
    }

    private static Color nodeColor(Node n, Color out) {
        return out.set(CONNECTION_RED).lerp(CONNECTION_CYAN, nodeHealth(n));
    }

    private static float shapeGradient(float t, float healthStart, float healthEnd) {
        if (healthStart < healthEnd) return (float) Math.pow(t, GRADIENT_BIAS);
        if (healthStart > healthEnd) return 1f - (float) Math.pow(1f - t, GRADIENT_BIAS);
        return t;
    }

    private static float gradientBits(Color a, Color b, float t, float alpha) {
        tmpColor.set(a).lerp(b, MathUtils.clamp(t, 0f, 1f));
        tmpColor.a = alpha;
        return tmpColor.toFloatBits();
    }

    private static void ensureConnectionPixel() {
        if (connectionPixel != null) return;
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        connectionPixel = new Texture(pm);
        pm.dispose();
    }

    private static void putVertex(int i, float x, float y, float colorBits) {
        int o = i * 5;
        quadVerts[o] = x;
        quadVerts[o + 1] = y;
        quadVerts[o + 2] = colorBits;
        quadVerts[o + 3] = 0f;
        quadVerts[o + 4] = 0f;
    }

    private static void drawQuad(SpriteBatch b, float x1, float y1, float c1, float x2, float y2, float c2,
                                 float x3, float y3, float c3, float x4, float y4, float c4) {
        putVertex(0, x1, y1, c1);
        putVertex(1, x2, y2, c2);
        putVertex(2, x3, y3, c3);
        putVertex(3, x4, y4, c4);
        b.draw(connectionPixel, quadVerts, 0, 20);
    }

    private static void fillRect(SpriteBatch b, float x, float y, float w, float h, float bits) {
        drawQuad(b, x, y, bits, x, y + h, bits, x + w, y + h, bits, x + w, y, bits);
    }

    public void drawConnections(SpriteBatch batch, OrthographicCamera cam, float cursorX, float cursorY) {
        ensureConnectionPixel();
        float upp = cam.viewportWidth * cam.zoom / Math.max(1, Gdx.graphics.getWidth());
        float[] e = new float[4];
        for (Connection c : connections) {
            if (!c.endpoints(e)) continue;
            drawArrow(batch, c, e, upp);
            drawTransit(batch, c, e);
            drawDataTransit(batch, c, e);
        }
        if (connectionSource != null) drawConnectionPreview(batch, upp, cursorX, cursorY);
        drawStationaryDataBlocks(batch);
        batch.setColor(Color.WHITE);
    }

    /** Draw router filter badges on connections and open filter menus — call AFTER nodes are drawn so they appear on top. */
    public void drawRouterOverlays(SpriteBatch batch, OrthographicCamera cam, float cursorX, float cursorY) {
        float upp = cam.viewportWidth * cam.zoom / Math.max(1, Gdx.graphics.getWidth());
        float[] e = new float[4];
        for (Connection c : connections) {
            if (!c.endpoints(e)) continue;
            drawRouterFilterBadgeIfAny(batch, c, e);
        }
        for (Node n : placedNodes) {
            if (n instanceof RouterNode && ((RouterNode) n).isEditingConnection()) {
                ((RouterNode) n).drawFilterMenu(batch, userTexture(), dataBlockTexture());
            }
        }
        batch.setColor(Color.WHITE);
    }

    private void drawRouterFilterBadgeIfAny(SpriteBatch batch, Connection c, float[] e) {
        RouterNode router = null;
        if (c.getFrom() instanceof RouterNode) router = (RouterNode) c.getFrom();
        else if (c.getTo() instanceof RouterNode) router = (RouterNode) c.getTo();
        if (router == null) return;
        float midX = (e[0] + e[2]) * 0.5f;
        float midY = (e[1] + e[3]) * 0.5f;
        router.drawConnectionFilterBadge(batch, c, midX, midY, userTexture(), dataBlockTexture());
    }

    private void drawSingleDataBlock(SpriteBatch batch, DataBlock db) {
        Texture tex = dataBlockTexture();
        float half = db.getSize() / 2f * 0.85f;
        if (tex != null) {
            batch.setColor(Color.WHITE);
            batch.draw(tex, db.getX() - half, db.getY() - half, half * 2f, half * 2f);
        } else {
            fillRect(batch, db.getX() - half, db.getY() - half, half * 2f, half * 2f, Color.TEAL.toFloatBits());
        }
    }

    private void drawStationaryDataBlocks(SpriteBatch batch) {
        for (DataBlock db : dataBlocks) {
            if (db != null && !db.isInTransit()) {
                drawSingleDataBlock(batch, db);
            }
        }
    }

    private void drawDataTransit(SpriteBatch batch, Connection c, float[] e) {
        for (Connection.DataTransit dtBlock : c.getDataTransit()) {
            if (dtBlock != null && dtBlock.block != null) {
                drawSingleDataBlock(batch, dtBlock.block);
            }
        }
    }

    private void drawArrow(SpriteBatch batch, Connection c, float[] e, float upp) {
        float sx = e[0], sy = e[1], ex = e[2], ey = e[3];
        float len = (float) Math.hypot(ex - sx, ey - sy);
        if (len <= 0f) return;
        float ux = (ex - sx) / len, uy = (ey - sy) / len;
        float nx = -uy, ny = ux;

        float ref = Math.min(c.getFrom().getSize(), c.getTo().getSize());
        float h = Math.max(0.03f * ref, 2.5f * upp) / 2f;
        float head = Math.min(Math.max(0.14f * ref, 12f * upp), len / 2.2f);
        float hw = head * 0.55f;
        boolean both = c.isBidirectional();

        Color ca = nodeColor(c.getFrom(), new Color()), cb = nodeColor(c.getTo(), new Color());
        float a = 0.95f;

        float shaftStart = both ? head * 0.9f : 0f;
        float shaftEnd = len - head * 0.9f;
        float hs = nodeHealth(c.getFrom()), he = nodeHealth(c.getTo());
        for (int i = 0; i < GRADIENT_SEGMENTS; i++) {
            float d0 = shaftStart + (shaftEnd - shaftStart) * i / GRADIENT_SEGMENTS;
            float d1 = shaftStart + (shaftEnd - shaftStart) * (i + 1) / GRADIENT_SEGMENTS;
            float c0 = gradientBits(ca, cb, shapeGradient(d0 / len, hs, he), a);
            float c1 = gradientBits(ca, cb, shapeGradient(d1 / len, hs, he), a);
            float x1 = sx + ux * d0, y1 = sy + uy * d0;
            float x2 = sx + ux * d1, y2 = sy + uy * d1;
            drawQuad(batch, x1 - nx * h, y1 - ny * h, c0, x1 + nx * h, y1 + ny * h, c0,
                    x2 + nx * h, y2 + ny * h, c1, x2 - nx * h, y2 - ny * h, c1);
        }

        float bx = ex - ux * head, by = ey - uy * head;
        float endBits = gradientBits(ca, cb, 1f, a);
        drawQuad(batch, ex, ey, endBits, bx + nx * hw, by + ny * hw, endBits, bx - nx * hw, by - ny * hw, endBits,
                bx - nx * hw, by - ny * hw, endBits);

        if (both) {
            float cx = sx + ux * head, cy = sy + uy * head;
            float startBits = gradientBits(ca, cb, 0f, a);
            drawQuad(batch, sx, sy, startBits, cx + nx * hw, cy + ny * hw, startBits, cx - nx * hw, cy - ny * hw, startBits,
                    cx - nx * hw, cy - ny * hw, startBits);
        }
    }

    private void drawTransit(SpriteBatch batch, Connection c, float[] e) {
        float ref = Math.min(c.getFrom().getSize(), c.getTo().getSize());
        float half = ref * 0.13f;
        float border = half * 0.25f;
        float purple = new Color(0.3f, 0f, 0.8f, 1f).toFloatBits(), gold = Color.GOLD.toFloatBits();
        for (Connection.Transit t : c.getTransit()) {
            float p = t.target == c.getTo() ? t.progress : 1f - t.progress;
            float px = e[0] + (e[2] - e[0]) * p, py = e[1] + (e[3] - e[1]) * p;
            Texture tex = t.user.getUserPlaceholderTexture();
            if (tex != null) {
                batch.setColor(t.user.getDrawColor());
                batch.draw(tex, px - half, py - half, half * 2f, half * 2f);
                batch.setColor(Color.WHITE);
            } else {
                fillRect(batch, px - half, py - half, half * 2f, half * 2f, purple);
                fillRect(batch, px - half + border, py - half + border, (half - border) * 2f, (half - border) * 2f, gold);
            }
        }
    }

    private void drawConnectionPreview(SpriteBatch batch, float upp, float cursorX, float cursorY) {
        Node n = connectionSource;
        float size = n.getSize();
        float pulse = 0.55f + 0.45f * (float) Math.sin(stageTimer * 6f);
        float bits = gradientBits(CONNECTION_CYAN, CONNECTION_CYAN, 0f, pulse);

        float pad = size * 0.04f, t = Math.max(size * 0.02f, 2f * upp);
        float half = size / 2f + pad;
        float x0 = n.getX() - half, y0 = n.getY() - half, full = half * 2f;
        fillRect(batch, x0, y0, full, t, bits);
        fillRect(batch, x0, y0 + full - t, full, t, bits);
        fillRect(batch, x0, y0, t, full, bits);
        fillRect(batch, x0 + full - t, y0, t, full, bits);

        float dx = cursorX - n.getX(), dy = cursorY - n.getY();
        float m = Math.max(Math.abs(dx), Math.abs(dy));
        float f = (size / 2f) / Math.max(m, 1e-3f);
        if (f >= 1f) return;
        float sx = n.getX() + dx * f, sy = n.getY() + dy * f;
        float len = (float) Math.hypot(cursorX - sx, cursorY - sy);
        if (len <= 0f) return;
        float nx = -(cursorY - sy) / len, ny = (cursorX - sx) / len;
        float h = Math.max(size * 0.012f, 1.5f * upp) / 2f;
        float lineBits = gradientBits(CONNECTION_CYAN, CONNECTION_CYAN, 0f, 0.5f);
        drawQuad(batch, sx - nx * h, sy - ny * h, lineBits, sx + nx * h, sy + ny * h, lineBits,
                cursorX + nx * h, cursorY + ny * h, lineBits, cursorX - nx * h, cursorY - ny * h, lineBits);
    }

    public void resetStageState() {
        stageTimer = 0f;
        spawnAccumulator = 0f;
        baseSpawnInterval = 3f;
        spawnInterval = 3f;
        spawnedUserCount = 0;
        spawnedUsersTotal = 0;
        finished = false;
        timedEvents.clear();
        scheduledUserCount = 0;
        for (User u : activeUsers) {
            if (u != null) u.dispose();
        }
        activeUsers.clear();
        placedNodes.clear();
        dataBlocks.clear();
        extractorScoreLoss = 0;
        connections.clear();
        connectionSource = null;
        menuConnection = null;

        if (winLabel != null) {
            winLabel.remove();
            winLabel = null;
        }
        sendAccumulators.clear();
        sendRoundRobin.clear();
        nodeLimits.clear();
        movingNode = null;
        limitedNodes.clear();
        deletedSatisfiedUsers = 0;
        deletedNodeCount = 0;
        setupDefaultBarAndLimits();
    }

    private String buildText() {
        return stageDesc + "\nHigh score: " + highScore
                + "   Best time: " + (bestTime >= 0f ? formatTime(bestTime) : "--:--");
    }

    private static void loadTextures() {
        if (bgUnplayed != null) return;
        bgUnplayed  = new Texture(Gdx.files.internal("src/assets/stages/unplayed.png"));
        bgPlayed    = new Texture(Gdx.files.internal("src/assets/stages/played.png"));
        bgCompleted = new Texture(Gdx.files.internal("src/assets/stages/completed.png"));
    }

    private Texture pickBackground() {
        if (cleared) return bgCompleted;
        if (played)  return bgPlayed;
        return bgUnplayed;
    }

    private ImageButtonStyle buildStyle(Texture tex) {
        TextureRegionDrawable bg = new TextureRegionDrawable(tex);
        ImageButtonStyle style = new ImageButtonStyle();
        style.up = bg;
        style.down = bg.tint(new Color(0.7f, 0.7f, 0.7f, 1f));
        return style;
    }

    public void setHighScore(int newScore) {
        if (newScore <= highScore) return;
        SaveData.recordResult(entry, newScore, 0f, false);
        loadSaved();
        refreshButton();
    }

    public int getHighScore() { return highScore; }
    public float getBestTime() { return bestTime; }

    public ImageButton getButton() { return button; }
    public int getEntry() { return entry; }

    public static void disposeTextures() {
        if (bgUnplayed != null)  bgUnplayed.dispose();
        if (bgPlayed != null)    bgPlayed.dispose();
        if (bgCompleted != null) bgCompleted.dispose();
        bgUnplayed = bgPlayed = bgCompleted = null;
        if (connectionPixel != null) { connectionPixel.dispose(); connectionPixel = null; }
        if (onboardingNodeTex != null)  { onboardingNodeTex.dispose();  onboardingNodeTex = null; }
        if (offboardingNodeTex != null) { offboardingNodeTex.dispose(); offboardingNodeTex = null; }
        if (routerNodeTex != null)      { routerNodeTex.dispose();      routerNodeTex = null; }
        if (towerNodeTex != null)       { towerNodeTex.dispose();       towerNodeTex = null; }
        if (extractNodeTex != null)     { extractNodeTex.dispose();     extractNodeTex = null; }
        if (serviceNodeTex != null)     { serviceNodeTex.dispose();     serviceNodeTex = null; }
        if (monitorNodeTex != null)  { monitorNodeTex.dispose();  monitorNodeTex = null; }
        if (validatorNodeTex != null) { validatorNodeTex.dispose(); validatorNodeTex = null; }
        if (questionBoxTex != null)     { questionBoxTex.dispose();     questionBoxTex = null; }
        if (transparentTex != null)     { transparentTex.dispose();     transparentTex = null; }
        if (catThumpTex != null)        { catThumpTex.dispose();        catThumpTex = null; }
        if (fallbackNodeTex != null)    { fallbackNodeTex.dispose();    fallbackNodeTex = null; }
        if (userTex != null)            { userTex.dispose();            userTex = null; }
    }

    public void startStage() {
        SaveData.markPlayed(entry);
        loadSaved();
        refreshButton();
        resetStageState();
        createWinLabel();
        playCutscene();
    }

    /** Creates the left-side win condition label for this run (after reset cleared any old one). */
    protected void createWinLabel() {
        if (Game.inGameUIStage == null) return;
        winLabel = new Label("", skin);
        winLabel.setName("winLabel");
        winLabel.setAlignment(Align.left);
        winLabel.setFontScale(0.85f);
        winLabel.setColor(1f, 0.9f, 0.4f, 1f);
        winLabel.setTouchable(Touchable.disabled);
        winLabel.setPosition(30f, Game.inGameUIStage.getHeight() - 90f);
        Game.inGameUIStage.addActor(winLabel);
    }

    public void playCutscene() {
        System.out.print("Cutscene not made yet");
    }

    public boolean checkWinCon() {
        boolean win = false;
        System.out.print("Wincon undefined");
        return win;
    }
}