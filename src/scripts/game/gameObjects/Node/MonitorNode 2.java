package scripts.game.gameObjects.Node;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;

public class MonitorNode extends Node {

    public static final float DEFAULT_RADIUS = 750f;
    public static final float DEFAULT_STABILITY_BONUS = 0.25f;
    public static final float MAX_EFFECTIVE_STABILITY = 0.99f;

    private static final Color MONITOR_COLOR = new Color(0.3f, 1f, 0.65f, 1f);

    private float radius;
    private float stabilityBonus;

    public MonitorNode(float x, float y, float stability) {
        this(x, y, stability, DEFAULT_RADIUS, DEFAULT_STABILITY_BONUS);
    }

    public MonitorNode(float x, float y, float stability, float radius, float stabilityBonus) {
        super(x, y, 0f, 0f, stability, 0);
        this.radius = Math.max(0f, radius);
        this.stabilityBonus = Math.max(0f, stabilityBonus);
        setNodeType("Monitor");
    }

    public MonitorNode(int x, int y, Vector2 bound, float stability) {
        super(x, y, bound, 0f, 0f, stability, 0);
        this.radius = DEFAULT_RADIUS;
        this.stabilityBonus = DEFAULT_STABILITY_BONUS;
        setNodeType("Monitor");
    }

    public float getRadius() {
        return radius;
    }

    public void setRadius(float radius) {
        this.radius = Math.max(0f, radius);
    }

    public float getStabilityBonus() {
        return stabilityBonus * getWorkRate();
    }

    public void setStabilityBonus(float stabilityBonus) {
        this.stabilityBonus = Math.max(0f, stabilityBonus);
    }

    public boolean covers(Node target) {
        if (target == null || target == this) return false;
        float dist = (float) Math.hypot(target.getX() - getX(), target.getY() - getY());
        return dist <= radius;
    }

    @Override
    protected void drawOverlayExtras(SpriteBatch batch) {
        float left = getX() + getSize() / 2f + getSize() * 0.05f;
        float w = getSize() * 0.95f;
        float h = getSize() * 0.2f;
        float bottom = getY() + getSize() * 0.2f;
        drawOverlayRect(batch, left, bottom, w, h, new Color(0f, 0f, 0f, 0.78f));
        drawOverlayText(batch, "+" + Math.round(getStabilityBonus() * 100f) + "% Stab",
                left + w / 2f, bottom + h / 2f, getSize() * 0.06f, MONITOR_COLOR);
    }

    @Override
    protected void drawRangeOverlay(SpriteBatch batch) {
        drawRangeCircle(batch, getX(), getY(), radius, MONITOR_COLOR);
    }
}