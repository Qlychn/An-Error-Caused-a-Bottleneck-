package scripts.game.gameObjects.Node;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import scripts.game.gameObjects.User;

public class ExtractNode extends Node {

    public static final float DEFAULT_PROCESS_RATE = 0.35f; // Slow processing rate
    public static final float DEFAULT_PROCESS_DURATION = 2.5f; // Seconds to extract from one user
    public static final float DEFAULT_EFFICIENCY_GAIN = 0.15f;
    public static final float MAX_NODE_EFFICIENCY = 2.0f;

    private static final Color EXTRACT_BAR_BG = new Color(0.12f, 0.14f, 0.2f, 0.85f);
    private static final Color EXTRACT_BAR_FILL = new Color(0.25f, 0.95f, 0.75f, 1f);

    private final float processDuration;
    private final float efficiencyGainPerBlock;
    private final Map<User, Float> userExtractProgress = new HashMap<>();
    private final Set<User> extractedUsers = Collections.newSetFromMap(new WeakHashMap<>());

    private int extractedCount = 0;
    private int dataBlocksCreated = 0;
    private Consumer<User> onUserExtracted;
    private Runnable onDataBlockSpawned;

    public ExtractNode(float x, float y, float processRate, float maxThroughput, float stability, int userCapacity) {
        this(x, y, processRate, maxThroughput, stability, userCapacity,
                DEFAULT_PROCESS_DURATION, DEFAULT_EFFICIENCY_GAIN);
    }

    public ExtractNode(float x, float y, float processRate, float maxThroughput, float stability, int userCapacity,
                       float processDuration, float efficiencyGainPerBlock) {
        super(x, y, processRate, maxThroughput, stability, userCapacity);
        this.processDuration = Math.max(0.2f, processDuration);
        this.efficiencyGainPerBlock = Math.max(0.01f, efficiencyGainPerBlock);
        setNodeType("ExtractNode");
    }

    public ExtractNode(int x, int y, Vector2 bound, float processRate, float maxThroughput, float stability, int userCapacity) {
        super(x, y, bound, processRate, maxThroughput, stability, userCapacity);
        this.processDuration = DEFAULT_PROCESS_DURATION;
        this.efficiencyGainPerBlock = DEFAULT_EFFICIENCY_GAIN;
        setNodeType("ExtractNode");
    }

    public void setOnUserExtracted(Consumer<User> onUserExtracted) {
        this.onUserExtracted = onUserExtracted;
    }

    public void setOnDataBlockSpawned(Runnable onDataBlockSpawned) {
        this.onDataBlockSpawned = onDataBlockSpawned;
    }

    public int getExtractedCount() {
        return extractedCount;
    }

    public int getDataBlocksCreated() {
        return dataBlocksCreated;
    }

    public float getEfficiencyGainPerBlock() {
        return efficiencyGainPerBlock;
    }

    public boolean wasUserExtracted(User user) {
        return user != null && extractedUsers.contains(user);
    }

    public boolean isUserReadyToSend(User user) {
        return user != null && extractedUsers.contains(user);
    }

    public float getExtractionProgress(User user) {
        if (user == null) return 0f;
        return Math.min(1f, userExtractProgress.getOrDefault(user, 0f) / processDuration);
    }

    @Override
    public boolean addUser(User user) {
        boolean added = super.addUser(user);
        if (added && user != null) {
            userExtractProgress.putIfAbsent(user, 0f);
        }
        return added;
    }

    @Override
    public boolean removeUser(User user) {
        boolean removed = super.removeUser(user);
        if (removed && user != null) {
            userExtractProgress.remove(user);
        }
        return removed;
    }

    @Override
    public boolean canSendTo(Node target) {
        if (!super.canSendTo(target)) return false;
        for (User u : getUsers()) {
            if (u != null && extractedUsers.contains(u)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void update(float dt) {
        super.update(dt);

        userExtractProgress.keySet().removeIf(user -> !getUsers().contains(user));

        float rateScale = Math.max(0.05f, getWorkRate());
        for (User u : new ArrayList<>(getUsers())) {
            if (u == null || extractedUsers.contains(u)) continue;
            float next = userExtractProgress.getOrDefault(u, 0f) + dt * rateScale;
            userExtractProgress.put(u, next);
            if (next >= processDuration) {
                completeExtractionFor(u);
            }
        }
    }

    private void completeExtractionFor(User u) {
        userExtractProgress.remove(u);
        extractedUsers.add(u);
        extractedCount++;
        dataBlocksCreated++;
        if (onUserExtracted != null) {
            onUserExtracted.accept(u);
        }
        if (onDataBlockSpawned != null) {
            onDataBlockSpawned.run();
        }
    }

    @Override
    protected void drawOverlayExtras(SpriteBatch batch) {
        super.drawOverlayExtras(batch);
        float w = getSize() * 0.8f;
        float h = getSize() * 0.05f;
        float x = getX() - w / 2f;
        float textH = getSize() * 0.05f;
        float gap = getSize() * 0.055f;

        // Place blocks label and bar neatly below the top Efficiency line
        float effY = getEfficiencyTopY();
        float blocksY = effY - gap - textH * 0.5f;
        float barY = blocksY - gap - h;

        float avgProg = 0f;
        int count = 0;
        for (User u : getUsers()) {
            if (u != null && !extractedUsers.contains(u)) {
                avgProg += getExtractionProgress(u);
                count++;
            }
        }
        if (count > 0) avgProg /= count;

        drawOverlayText(batch, "Blocks: " + dataBlocksCreated + " (-pts/user)",
                getX(), blocksY, textH, EXTRACT_BAR_FILL);
        drawOverlayRect(batch, x, barY, w, h, EXTRACT_BAR_BG);
        drawOverlayRect(batch, x, barY, w * Math.max(0f, Math.min(1f, avgProg)), h, EXTRACT_BAR_FILL);
    }
}