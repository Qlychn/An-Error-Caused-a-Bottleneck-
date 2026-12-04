package scripts.game.gameObjects;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;
import scripts.game.Game;
import scripts.game.gameObjects.Node.Node;

public class User {

    public static final float WORLD_SIZE = 144f; // Width of a free user sprite in world units (was 96)

    // Drift: a user a node is about to collect eases toward it, slow at first and faster as it gets closer
    private static final float DRIFT_MIN_SPEED = 45f;   // world units per second when the drift starts (short drifts)
    private static final float DRIFT_MAX_SPEED = 650f;  // world units per second right before arriving (short drifts)
    private static final float DRIFT_MIN_PER_DIST = 0.15f; // long drifts start at this fraction of their distance per second...
    private static final float DRIFT_MAX_PER_DIST = 2f;    // ...and end at this, so a far user doesn't take ages
    private static final float DRIFT_ARRIVE_DIST = 6f;  // closer than this counts as arrived

    private String name;
    private float x;
    private float y;
    private boolean placed = false; // True when placed in world or node
    private Node previousNode; // The node this user last left, so it never goes straight back
    private boolean completed = false; // True once offboarded; a completed user is never reused
    private Texture userPlaceholderTexture;
    private Node driftNode;          // The node this user is drifting toward (null when free)
    private float driftStartDist;    // Distance to that node when the drift began
    private float driftMinSpeed, driftMaxSpeed;

    // Outcome assigned by a ValidatorNode (null until validated)
    private String validatedType;
    private int bonusPoints;
    private float extraErrorChance;

    // Score multiplier applied when this user is offboarded (Standard 1.25x, Verified 1.5x)
    private float scoreMultiplier = 1f;

    // Per-user chance (0..1) that this user causes an error at a node, rolled on entry
    private float errorCauseRate = 0.05f;

    public User(String name, Vector2 position) {
        this.name = name;
        if (position != null) {
            this.x = position.x;
            this.y = position.y;
        }
    }

    public String getName() {
        return name;
    }

    public float getX() {
        return x;
    }

    public float getY() {
        return y;
    }

    public void setPosition(float x, float y) {
        this.x = x;
        this.y = y;
    }

    public Node getPreviousNode() {
        return previousNode;
    }

    public void setPreviousNode(Node previousNode) {
        this.previousNode = previousNode;
    }

    public boolean isCompleted() {
        return completed;
    }

    public boolean isPlaced() {
        return placed;
    }

    public Texture getUserPlaceholderTexture() {
        return userPlaceholderTexture;
    }

    public void setUserPlaceholderTexture(Texture userPlaceholderTexture) {
        this.userPlaceholderTexture = userPlaceholderTexture;
    }

    public boolean isDrifting() {
        return driftNode != null;
    }

    public String getValidatedType() {
        return validatedType;
    }

    public int getBonusPoints() {
        return bonusPoints;
    }

    public float getExtraErrorChance() {
        return extraErrorChance;
    }

    public void setValidationOutcome(String validatedType, int bonusPoints, float extraErrorChance) {
        this.validatedType = validatedType;
        this.bonusPoints = bonusPoints;
        this.extraErrorChance = extraErrorChance;

        if ("Quarantined".equals(validatedType)) {
            // Quarantined: high error-cause rate, no point bonus
            this.errorCauseRate = 2.0f;
            this.scoreMultiplier = 1f;
        } else if ("Verified".equals(validatedType)) {
            this.errorCauseRate = 0.05f;
            this.scoreMultiplier = 1.5f;
        } else if ("Standard".equals(validatedType)) {
            this.errorCauseRate = 0.05f;
            this.scoreMultiplier = 1.25f;
        } else {
            this.errorCauseRate = 0.05f;
            this.scoreMultiplier = 1f;
        }
    }

    public float getScoreMultiplier() {
        return scoreMultiplier;
    }

    // Tint: Standard = light blue, Verified = green, Quarantined = red, not yet validated = no tint
    private static final Color TINT_STANDARD = new Color(0.55f, 0.8f, 1f, 1f);
    private static final Color TINT_VERIFIED = new Color(0.35f, 0.9f, 0.4f, 1f);
    private static final Color TINT_QUARANTINED = new Color(1f, 0.25f, 0.25f, 1f);

