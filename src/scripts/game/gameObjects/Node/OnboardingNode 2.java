package scripts.game.gameObjects.Node;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import scripts.game.gameObjects.User;

public class OnboardingNode extends Node {

    public static final float DEFAULT_RANGE = 1250f; // collect radius new Onboarding nodes start with

    private float collectRadius;
    private float collectAccumulator = 0f; // Fractional user progress toward next pull
    private UserProvider userProvider;
    private final List<User> incoming = new ArrayList<>(); // Users drifting in; they hold a place in capacity

    @FunctionalInterface
    public interface UserProvider {
        List<User> getAvailableUsers();
    }

    public OnboardingNode(float x, float y, float userAcceptRate, float processRate,
                          float stability, int userCapacity, float collectRadius) {
        super(x, y, userAcceptRate, processRate, stability, userCapacity);
        this.collectRadius = Math.max(0f, collectRadius);
        setNodeType("Onboarding");
    }

    public OnboardingNode(int x, int y, Vector2 bound, float userAcceptRate, float processRate,
                          float stability, int userCapacity, float collectRadius) {
        super(x, y, bound, userAcceptRate, processRate, stability, userCapacity);
        this.collectRadius = Math.max(0f, collectRadius);
        setNodeType("Onboarding");
        onPlaced();
    }

    public void setUserProvider(UserProvider userProvider) {
        this.userProvider = userProvider;
    }

    public float getCollectRadius() {
        return collectRadius;
    }

    public void setCollectRadius(float collectRadius) {
        this.collectRadius = Math.max(0f, collectRadius);
    }

    private static final Color RANGE_COLOR = new Color(0.3f, 0.9f, 1f, 1f);

    // Shows the collect range as a circle while the node is right-clicked open
    @Override
    protected void drawRangeOverlay(SpriteBatch batch) {
        drawRangeCircle(batch, getX(), getY(), collectRadius, RANGE_COLOR);
    }

    // Resets collection progress on placement
    @Override
    protected void onPlaced() {
        collectAccumulator = 0f;
    }

    // Picks a nearby user at the base rate; it drifts in (slowly, then faster) and is collected on arrival
    @Override
    public void update(float dt) {
        super.update(dt);
        if (userProvider == null) {
            releaseIncoming();
            return;
        }

        float ratePerSec = Math.max(0f, getUserAcceptRate()) * getWorkRate();
        collectAccumulator += ratePerSec * dt;

        while (collectAccumulator >= 1f && getUserCount() + incoming.size() < getUserCapacity()) {
            User candidate = findClosestUserInRadius();
            if (candidate == null) {
                collectAccumulator = Math.min(collectAccumulator, 1f);
                break;
            }
            if (candidate.beginDrift(this)) {
                incoming.add(candidate);
                collectAccumulator -= 1f;
            } else {
                break;
            }
        }

        updateIncoming(dt);
    }

    // Moves drifting users and collects the ones that arrived
    private void updateIncoming(float dt) {
        Iterator<User> it = incoming.iterator();
        while (it.hasNext()) {
            User u = it.next();
            if (u.isCompleted() || u.isPlaced() || !u.isDrifting()) { // reset, removed or taken elsewhere
                it.remove();
                continue;
            }
            if (u.updateDrift(dt)) {
                if (pullUser(u)) {
                    it.remove();
                } else {
                    u.cancelDrift(); // node full after all; the user stays in the world
                    it.remove();
                }
            }
        }
    }

    // Deleted: users that were drifting in are let go
    @Override
    public void onRemovedFromStage() {
        releaseIncoming();
    }

    private void releaseIncoming() {
        for (User u : incoming) u.cancelDrift();
        incoming.clear();
    }

    // Finds closest unplaced user within radius
    private User findClosestUserInRadius() {
        List<User> candidates = userProvider.getAvailableUsers();
        if (candidates == null || candidates.isEmpty()) return null;

        float bestDistSq = collectRadius * collectRadius;
        User bestUser = null;

        for (User u : candidates) {
            if (u == null || !isUserAvailable(u)) continue;
            float dx = u.getX() - getX();
            float dy = u.getY() - getY();
            float distSq = dx * dx + dy * dy;
            if (distSq <= bestDistSq) {
                bestDistSq = distSq;
                bestUser = u;
            }
        }
        return bestUser;
    }

    private boolean isUserAvailable(User user) {
        return !getUsers().contains(user) && !user.isPlaced() && !user.isCompleted() && !user.isDrifting();
    }

    // Moves user into this node
    private boolean pullUser(User user) {
        if (!addUser(user)) return false;
        user.onboardAt(getX(), getY());
        return true;
    }
}