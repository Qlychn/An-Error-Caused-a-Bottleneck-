package scripts.game.gameObjects.Node;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import scripts.game.gameObjects.User;

public class ValidatorNode extends Node {

    public enum ValidatedUserType {
        STANDARD(
                "Standard",
                new Color(0.25f, 0.9f, 0.55f, 1f),
                8f,     // Small patience increase
                0f,     // No extra patience loss/sec
                0,      // Base score
                0f      // No extra error proc chance
        ),
        VERIFIED(
                "Verified",
                new Color(0.3f, 0.75f, 1f, 1f),
                0f,     // No patience gain
                0.25f,  // Slightly faster patience loss per second
                500,    // Extra score reward
                0f      // No extra error proc chance
        ),
        QUARANTINED(
                "Quarantined",
                new Color(1f, 0.45f, 0.35f, 1f),
                0f,     // No patience gain
                0f,     // No extra patience loss/sec
                0,      // No extra score reward
                0.20f   // Higher error proc chance
        );

        public final String label;
        public final Color badgeColor;
        public final float patienceGain;
        public final float extraPatienceLossPerSec;
        public final int bonusPoints;
        public final float extraErrorChance;

        ValidatedUserType(String label, Color badgeColor, float patienceGain,
                          float extraPatienceLossPerSec, int bonusPoints, float extraErrorChance) {
            this.label = label;
            this.badgeColor = badgeColor;
            this.patienceGain = patienceGain;
            this.extraPatienceLossPerSec = extraPatienceLossPerSec;
            this.bonusPoints = bonusPoints;
            this.extraErrorChance = extraErrorChance;
        }
    }

    public static final float DEFAULT_VALIDATE_DURATION = 1.25f;
    private static final Color BAR_BG = new Color(0.12f, 0.14f, 0.2f, 0.85f);

    private final float validateDuration;
    private final Map<User, Float> validationProgress = new HashMap<>();
    private final Map<User, ValidatedUserType> assignedTypes = new WeakHashMap<>();
    private final Set<User> validatedUsers = Collections.newSetFromMap(new WeakHashMap<>());

    private ValidatedUserType lastOutputType = null;
    private int validatedCount = 0;
    private int accumulatedBonusPoints = 0;
    private BiConsumer<User, ValidatedUserType> onUserValidated;

    public ValidatorNode(float x, float y, float userAcceptRate, float processRate, float stability, int userCapacity) {
        this(x, y, userAcceptRate, processRate, stability, userCapacity, DEFAULT_VALIDATE_DURATION);
    }

    public ValidatorNode(float x, float y, float userAcceptRate, float processRate, float stability, int userCapacity,
                         float validateDuration) {
        super(x, y, userAcceptRate, processRate, stability, userCapacity);
        this.validateDuration = Math.max(0.15f, validateDuration);
        setNodeType("Validator");
    }

    public ValidatorNode(int x, int y, Vector2 bound, float userAcceptRate, float processRate, float stability, int userCapacity) {
        super(x, y, bound, userAcceptRate, processRate, stability, userCapacity);
        this.validateDuration = DEFAULT_VALIDATE_DURATION;
        setNodeType("Validator");
    }

    public void setOnUserValidated(BiConsumer<User, ValidatedUserType> onUserValidated) {
        this.onUserValidated = onUserValidated;
    }

    public int getValidatedCount() {
        return validatedCount;
    }

    public int getAccumulatedBonusPoints() {
        return accumulatedBonusPoints;
    }

    public ValidatedUserType getLastOutputType() {
        return lastOutputType;
    }

    public ValidatedUserType getUserTypeAssigned(User user) {
        return user == null ? null : assignedTypes.get(user);
    }

    public float getExtraPatienceLossPerSec(User user) {
        ValidatedUserType type = getUserTypeAssigned(user);
        return type != null ? type.extraPatienceLossPerSec : 0f;
    }

