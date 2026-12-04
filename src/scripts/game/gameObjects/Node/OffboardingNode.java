package scripts.game.gameObjects.Node;

import com.badlogic.gdx.math.Vector2;
import java.util.ArrayList;
import java.util.List;
import scripts.game.gameObjects.User;

public class OffboardingNode extends Node {

    private float offboardAccumulator = 0f; // Fractional progress toward next exit
    private int completedUsersCount = 0;
    private float completedScoreSum = 0f; // Sum of score multipliers of completed users
    private int completedVerifiedCount = 0; // Completed users worth more than usual (Verified)

    public OffboardingNode(float x, float y, float userAcceptRate, float processRate,
                           float stability, int userCapacity) {
        super(x, y, userAcceptRate, processRate, stability, userCapacity);
        setNodeType("Offboarding");
    }

    public OffboardingNode(int x, int y, Vector2 bound, float userAcceptRate, float processRate,
                           float stability, int userCapacity) {
        super(x, y, bound, userAcceptRate, processRate, stability, userCapacity);
        setNodeType("Offboarding");
    }

    public int getCompletedUsersCount() {
        return completedUsersCount;
    }

    public float getCompletedScoreSum() {
        return completedScoreSum;
    }

    public int getCompletedVerifiedCount() {
        return completedVerifiedCount;
    }

    // Resets offboarding progress on placement
    @Override
    protected void onPlaced() {
        offboardAccumulator = 0f;
        completedUsersCount = 0;
        completedScoreSum = 0f;
        completedVerifiedCount = 0;
    }

    // Removes and disposes users at processRate
    @Override
    public void update(float dt) {
        super.update(dt);
        float ratePerSec = Math.max(0f, getProcessRate()) * getWorkRate();
        offboardAccumulator += ratePerSec * dt;

        List<User> currentUsers = new ArrayList<>(getUsers());
        int idx = 0;

        while (offboardAccumulator >= 1f && idx < currentUsers.size()) {
            User u = currentUsers.get(idx++);
            if (u != null && removeUser(u)) {
                u.offboard();
                completedUsersCount++;
                completedScoreSum += u.getScoreMultiplier();
                if (u.getScoreMultiplier() > 1f) completedVerifiedCount++;
                offboardAccumulator -= 1f;
            }
        }
    }
}