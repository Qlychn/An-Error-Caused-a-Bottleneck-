package scripts.game.gameObjects.Node;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import scripts.game.gameObjects.User;
import scripts.game.gameObjects.Node.ValidatorNode.ValidatedUserType;

// Turns special users (Standard / Verified / Quarantined) into the one type the player picked.
// Right-click the node and choose a type; every special user that enters is then slowly converted to it.
// Users that aren't special, or no type picked yet, just pass through.
public class ServiceNode extends Node {

    public static final float DEFAULT_TRANSFORM_DURATION = 15f; // seconds per user at 100% efficiency (very slow)

    private static final Color SERVICE_COLOR = new Color(0.65f, 0.55f, 1f, 1f);
    private static final Color PANEL_BG = new Color(0f, 0f, 0f, 0.78f);
    private static final Color BAR_BG = new Color(0.12f, 0.14f, 0.2f, 0.85f);

    private final float transformDuration;
    private final Map<User, Float> transformProgress = new HashMap<>();
    private ValidatedUserType targetType = null; // null = nothing picked yet
    private Consumer<User> transformAction;
    private int transformedCount = 0;

    public ServiceNode(float x, float y, float userAcceptRate, float processRate,
                       float stability, int userCapacity) {
        super(x, y, userAcceptRate, processRate, stability, userCapacity);
        this.transformDuration = DEFAULT_TRANSFORM_DURATION;
        setNodeType("ServiceNode");
    }

    public ServiceNode(int x, int y, Vector2 bound, float userAcceptRate, float processRate,
                       float stability, int userCapacity) {
        super(x, y, bound, userAcceptRate, processRate, stability, userCapacity);
        this.transformDuration = DEFAULT_TRANSFORM_DURATION;
        setNodeType("ServiceNode");
    }

    public ValidatedUserType getTargetType() { return targetType; }

    public void setTargetType(ValidatedUserType targetType) {
        this.targetType = targetType;
    }

    // Called after a user has been converted
    public void setTransformAction(Consumer<User> transformAction) {
        this.transformAction = transformAction;
    }

    public int getTransformedCount() { return transformedCount; }

    // A special user that isn't the picked type yet
    private boolean needsTransform(User u) {
        if (u == null || targetType == null) return false;
        String current = u.getValidatedType();
        return current != null && !targetType.label.equals(current);
    }

    // Users wait here until they are converted; everyone else can leave straight away
    public boolean isUserReadyToSend(User u) {
        return !needsTransform(u);
    }

    public float getTransformProgress(User u) {
        if (u == null) return 0f;
        return Math.min(1f, transformProgress.getOrDefault(u, 0f) / transformDuration);
    }

    @Override
    public boolean removeUser(User user) {
        boolean removed = super.removeUser(user);
        if (removed && user != null) transformProgress.remove(user);
        return removed;
    }

    @Override
    public void update(float dt) {
        super.update(dt);

        transformProgress.keySet().removeIf(u -> !getUsers().contains(u) || !needsTransform(u));

        float rate = Math.max(0.05f, getWorkRate());
        for (User u : new java.util.ArrayList<>(getUsers())) {
            if (!needsTransform(u)) continue;
            float next = transformProgress.getOrDefault(u, 0f) + dt * rate;
            if (next >= transformDuration) {
                transformProgress.remove(u);
                u.setValidationOutcome(targetType.label, targetType.bonusPoints, targetType.extraErrorChance);
                transformedCount++;
                if (transformAction != null) transformAction.accept(u);
            } else {
                transformProgress.put(u, next);
            }
        }
    }

    // ---- Right-click overlay: pick the type to convert special users into ----

    private float panelLeft() { return getX() + getSize() * 0.55f; }
    private float panelWidth() { return getSize() * 0.95f; }
    private float buttonHeight() { return getSize() * 0.12f; }
    private float buttonGap() { return getSize() * 0.02f; }
    private float buttonsBase() { return getY() + getSize() * 0.18f; }

    // Standard on top, then Verified, then Quarantined
    private float buttonBottom(int i) {
        return buttonsBase() + (2 - i) * (buttonHeight() + buttonGap());
    }

    @Override
    protected boolean onOverlayClick(float wx, float wy) {
        ValidatedUserType[] types = ValidatedUserType.values();
        for (int i = 0; i < types.length; i++) {
            float bottom = buttonBottom(i);
            if (wx >= panelLeft() && wx <= panelLeft() + panelWidth()
                    && wy >= bottom && wy <= bottom + buttonHeight()) {
                targetType = (targetType == types[i]) ? null : types[i]; // click the picked one again to clear it
                transformProgress.clear();
                return true;
            }
        }
        return false;
    }

    @Override
    protected void drawOverlayExtras(SpriteBatch batch) {
        float left = panelLeft(), w = panelWidth(), h = buttonHeight();
        float border = h * 0.1f, textH = getSize() * 0.055f;
        ValidatedUserType[] types = ValidatedUserType.values();

        for (int i = 0; i < types.length; i++) {
            Color tint = User.tintFor(types[i].label);
            float bottom = buttonBottom(i);
            boolean picked = types[i] == targetType;
            drawOverlayRect(batch, left, bottom, w, h, tint);
            if (picked) {
                drawOverlayRect(batch, left + border, bottom + border, w - 2f * border, h - 2f * border,
                        new Color(tint.r * 0.45f, tint.g * 0.45f, tint.b * 0.45f, 0.95f));
            } else {
                drawOverlayRect(batch, left + border, bottom + border, w - 2f * border, h - 2f * border, PANEL_BG);
            }
            drawOverlayText(batch, types[i].label, left + w / 2f, bottom + h / 2f, textH, picked ? Color.WHITE : tint);
        }

        float top = buttonBottom(0) + h;
        float avg = 0f;
        int count = 0;
        for (User u : getUsers()) {
            if (needsTransform(u)) { avg += getTransformProgress(u); count++; }
        }
        if (count > 0) avg /= count;

        float barH = getSize() * 0.03f;
        Color accent = targetType != null ? User.tintFor(targetType.label) : SERVICE_COLOR;
        drawOverlayRect(batch, left, top + getSize() * 0.015f, w, barH, BAR_BG);
        drawOverlayRect(batch, left, top + getSize() * 0.015f, w * Math.max(0f, Math.min(1f, avg)), barH, accent);

        String status = targetType == null ? "Pick a type" : "Converting to " + targetType.label + " (" + transformedCount + ")";
        drawOverlayText(batch, status, left + w / 2f, top + getSize() * 0.09f, textH, accent);
    }
}