    public float getExtraErrorChance(User user) {
        ValidatedUserType type = getUserTypeAssigned(user);
        return type != null ? type.extraErrorChance : 0f;
    }

    public boolean isUserReadyToSend(User user) {
        return user != null && validatedUsers.contains(user);
    }

    public float getValidationProgress(User user) {
        if (user == null) return 0f;
        if (validatedUsers.contains(user)) return 1f;
        return Math.min(1f, validationProgress.getOrDefault(user, 0f) / validateDuration);
    }

    @Override
    public boolean addUser(User user) {
        boolean added = super.addUser(user);
        if (added && user != null) {
            validatedUsers.remove(user);
            assignedTypes.remove(user);
            validationProgress.putIfAbsent(user, 0f);
        }
        return added;
    }

    @Override
    public boolean removeUser(User user) {
        boolean removed = super.removeUser(user);
        if (removed && user != null) {
            validationProgress.remove(user);
        }
        return removed;
    }

    @Override
    public boolean canSendTo(Node target) {
        if (!super.canSendTo(target)) return false;
        for (User u : getUsers()) {
            if (u != null && validatedUsers.contains(u)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void update(float dt) {
        super.update(dt);

        validationProgress.keySet().removeIf(user -> !getUsers().contains(user));

        float rateScale = Math.max(0.05f, getWorkRate());
        for (User u : new ArrayList<>(getUsers())) {
            if (u == null || validatedUsers.contains(u)) continue;
            float next = validationProgress.getOrDefault(u, 0f) + dt * rateScale;
            validationProgress.put(u, next);
            if (next >= validateDuration) {
                completeValidationFor(u);
            }
        }
    }

    private void completeValidationFor(User u) {
        validationProgress.remove(u);
        ValidatedUserType[] types = ValidatedUserType.values();
        ValidatedUserType chosen = types[MathUtils.random(types.length - 1)];

        assignedTypes.put(u, chosen);
        validatedUsers.add(u);
        lastOutputType = chosen;
        validatedCount++;
        accumulatedBonusPoints += chosen.bonusPoints;

        applyOutcomeToUser(u, chosen);

        if (onUserValidated != null) {
            onUserValidated.accept(u, chosen);
        }
    }

    private void applyOutcomeToUser(User u, ValidatedUserType chosen) {
        if (u == null || chosen == null) return;
        // Standard: small patience gain (no backing field yet, so just no penalty).
        // Verified: awards bonus points and a slightly faster patience drain.
        // Quarantined: applies an extra error proc chance.
        u.setValidationOutcome(chosen.label, chosen.bonusPoints, chosen.extraErrorChance);
    }

    @Override
    protected void drawOverlayExtras(SpriteBatch batch) {
        super.drawOverlayExtras(batch);
        float w = getSize() * 0.8f;
        float h = getSize() * 0.05f;
        float x = getX() - w / 2f;
        float textH = getSize() * 0.05f;
        float gap = getSize() * 0.055f;

        float effY = getEfficiencyTopY();
        float statusY = effY - gap - textH * 0.5f;
        float barY = statusY - gap - h;

        float avgProg = 0f;
        int count = 0;
        for (User u : getUsers()) {
            if (u != null && !validatedUsers.contains(u)) {
                avgProg += getValidationProgress(u);
                count++;
            }
        }
        if (count > 0) avgProg /= count;

        String typeText = lastOutputType != null ? lastOutputType.label : "None";
        Color typeColor = lastOutputType != null ? lastOutputType.badgeColor : Color.LIGHT_GRAY;

        drawOverlayText(batch, "Last: " + typeText + " (" + validatedCount + ")",
                getX(), statusY, textH, typeColor);
        drawOverlayRect(batch, x, barY, w, h, BAR_BG);
        drawOverlayRect(batch, x, barY, w * Math.max(0f, Math.min(1f, avgProg)), h, typeColor);
    }
}