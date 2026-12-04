package scripts.game.gameObjects.Node;

import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;

import static scripts.game.gameObjects.Node.NodeSupport.*;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import scripts.game.Game;
import scripts.game.AudioManager;
import scripts.game.GameSettings;
import scripts.game.gameObjects.Question;
import scripts.game.gameObjects.User;

import java.util.function.Consumer;
import java.util.function.IntConsumer;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.math.MathUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public abstract class Node {

    private static Sound placedSound;
    private static Sound breakSound;
    private static Sound fixedSound;

    public static void setSounds(Sound placed, Sound broken, Sound fixed) {
        placedSound = placed;
        breakSound = broken;
        fixedSound = fixed;
    }

    private static final float DEFAULT_SIZE = 300f;
    private static final int DEFAULT_CONNECTION_SLOTS = 4;

    private float x;
    private float y;
    private String nodeType;
    private float userAcceptRate;
    private float processRate;
    private float stability;
    private float size = DEFAULT_SIZE;
    private Node[] connections = new Node[DEFAULT_CONNECTION_SLOTS];
    private int userCapacity;
    private Texture texture;

    private boolean broken = false;
    // Expanding red attention circle shown when an error occurs (radius grows, alpha fades)
    private float errorFlashTimer = 0f;
    private final Set<Node> blockedNodes = new HashSet<>(); // Targets blocked from receiving traffic

    protected Node(float x, float y, float userAcceptRate, float processRate,
                   float stability, int userCapacity) {
        this.x = x;
        this.y = y;
        this.nodeType = getClass().getSimpleName();
        this.userAcceptRate = userAcceptRate;
        this.processRate = processRate;
        this.stability = stability;
        this.userCapacity = userCapacity;
    }

    protected Node(int x, int y, Vector2 bound, float userAcceptRate, float processRate,
                   float stability, int userCapacity) {
        this(Game.WORLD_WIDTH / 2f, Game.WORLD_HEIGHT / 2f, userAcceptRate, processRate, stability, userCapacity);
        place(x, y, bound);
    }

    private static final float ERROR_POP_TIME = 0.35f;

    private final List<User> users = new ArrayList<>();
    private boolean buttonsOpen = false;
    private float errorTimer = 0f; // Panel pop-in animation timer

    // An error has occurred: the warning button is active and a question is waiting to be answered.
    private boolean errorPending = false;
    private Question pendingQuestion = null;

    private static Texture pixel;
    private static BitmapFont uiFont;

    // Adds user if under capacity
    public boolean addUser(User user) {
        if (user == null) return false;
        if (users.size() >= userCapacity) {
            System.out.println("[Node] " + nodeType + " is full (" + users.size() + "/" + userCapacity + ").");
            return false;
        }
        users.add(user);
        return true;
    }

    public boolean removeUser(User user) { return users.remove(user); }
    public int getUserCount() { return users.size(); }
    public List<User> getUsers() { return Collections.unmodifiableList(users); }

    // Advances panel pop-in timer and the reposition cooldown
    public void update(float dt) {
        if (buttonsOpen) errorTimer += dt;
        else errorTimer = 0f;
        if (moveCooldown > 0f) moveCooldown = Math.max(0f, moveCooldown - dt);
        if (errorFlashTimer > 0f) errorFlashTimer = Math.max(0f, errorFlashTimer - dt);
    }

    // ---- Reposition cooldown (hold left click to move a node, then wait before moving it again) ----
    public static final float MOVE_COOLDOWN = 60f; // seconds
    private float moveCooldown = 0f;

    public boolean isMoveReady() { return moveCooldown <= 0f; }
    public float getMoveCooldown() { return moveCooldown; }
    public void startMoveCooldown() { moveCooldown = getMoveCooldownDuration(); }

    // Length of the reposition cooldown. Subclasses override this to be faster or slower (the Tower does).
    public float getMoveCooldownDuration() { return MOVE_COOLDOWN; }

    // Hook for subclasses: called when the stage deletes this node
    public void onRemovedFromStage() {
    }

    public boolean areButtonsOpen() { return buttonsOpen; }

    // True while a question popup is open (clicks on nodes and connections are ignored)
    public static boolean isQuestionOpen() { return questionActive; }

    // Forgets a neighbour (used when a connection is removed)
    public void removeConnection(Node other) {
        for (int i = 0; i < connections.length; i++) {
            if (connections[i] == other) connections[i] = null;
        }
    }

    // Registers a neighbour (used to pass break/fixed notices). Grows the slot list when it is full.
    public void addConnection(Node other) {
        if (other == null || other == this) return;
        for (Node c : connections) if (c == other) return;
        for (int i = 0; i < connections.length; i++) {
            if (connections[i] == null) { connections[i] = other; return; }
        }
        connections = java.util.Arrays.copyOf(connections, connections.length + 1);
        connections[connections.length - 1] = other;
    }

    // ---- Right-click overlay: users (left), efficiency % (top), warning button (right) ----

    private static final String WARNING_BUTTON_NAME = "WarningButton";
    private static Skin warningSkin;
    private static Drawable warningDrawable;
    private static boolean warningLookedUp = false;

    // The skin loaded from WarningButton.json
    public static void setWarningSkin(Skin skin) {
        warningSkin = skin;
        warningDrawable = null;
        warningLookedUp = false;
    }

    private static Drawable getWarningDrawable() {
        if (warningLookedUp) return warningDrawable;
        warningLookedUp = true;
        Skin sk = warningSkin;
        if (sk == null) return null;
        try {
            for (String name : new String[]{WARNING_BUTTON_NAME, "default"}) {
                if (sk.has(name, ImageButton.ImageButtonStyle.class)) {
                    Drawable up = sk.get(name, ImageButton.ImageButtonStyle.class).up;
                    if (up != null) return warningDrawable = up;
                }
            }
            if (sk.has(WARNING_BUTTON_NAME, Drawable.class)) return warningDrawable = sk.getDrawable(WARNING_BUTTON_NAME);
            com.badlogic.gdx.utils.ObjectMap<String, ImageButton.ImageButtonStyle> styles = sk.getAll(ImageButton.ImageButtonStyle.class);
            if (styles != null) {
                for (ImageButton.ImageButtonStyle st : styles.values()) {
                    if (st.up != null) return warningDrawable = st.up;
                }
            }
            if (sk.getAtlas() != null && sk.getAtlas().getRegions().size > 0) {
                return warningDrawable = sk.getDrawable(sk.getAtlas().getRegions().first().name);
            }
        } catch (RuntimeException e) {
            System.out.println("[Node] Couldn't read the warning image from WarningButton.json: " + e.getMessage());
        }
        System.out.println("[Node] No usable image found in WarningButton.json - drawing a plain red button.");
        return null;
    }

    private float warningSize() { return size * 0.28f; }
    private float warningLeft() { return x + size / 2f + size * 0.08f; }
    private float warningBottom() { return y - warningSize() / 2f; }

    private boolean inWarningButton(float worldX, float worldY) {
        float w = warningSize();
        return worldX >= warningLeft() && worldX <= warningLeft() + w
                && worldY >= warningBottom() && worldY <= warningBottom() + w;
    }

    // Toggles the overlay on right-click on the node (a right-click anywhere else closes it)
    public boolean rightClickAt(float worldX, float worldY) {
        if (questionActive) return false;
        boolean onNode = Math.abs(worldX - x) <= size / 2f && Math.abs(worldY - y) <= size / 2f;
        buttonsOpen = onNode && !buttonsOpen;
        errorTimer = 0f;
        return onNode;
    }

    // Left-click: the warning button (only active during an error) opens the pending question.
    // Returns true if the click was used.
    public boolean clickAt(float worldX, float worldY, OrthographicCamera cam) {
        if (!buttonsOpen || questionActive) return false;
        if (onOverlayClick(worldX, worldY)) return true;
        if (!errorPending || !inWarningButton(worldX, worldY)) return false;
        buttonsOpen = false;
        errorPending = false; // the error is now being handled by the question popup
        final Question q = pendingQuestion;
        pendingQuestion = null;
        startQuestion(cam, q, solved -> {
            if (solved && broken) { setBroken(false); broadcastFixed(connections, this); }
        });
        return true;
    }

    // Releases shared UI texture and font
    public static void disposeUi() {
        if (pixel != null) { pixel.dispose(); pixel = null; }
        if (uiFont != null) { uiFont.dispose(); uiFont = null; }
        setWarningSkin(null);
        projectFont = null;
    }

    // Lazily creates shared UI resources
    private static void ensureUiResources() {
        if (pixel == null) {
            Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            pm.setColor(Color.WHITE);
            pm.fill();
            pixel = new Texture(pm);
            pm.dispose();
        }
        if (uiFont == null) uiFont = new BitmapFont();
    }

    private static BitmapFont projectFont;

    public static void setFont(BitmapFont font) {
        projectFont = font;
    }

    private static void drawCentered(SpriteBatch batch, String text, float cx, float cy, float textH, Color c) {
        BitmapFont f = projectFont != null ? projectFont : uiFont;
        float oldScaleX = f.getData().scaleX, oldScaleY = f.getData().scaleY;
        Color oldColor = new Color(f.getColor());

        f.getData().setScale(1f);
        f.getData().setScale(textH / f.getCapHeight());
        f.setColor(c);
        com.badlogic.gdx.graphics.g2d.GlyphLayout gl = new com.badlogic.gdx.graphics.g2d.GlyphLayout(f, text);
        f.draw(batch, gl, cx - gl.width / 2f, cy + gl.height / 2f);

        f.getData().setScale(oldScaleX, oldScaleY);
        f.setColor(oldColor);
    }

    private static void rect(SpriteBatch batch, float rx, float ry, float rw, float rh, Color c) {
        batch.setColor(c);
        batch.draw(pixel, rx, ry, rw, rh);
    }

    private void drawUsersLeft(SpriteBatch batch) {
        final int rows = 5;
        float cell = size * 0.2f, gap = size * 0.05f, border = cell * 0.12f;
        float left = x - size / 2f - gap * 2f;
        float top = y + size / 2f;
        for (int i = 0; i < users.size(); i++) {
            int col = i / rows, row = i % rows;
            float ux = left - (col + 1) * cell - col * gap;
            float uy = top - (row + 1) * cell - row * gap;
            Texture t = users.get(i).getUserPlaceholderTexture();
            if (t != null) {
                batch.setColor(users.get(i).getDrawColor());
                batch.draw(t, ux, uy, cell, cell);
                batch.setColor(Color.WHITE);
            } else {
                rect(batch, ux, uy, cell, cell, new Color(0.3f, 0f, 0.8f, 1f));
                rect(batch, ux + border, uy + border, cell - 2f * border, cell - 2f * border, Color.GOLD);
            }
        }
    }

    public String getEfficiencyPercentText() {
        int pct = Math.round(Math.max(0f, getEfficiency()) * 100f);
        return "Efficiency: " + pct + "%";
    }

    // Top-most overlay line above every node; subclasses should stack extras below this
    protected float getEfficiencyTopY() {
        return y + size / 2f + size * 0.14f;
    }

    private void drawEfficiencyTop(SpriteBatch batch) {
        drawCentered(batch, getEfficiencyPercentText(), x, getEfficiencyTopY(), size * 0.055f,
                broken ? new Color(1f, 0.4f, 0.4f, 1f) : Color.CYAN);
    }

    private void drawWarningButton(SpriteBatch batch) {
        if (!errorPending) return; // the warning button is only shown while an error is waiting
        float w = warningSize();
        Drawable d = getWarningDrawable();
        batch.setColor(Color.WHITE);
        if (d != null) {
            d.draw(batch, warningLeft(), warningBottom(), w, w);
        } else {
            rect(batch, warningLeft(), warningBottom(), w, w, new Color(0.85f, 0.15f, 0.15f, 1f));
        }
    }

    protected void drawOverlayExtras(SpriteBatch batch) {
    }

    protected boolean onOverlayClick(float worldX, float worldY) {
        return false;
    }

    protected static void drawOverlayRect(SpriteBatch batch, float rx, float ry, float rw, float rh, Color c) {
        ensureUiResources();
        rect(batch, rx, ry, rw, rh, c);
    }

    protected static void drawOverlayText(SpriteBatch batch, String text, float cx, float cy, float textH, Color c) {
        ensureUiResources();
        drawCentered(batch, text, cx, cy, textH, c);
    }

    /** Public wrapper so non-Node UI (e.g. the connection menu) can draw centered overlay text. */
    public static void drawUiText(SpriteBatch batch, String text, float cx, float cy, float textH, Color c) {
        drawOverlayText(batch, text, cx, cy, textH, c);
    }

    protected void drawRangeOverlay(SpriteBatch batch) {
    }

    protected static void drawRangeCircle(SpriteBatch batch, float cx, float cy, float radius, Color c) {
        if (radius <= 0f) return;
        ensureUiResources();

        final int strips = 64;
        batch.setColor(c.r, c.g, c.b, 0.10f);
        float stripH = radius * 2f / strips;
        for (int i = 0; i < strips; i++) {
            float dy = -radius + (i + 0.5f) * stripH;
            float halfW = (float) Math.sqrt(Math.max(0f, radius * radius - dy * dy));
            batch.draw(pixel, cx - halfW, cy + dy - stripH / 2f, halfW * 2f, stripH);
        }

        final int segments = 120;
        float thickness = Math.max(6f, radius * 0.02f);
        float seg = (float) (2.0 * Math.PI * radius / segments) + thickness;
        batch.setColor(c.r, c.g, c.b, 0.9f);
        for (int i = 0; i < segments; i++) {
            float a = (i + 0.5f) * MathUtils.PI2 / segments;
            float px = cx + MathUtils.cos(a) * radius, py = cy + MathUtils.sin(a) * radius;
            batch.draw(pixel, px - seg / 2f, py - thickness / 2f, seg / 2f, thickness / 2f, seg, thickness,
                    1f, 1f, a * MathUtils.radiansToDegrees + 90f, 0, 0, 1, 1, false, false);
        }
    }

    // Subclasses can override this to scale their drawn sprite relative to `size`
    protected float getDrawScale() {
        return 1f;
    }

    public float getEffectiveDrawScale() {
        return Math.max(0.1f, getDrawScale());
    }

    // Computes exact (width, height) from `base` while preserving texture width:height ratio
    public static float[] computeAspectDimensions(Texture tex, float base) {
        if (tex == null) return new float[]{base, base};
        float tw = tex.getWidth();
        float th = tex.getHeight();
        if (tw <= 0f || th <= 0f) return new float[]{base, base};
        float aspect = tw / th;
        if (aspect < 1f) {
            return new float[]{base, base / aspect};
        } else if (aspect > 1f) {
            return new float[]{base * aspect, base};
        }
        return new float[]{base, base};
    }

    // Draws the node sprite keeping its true width/height aspect ratio
    public void draw(SpriteBatch batch) {
        float previous = batch.getPackedColor();
        ensureUiResources();
        if (buttonsOpen && !questionActive) drawRangeOverlay(batch);
        if (texture != null) {
            // Tint toward red as efficiency drops; fully red at 50% efficiency (stays max red below).
            float redFactor = MathUtils.clamp((1f - efficiency) * 2f, 0f, 1f);
            batch.setColor(1f, 1f - redFactor, 1f - redFactor, 1f);
            float base = size * getEffectiveDrawScale();
            float[] wh = computeAspectDimensions(texture, base);
            batch.draw(texture, x - wh[0] / 2f, y - wh[1] / 2f, wh[0], wh[1]);
        }
        // Expanding red attention circle (square rings) when an error occurs
        if (errorFlashTimer > 0f) {
            float t = 1f - errorFlashTimer / 1.6f; // 0 -> 1 over the flash duration
            float radius = size * 1.8f * t;
            float alpha = 1f - t;
            int rings = 3;
            for (int i = 0; i < rings; i++) {
                float r = radius * (0.55f + 0.15f * i);
                float th = size * 0.06f * (1f - t * 0.5f);
                Color c = new Color(1f, 0.15f, 0.15f, alpha * 0.85f);
                rect(batch, x - r, y - r, r * 2f, th, c);          // top
                rect(batch, x - r, y + r - th, r * 2f, th, c);     // bottom
                rect(batch, x - r, y - r, th, r * 2f, c);          // left
                rect(batch, x + r - th, y - r, th, r * 2f, c);     // right
            }
        }
        if (buttonsOpen && !questionActive) {
            drawUsersLeft(batch);
            drawEfficiencyTop(batch);
            drawWarningButton(batch);
            drawOverlayExtras(batch);
            if (moveCooldown > 0f) {
                drawCentered(batch, "Move ready in " + (int) Math.ceil(moveCooldown) + "s", x,
                        y - size / 2f - size * 0.14f, size * 0.06f, Color.LIGHT_GRAY);
            }
        }
        batch.setPackedColor(previous);
    }

    public void simulateError(float errorRate, float stability) {
        if (broken || errorPending) return;
        float chance = MathUtils.clamp(errorRate * (1f - stability), 0f, 1f);
        if (MathUtils.random() < chance) {
            // Pick the question that represents this error; its acceptRateChange is the efficiency hit.
            Question q = Question.pickRandom(QUESTIONS_DIR);
            if (q == null) {
                System.out.println("[Question] No valid questions in " + QUESTIONS_DIR + " - error skipped.");
                return;
            }
            // Efficiency is lost at the START of an error (not when the question popup opens).
            if (q.hasAcceptRateChange) {
                setEfficiency(efficiency + qErrorChange(q));
            }
            pendingQuestion = q;
            errorPending = true;
            errorTimer = 0f;
            errorFlashTimer = 1.6f; // expanding red attention circle duration
            setBroken(true);
            soundBreak();
            broadcastBreak(connections, nodeType, this);
        }
    }

    public int processUser(float processRate, float userAcceptRate, int userCapacity) {
        int handled = Math.round(processRate * userAcceptRate);
        return Math.max(0, Math.min(handled, userCapacity));
    }

    public void soundBreak() {
        AudioManager.playSfx("error_start");
    }

    public void soundFixed() {
        AudioManager.playSfx("error_solved");
    }

    public void soundPlaced() {
        // No placed sound file; intentionally silent.
    }

    public void broadcastBreak(Node[] connections, String nodeType, Node node) {
        for (Node neighbour : connections) {
            if (neighbour != null && neighbour != node) {
                neighbour.recieveBreak(node, neighbour.connections);
            }
        }
    }

    public void recieveBreak(Node node, Node[] connections) {
        if (node == null || node == this) return;
        // A neighbour with an error only runs slower, so keep sending to it (it used to be blocked until fixed)
    }

    public void broadcastFixed(Node[] connections, Node node) {
        for (Node neighbour : connections) {
            if (neighbour != null && neighbour != node) neighbour.recieveFixed(node);
        }
    }

    public void recieveFixed(Node node) {
        if (node == null || node == this) return;
        blockedNodes.remove(node);
    }

    public void stopSending(Node node) {
        blockedNodes.add(node);
    }

    public boolean canSendTo(Node node) {
        return node != null && !blockedNodes.contains(node);
    }

    public void setConnection(int slot, Node node) {
        if (slot < 0 || slot >= connections.length) {
            System.out.println("[Node] " + nodeType + " has no connection slot " + slot + " (it has " + connections.length + ").");
            return;
        }
        connections[slot] = node;
    }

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
        soundPlaced();
        onPlaced();
        return true;
    }

    protected void onPlaced() {
    }

    private static final String QUESTIONS_DIR = "src/scripts/builders/questions";
    private static final String QUESTION_BOX_PATH = "src/assets/questionBox.png";
    private static final float QUESTION_ZOOM = 1f;
    private static final float QUESTION_BOX_W = 1180f;
    private static final float QUESTION_BOX_H = 760f;
    private static final float QUESTION_BOX_MARGIN = 40f;
    private static final float QUESTION_CLOSE_DELAY = 1.5f;
    private static boolean questionActive = false;

    private float efficiency = 1f;
    public float getEfficiency() { return efficiency; }

    // A node with an error keeps working, just slower
    public static final float BROKEN_WORK_FACTOR = 0.5f;

    // How fast this node's abilities run: its efficiency (higher = faster), halved while it has an error.
    // Every node multiplies its work speed by this.
    public float getWorkRate() {
        return Math.max(0f, efficiency) * (broken ? BROKEN_WORK_FACTOR : 1f);
    }
    public void setEfficiency(float efficiency) { this.efficiency = qClampEfficiency(efficiency); }

    public void startQuestion(OrthographicCamera cam) {
        startQuestion(cam, null);
    }

    public void startQuestion(final OrthographicCamera cam, final Consumer<Boolean> onFinished) {
        startQuestion(cam, Question.pickRandom(QUESTIONS_DIR), onFinished);
    }

    /**
     * Opens the question popup for a pre-picked question. Efficiency is NOT changed here:
     * the error's efficiency hit was already applied when the error occurred (simulateError).
     */
    public void startQuestion(final OrthographicCamera cam, final Question q, final Consumer<Boolean> onFinished) {
        if (questionActive || cam == null || q == null || Game.inGameUIStage == null || Game.multiplexer == null) return;
        questionActive = true;

        final Stage stage = Game.inGameUIStage;
        final float stageW = stage.getWidth(), stageH = stage.getHeight();
        final float s = Math.min(1f, Math.min(stageW * 0.62f / QUESTION_BOX_W, stageH * 0.9f / QUESTION_BOX_H));
        final float W = QUESTION_BOX_W * s, H = QUESTION_BOX_H * s;
        final float boxX = stageW - W - QUESTION_BOX_MARGIN, boxY = (stageH - H) / 2f;
        final float nodeScreenFrac = (boxX / 2f) / stageW;

        final Texture pixelTex = makePixel();
        final TextureRegionDrawable pixel = new TextureRegionDrawable(new TextureRegion(pixelTex));
        final BitmapFont font = new BitmapFont();
        font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        final Texture boxTex = Gdx.files.internal(QUESTION_BOX_PATH).exists() ? new Texture(QUESTION_BOX_PATH) : null;

        final Group box = new Group();
        box.setSize(W, H);
        box.setPosition(stageW + 20f, boxY);
        box.getColor().a = 0f;
        box.setTouchable(Touchable.disabled);
        if (boxTex != null) {
            Image bg = new Image(new TextureRegionDrawable(new TextureRegion(boxTex)));
            bg.setSize(W, H);
            box.addActor(bg);
        } else {
            System.out.println("[Question] " + QUESTION_BOX_PATH + " not found - drawing a plain box instead.");
            box.addActor(qRect(pixel, 0, 0, W, H, Color.BLACK));
            box.addActor(qRect(pixel, 6f * s, 6f * s, W - 12f * s, H - 12f * s, Color.WHITE));
        }

        float headerTop = H * 0.955f;
        if (q.hasAcceptRateChange) {
            Label rate = qLabel(font, "User accept rate " + qPercent(qErrorChange(q)), 1.9f * s, Color.BLACK);
            qFit(rate, font, rate.getText().toString(), 1.9f * s, 0.44f * W);
            rate.setPosition(0.04f * W, headerTop - rate.getHeight());
            box.addActor(rate);
            headerTop -= rate.getHeight() + 6f * s;
        }
        Label problem = qLabel(font, q.problem, 1.9f * s, Color.BLACK);
        qFit(problem, font, q.problem, 1.9f * s, 0.44f * W);
        problem.setPosition(0.04f * W, headerTop - problem.getHeight());
        box.addActor(problem);

        final float hexCx = 0.73f * W, hexW = 0.40f * W;
        final Label answersLabel = qLabel(font, "", 1.8f * s, Color.BLACK);
        final Label rewardLabel = qLabel(font, "", 1.6f * s, Color.BLACK);
        box.addActor(answersLabel);
        box.addActor(rewardLabel);
        final Runnable refreshHeader = () -> {
            String a = q.correctCount + "/" + q.totalCorrect + " Answers correct";
            a += "  (Picks " + q.picksUsed() + "/" + Question.MAX_PICKS + ")";
            qSetCentered(answersLabel, font, a, 1.8f * s, hexW, hexCx, H * 0.925f);
            if (!q.isFinished())
                qSetCentered(rewardLabel, font, q.reward != 0f ? "Reward: " + qPercent(q.reward) + " per correct answer"
                        + (qRedemption(efficiency) > 0f ? "  (+" + Math.round(qRedemption(efficiency) * 100f) + "% redemption)" : "") : "",
                        1.6f * s, hexW, hexCx, H * 0.873f);
        };
        refreshHeader.run();

        final float panelX = 0.306f * W, panelW = 0.634f * W, panelTop = H * 0.80f, panelBottom = H * 0.18f;
        final float pad = 18f * s;
        final Group highlights = new Group();
        box.addActor(highlights);
        final float lh = addCodePanel(box, font, q.code, panelX, panelW, panelTop, panelBottom, pad, s);
        final float codeTop = panelTop - pad;

        final int count = q.text.length;
        final float pillX = 0.05f * W, pillW = 0.17f * W, pillH = 0.075f * H;
        final float pillStep = Math.min(0.115f * H, (panelTop - panelBottom - pillH) / Math.max(1, count - 1));
        final float connectX = pillX + pillW + 0.04f * W;
        final float bracketStep = (panelX - connectX - 6f * s) / (count + 1);
        final int[] order = {0};
        final boolean[] done = {false};

        final InputAdapter blocker = makeBlocker(stage, Game.mainMenuUIStage);
        final Runnable close = () -> {
            Game.multiplexer.removeProcessor(blocker);
            box.remove();
            font.dispose();
            pixelTex.dispose();
            if (boxTex != null) boxTex.dispose();
            questionActive = false;
            if (onFinished != null) onFinished.accept(q.isSolved());
        };

        final IntConsumer pick = (int i) -> {
            if (done[0] || q.picked[i]) return;
            boolean ok = q.pick(i);
            int slot = order[0]++;
            Color c = ok ? new Color(0.1f, 0.6f, 0.2f, 1f) : new Color(0.85f, 0.15f, 0.15f, 1f);

            float pillY = panelTop - pillH - slot * pillStep, midY = pillY + pillH / 2f;
            Group pill = qPill(pixel, pillW, pillH, 4f * s, q.text[i], font, 1.5f * s, Color.WHITE);
            pill.setPosition(pillX, pillY);
            box.addActor(pill);
            Label mark = qLabel(font, ok ? "OK" : "X", 1.6f * s, c);
            mark.setPosition(pillX + pillW + 8f * s, midY - mark.getHeight() / 2f);
            box.addActor(mark);

            if (q.lines[i] != null) {
                float yTop = codeTop - (q.lines[i][0] - 1) * lh, yBot = codeTop - q.lines[i][1] * lh;
                highlights.addActor(qRect(pixel, panelX + 6f * s, yBot, panelW - 12f * s, yTop - yBot,
                        new Color(c.r, c.g, c.b, 0.25f)));
                float bx = connectX + (slot + 1) * bracketStep;
                qLine(box, pixel, connectX, midY, bx, midY, 4f * s, Color.BLACK);
                qLine(box, pixel, bx, Math.min(midY, yBot), bx, Math.max(midY, yTop), 4f * s, Color.BLACK);
            }
            refreshHeader.run();

            if (q.isFinished()) {
                done[0] = true;
                float before = efficiency;
                if (q.correctCount > 0) {
                    setEfficiency(efficiency + qGain(q, efficiency));
                    soundFixed();
                } else {
                    setEfficiency(efficiency - qFailDebuff(q, efficiency));
                }
                float change = efficiency - before;
                qSetCentered(rewardLabel, font, (q.isSolved() ? "Solved!  " : q.correctCount > 0 ? "Partly right  " : "Failed - both picks wrong  ")
                        + qPercent(change) + " user accept rate", 1.6f * s, hexW, hexCx, H * 0.873f);
                stage.addAction(Actions.sequence(Actions.delay(QUESTION_CLOSE_DELAY), Actions.run(close)));
            }
        };

        final float btnGap = 0.015f * W, btnW = (0.93f * W - btnGap * (count - 1)) / count;
        for (int i = 0; i < count; i++) {
            final int index = i;
            Group btn = qPill(pixel, btnW, 0.10f * H, 5f * s, q.text[i], font, 1.7f * s, Color.WHITE);
            btn.setPosition(0.035f * W + i * (btnW + btnGap), H * 0.045f);
            btn.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    if (done[0] || q.picked[index]) return;
                    pick.accept(index);
                    ((Image) ((Group) event.getListenerActor()).getChildren().get(1)).setColor(Color.LIGHT_GRAY);
                }
            });
            box.addActor(btn);
        }
        stage.addActor(box);
        Game.multiplexer.addProcessor(0, blocker);

        final float[] elapsed = {0f};
        final boolean[] shown = {false};
        box.addAction(Actions.forever(Actions.run(() -> {
            float dt = Gdx.graphics.getDeltaTime();
            elapsed[0] += dt;
            boolean arrived = steerCamera(cam, getX() + (0.5f - nodeScreenFrac) * cam.viewportWidth * QUESTION_ZOOM,
                    getY(), QUESTION_ZOOM, dt);
            if (!shown[0] && (arrived || elapsed[0] > 2.5f)) {
                shown[0] = true;
                box.setTouchable(Touchable.childrenOnly);
                box.addAction(Actions.parallel(Actions.fadeIn(0.25f),
                        Actions.moveTo(boxX, boxY, 0.35f, Interpolation.pow2Out)));
            }
        })));
    }

    public boolean canAcceptDataBlock() {
        return true;
    }

    public float getX() { return x; }
    public float getY() { return y; }
    public void setPosition(float x, float y) { this.x = x; this.y = y; }

    public String getNodeType() { return nodeType; }
    protected void setNodeType(String nodeType) { this.nodeType = nodeType; }

    public float getUserAcceptRate() { return userAcceptRate; }
    public void setUserAcceptRate(float userAcceptRate) { this.userAcceptRate = userAcceptRate; }

    public float getProcessRate() { return processRate; }
    public void setProcessRate(float processRate) { this.processRate = processRate; }

    public float getStability() { return stability; }
    public void setStability(float stability) { this.stability = stability; }

    public float getSize() { return size; }
    public void setSize(float size) { this.size = size; }

    public Node[] getConnections() { return connections; }
    protected void setConnectionSlots(int slots) { connections = java.util.Arrays.copyOf(connections, slots); }

    public int getUserCapacity() { return userCapacity; }
    public void setUserCapacity(int userCapacity) { this.userCapacity = userCapacity; }

    public Texture getTexture() { return texture; }
    public void setTexture(Texture texture) { this.texture = texture; }

    public boolean isBroken() { return broken; }
    public void setBroken(boolean broken) { this.broken = broken; }
}