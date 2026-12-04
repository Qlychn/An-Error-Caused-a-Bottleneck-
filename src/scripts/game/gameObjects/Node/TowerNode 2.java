package scripts.game.gameObjects.Node;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;

public class TowerNode extends Node {

    public enum Mode {
        USERS,
        NODES
    }

    public interface Puller {
        void pullNodes(TowerNode tower, float distance, boolean includeFixed);
        void pullUsers(TowerNode tower, float sliceDistance, float burstProgress);
    }

    public static final float TOWER_DRAW_SCALE = 1.25f;
    public static final float DEFAULT_RADIUS = 2500f;
    public static final float DEFAULT_PULL_INTERVAL = 10f;
    public static final float DEFAULT_BURST_GLIDE_DURATION = 0.45f;
    public static final float DEFAULT_NODE_PULL_STEP = 30f;
    public static final float DEFAULT_USER_PULL_STEP = 180f;
    public static final float DEFAULT_SWITCH_COOLDOWN = 25f;
    public static final float TOWER_MOVE_COOLDOWN = 30f;

    private static final Color MODE_USERS_COLOR = new Color(0.35f, 0.9f, 1f, 1f);
    private static final Color MODE_NODES_COLOR = new Color(1f, 0.75f, 0.25f, 1f);
    private static final Color BUTTON_BG = new Color(0f, 0f, 0f, 0.78f);

    private Mode mode = Mode.USERS;
    private boolean nodeModeUnlocked = true;
    private boolean includeFixedNodes = false;
    private float radius;
    private float pullInterval;
    private float burstGlideDuration;
    private float nodePullStep;
    private float userPullStep;
    private float switchCooldownDuration;
    private float pullTimer = 0f;
    private float activeBurstElapsed = 0f;
    private boolean burstActive = false;
    private float switchCooldown = 0f;
    private Puller puller;

    public TowerNode(float x, float y, float stability) {
        this(x, y, stability, DEFAULT_RADIUS, DEFAULT_PULL_INTERVAL,
                DEFAULT_NODE_PULL_STEP, DEFAULT_USER_PULL_STEP, DEFAULT_SWITCH_COOLDOWN);
    }

    public TowerNode(float x, float y, float stability, float radius, float pullInterval,
                     float nodePullStep, float userPullStep, float switchCooldownDuration) {
        super(x, y, 0f, 0f, stability, 0);
        this.radius = Math.max(0f, radius);
        this.pullInterval = Math.max(0.2f, pullInterval);
        this.burstGlideDuration = DEFAULT_BURST_GLIDE_DURATION;
        this.nodePullStep = Math.max(0f, nodePullStep);
        this.userPullStep = Math.max(0f, userPullStep);
        this.switchCooldownDuration = Math.max(0f, switchCooldownDuration);
        setNodeType("Tower");
    }

    public TowerNode(int x, int y, Vector2 bound, float stability) {
        super(x, y, bound, 0f, 0f, stability, 0);
        this.radius = DEFAULT_RADIUS;
        this.pullInterval = DEFAULT_PULL_INTERVAL;
        this.burstGlideDuration = DEFAULT_BURST_GLIDE_DURATION;
        this.nodePullStep = DEFAULT_NODE_PULL_STEP;
        this.userPullStep = DEFAULT_USER_PULL_STEP;
        this.switchCooldownDuration = DEFAULT_SWITCH_COOLDOWN;
        setNodeType("Tower");
    }

    @Override
    protected float getDrawScale() {
        return TOWER_DRAW_SCALE;
    }

    @Override
    public float getMoveCooldownDuration() {
        return TOWER_MOVE_COOLDOWN;
    }

    public Mode getMode() {
        return mode;
    }

    public void setMode(Mode mode) {
        if (mode == null) return;
        if (mode == Mode.NODES && !nodeModeUnlocked) return;
        if (this.mode != mode) {
            this.mode = mode;
            pullTimer = 0f;
            burstActive = false;
            activeBurstElapsed = 0f;
        }
    }

    public boolean isNodeModeUnlocked() {
        return nodeModeUnlocked;
    }

    public void setNodeModeUnlocked(boolean unlocked) {
        this.nodeModeUnlocked = unlocked;
        if (!unlocked && mode == Mode.NODES) {
            mode = Mode.USERS;
            pullTimer = 0f;
            burstActive = false;
            activeBurstElapsed = 0f;
        }
    }