    public Color getDrawColor() {
        return tintFor(validatedType);
    }

    // Tint for a special-user type label ("Standard", "Verified", "Quarantined"); white for anything else
    public static Color tintFor(String type) {
        if ("Quarantined".equals(type)) return TINT_QUARANTINED;
        if ("Verified".equals(type)) return TINT_VERIFIED;
        if ("Standard".equals(type)) return TINT_STANDARD;
        return Color.WHITE;
    }

    public float getErrorCauseRate() {
        return errorCauseRate;
    }

    public void setErrorCauseRate(float errorCauseRate) {
        this.errorCauseRate = Math.max(0f, errorCauseRate);
    }

    // Starts drifting toward node. Returns false if another node already claimed this user.
    public boolean beginDrift(Node node) {
        if (node == null || driftNode != null || placed || completed) return false;
        driftNode = node;
        driftStartDist = Math.max(1f, (float) Math.hypot(node.getX() - x, node.getY() - y));
        driftMinSpeed = Math.max(DRIFT_MIN_SPEED, driftStartDist * DRIFT_MIN_PER_DIST);
        driftMaxSpeed = Math.max(DRIFT_MAX_SPEED, driftStartDist * DRIFT_MAX_PER_DIST);
        return true;
    }

    public void cancelDrift() {
        driftNode = null;
    }

    // Eases toward the node it is drifting to. Returns true on the frame it arrives.
    public boolean updateDrift(float dt) {
        if (driftNode == null) return false;
        float dx = driftNode.getX() - x, dy = driftNode.getY() - y;
        float dist = (float) Math.hypot(dx, dy);
        if (dist <= DRIFT_ARRIVE_DIST) return true;

        float closeness = Math.max(0f, Math.min(1f, 1f - dist / driftStartDist)); // 0 at start, 1 at the node
        float speed = driftMinSpeed + (driftMaxSpeed - driftMinSpeed) * closeness * closeness;
        float step = speed * dt;
        if (step >= dist) {
            setPosition(driftNode.getX(), driftNode.getY());
            return true;
        }
        setPosition(x + dx / dist * step, y + dy / dist * step);
        return false;
    }

    // Draws the sprite centred on the user's position (only call for users that are free in the world)
    public void draw(SpriteBatch batch) {
        if (userPlaceholderTexture == null) return;
        float w = WORLD_SIZE;
        float h = w * userPlaceholderTexture.getHeight() / userPlaceholderTexture.getWidth();
        batch.setColor(getDrawColor());
        batch.draw(userPlaceholderTexture, x - w / 2f, y - h / 2f, w, h);
        batch.setColor(Color.WHITE);
    }

    // Validates bounds and places user
    public boolean place(int x, int y, Vector2 bound) {
        if (bound != null) {
            final float halfW = bound.x / 2f, halfH = bound.y / 2f;
            if (Math.abs(x) > halfW || Math.abs(y) > halfH) {
                System.out.println("[Place] Error: (" + x + ", " + y + ") is out of bound. Allowed: x from "
                        + -halfW + " to " + halfW + ", y from " + -halfH + " to " + halfH + ".");
                return false;
            }
        }
        setPosition(Game.WORLD_WIDTH / 2f + x, Game.WORLD_HEIGHT / 2f + y);
        this.placed = true;
        onPlaced();
        return true;
    }

    // Subclass hook after placement succeeds
    protected void onPlaced() {
    }

    // Attaches user to onboarding node
    public void onboardAt(float nodeX, float nodeY) {
        setPosition(nodeX, nodeY);
        this.placed = true;
        this.driftNode = null;
    }

    // Puts the user back in the world at (x, y) so an Onboarding node can collect it again
    public void release(float x, float y) {
        setPosition(x, y);
        this.placed = false;
        this.previousNode = null;
        this.driftNode = null;
    }

    // Exits and disposes user
    public void offboard() {
        this.placed = false;
        this.completed = true;
        dispose();
    }

    public void dispose() {
        driftNode = null;
    }
}