    public boolean isIncludeFixedNodes() {
        return includeFixedNodes;
    }

    public void setIncludeFixedNodes(boolean includeFixedNodes) {
        this.includeFixedNodes = includeFixedNodes;
    }

    public float getRadius() {
        return radius;
    }

    public void setRadius(float radius) {
        this.radius = Math.max(0f, radius);
    }

    public float getBurstGlideDuration() {
        return burstGlideDuration;
    }

    public void setBurstGlideDuration(float burstGlideDuration) {
        this.burstGlideDuration = Math.max(0.05f, burstGlideDuration);
    }

    public void setPuller(Puller puller) {
        this.puller = puller;
    }

    public boolean canToggleMode() {
        return nodeModeUnlocked && switchCooldown <= 0f;
    }

    public void toggleMode() {
        if (!canToggleMode()) return;
        mode = (mode == Mode.USERS) ? Mode.NODES : Mode.USERS;
        pullTimer = 0f;
        burstActive = false;
        activeBurstElapsed = 0f;
        switchCooldown = switchCooldownDuration;
    }

    @Override
    public void update(float dt) {
        super.update(dt);
        if (switchCooldown > 0f) {
            switchCooldown = Math.max(0f, switchCooldown - dt);
        }
        if (puller == null) return;

        pullTimer += dt * getWorkRate(); // higher efficiency pulls more often
        if (pullTimer >= pullInterval) {
            pullTimer -= pullInterval;
            if (mode == Mode.NODES && nodeModeUnlocked) {
                puller.pullNodes(this, nodePullStep, includeFixedNodes);
            } else {
                burstActive = true;
                activeBurstElapsed = 0f;
            }
        }

        if (burstActive && (mode == Mode.USERS || !nodeModeUnlocked)) {
            float prevElapsed = activeBurstElapsed;
            activeBurstElapsed = Math.min(burstGlideDuration, activeBurstElapsed + dt);

            // Ease-out curve F(t) = 1 - (1 - t)^2 so displacement starts fast and slows down smoothly
            float t0 = prevElapsed / burstGlideDuration;
            float t1 = activeBurstElapsed / burstGlideDuration;
            float ease0 = 1f - (1f - t0) * (1f - t0);
            float ease1 = 1f - (1f - t1) * (1f - t1);
            float sliceDist = userPullStep * Math.max(0f, ease1 - ease0);

            puller.pullUsers(this, sliceDist, t1);

            if (activeBurstElapsed >= burstGlideDuration) {
                burstActive = false;
                activeBurstElapsed = 0f;
            }
        }
    }

    private float panelLeft() { return getX() + getSize() / 2f + getSize() * 0.05f; }
    private float panelWidth() { return getSize() * 0.95f; }
    private float buttonHeight() { return getSize() * 0.2f; }
    private float modeBottom() { return getY() + getSize() * 0.2f; }

    private boolean inModeButton(float wx, float wy) {
        return wx >= panelLeft() && wx <= panelLeft() + panelWidth()
                && wy >= modeBottom() && wy <= modeBottom() + buttonHeight();
    }

    @Override
    protected boolean onOverlayClick(float wx, float wy) {
        if (inModeButton(wx, wy)) {
            toggleMode();
            return true;
        }
        return false;
    }

    @Override
    protected void drawOverlayExtras(SpriteBatch batch) {
        float left = panelLeft(), w = panelWidth(), h = buttonHeight(), border = h * 0.08f;
        float textH = getSize() * 0.06f;
        Color accent = (mode == Mode.NODES) ? MODE_NODES_COLOR : MODE_USERS_COLOR;
        String label = !nodeModeUnlocked
                ? "Mode: USERS (Locked)"
                : (switchCooldown > 0f
                        ? "Mode: " + mode.name() + " (" + (int) Math.ceil(switchCooldown) + "s)"
                        : "Mode: " + mode.name());
        drawOverlayRect(batch, left, modeBottom(), w, h, accent);
        drawOverlayRect(batch, left + border, modeBottom() + border, w - 2f * border, h - 2f * border, BUTTON_BG);
        drawOverlayText(batch, label, left + w / 2f, modeBottom() + h / 2f, textH, accent);
    }

    @Override
    protected void drawRangeOverlay(SpriteBatch batch) {
        if (mode == Mode.NODES && nodeModeUnlocked) {
            drawRangeCircle(batch, getX(), getY(), radius, MODE_NODES_COLOR);
        }
    }
}