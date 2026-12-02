package scripts.game.gameObjects;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;

// Start (added: imports for the question popup)
import static scripts.game.gameObjects.NodeSupport.*;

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
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import scripts.game.Game;

import java.util.function.Consumer;
import java.util.function.IntConsumer;
// End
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

    // ------------------------------------------------------------- variables
    // Not constructor parameters any more: a node starts with these defaults. Change them after construction with
    // setSize(), setConnectionSlots() and setNodeType() (the last two are protected, for subclasses).
    private static final float DEFAULT_SIZE = 300f;
    private static final int   DEFAULT_CONNECTION_SLOTS = 4;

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
    private final Set<Node> blockedNodes = new HashSet<>();  

    protected Node(float x, float y, float userAcceptRate, float processRate,
                   float stability, int userCapacity) {

        this.x = x;
        this.y = y;
        this.nodeType = getClass().getSimpleName();   // default type name; subclasses can call setNodeType()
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

    // ------------------------------------------------------------- functions

    // ------------------------------------------------------- users box + error button
    // Layout is a fraction of the node's size, so it scales with it. All of it is drawn inside the node.
    private static final int   MAX_USER_ICONS = 4;      // icons shown in the users box (the text shows the full count)
    private static final float ERROR_POP_TIME = 0.35f;  // seconds the error button takes to pop in

    private final List<User> users = new ArrayList<>();  // the users currently inside this node
    private boolean buttonsOpen = false;                  // true after a right click: the node's buttons are shown
    private float errorTimer = 0f;                        // seconds since the buttons opened (drives the pop-in)

    private static Texture pixel;       // 1x1 white texture, stretched + tinted to draw boxes (shared by all nodes)
    private static BitmapFont uiFont;   // text for the users box and the error button (shared by all nodes)

    /** Adds a user inside the node. Returns false (and prints a message) when the node is full. */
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

    /** Call every frame. Drives the buttons' pop-in animation. */
    public void update(float dt) {
        if (buttonsOpen) errorTimer += dt;
        else errorTimer = 0f;
    }

    public boolean areButtonsOpen() { return buttonsOpen; }

    /**
     * Call this with the world position of a RIGHT click. Right-clicking the node turns it into its buttons
     * (right-click it again, press CLOSE, or right-click elsewhere to get the node back). Returns true if the node
     * was clicked.
     */
    public boolean rightClickAt(float worldX, float worldY) {
        if (questionActive) return false;
        boolean onNode = Math.abs(worldX - x) <= size / 2f && Math.abs(worldY - y) <= size / 2f;
        buttonsOpen = onNode && !buttonsOpen;
        errorTimer = 0f;
        return onNode;
    }

    // ---- the buttons: right-clicking the node turns it into this panel. They are test buttons for the node's functions.
    private static final String[] BUTTONS = {"FIX", "BREAK", "+USER", "-USER", "PROCESS", "CLOSE"};
    // FIX     = startQuestion (only when broken); solving it repairs the node and un-blocks its neighbours
    // BREAK   = simulateError(1, 0): always breaks it, plays the break sound and tells the neighbours (broadcastBreak)
    // +USER   = addUser      -USER = removeUser      PROCESS = processUser (prints how many users it handled)

    // button i sits in a 2-column grid; S is the panel size (the node's size, or smaller while it pops in)
    private float btnCx(int i, float S) { return x + (i % 2 == 0 ? -1f : 1f) * 0.235f * S; }
    private float btnCy(int i, float S) { return y + (0.19f - (i / 2) * 0.2f) * S; }
    private float btnW(float S) { return 0.42f * S; }
    private float btnH(float S) { return 0.17f * S; }

    private boolean buttonEnabled(int i) {
        switch (i) {
            case 0:  return broken;                          // FIX: nothing to fix on a working node
            case 2:  return users.size() < userCapacity;     // +USER: not when full
            case 3:  return !users.isEmpty();                // -USER: not when empty
            default: return true;
        }
    }

    private void pressButton(int i, OrthographicCamera cam) {
        switch (i) {
            case 0:
                buttonsOpen = false;
                startQuestion(cam, solved -> {
                    if (solved) { setBroken(false); broadcastFixed(connections, this); }
                });
                break;
            case 1:
                simulateError(1f, 0f);
                break;
            case 2:
                addUser(new User("Test user", new Vector2()));
                break;
            case 3: {
                User last = users.remove(users.size() - 1);
                last.dispose();
                break;
            }
            case 4: {
                int handled = processUser(processRate, userAcceptRate * efficiency, users.size());
                System.out.println("[Node] " + nodeType + " processUser -> handled " + handled + " of " + users.size()
                        + " users (processRate " + processRate + ", accept rate " + userAcceptRate * efficiency + ").");
                break;
            }
            default:
                buttonsOpen = false;
        }
    }

    /**
     * Call this with the world position of a LEFT click. While the node is showing its buttons, a click on one
     * presses it. Returns true if the click was on the node (so it can be treated as used and not pan the camera).
     */
    public boolean clickAt(float worldX, float worldY, OrthographicCamera cam) {
        if (!buttonsOpen || questionActive) return false;
        if (Math.abs(worldX - x) > size / 2f || Math.abs(worldY - y) > size / 2f) return false;
        if (errorTimer < ERROR_POP_TIME) return true;                    // still popping in
        for (int i = 0; i < BUTTONS.length; i++) {
            if (Math.abs(worldX - btnCx(i, size)) <= btnW(size) / 2f && Math.abs(worldY - btnCy(i, size)) <= btnH(size) / 2f) {
                if (buttonEnabled(i)) pressButton(i, cam);
                break;
            }
        }
        return true;
    }

    /** Disposes the shared pixel + font. Call once when the game closes (call it from Game.dispose). */
    public static void disposeUi() {
        if (pixel != null) { pixel.dispose(); pixel = null; }
        if (uiFont != null) { uiFont.dispose(); uiFont = null; }
    }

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

    /** Draws text centered on (cx, cy) with a text height of about textH world units. */
    private static void drawCentered(SpriteBatch batch, String text, float cx, float cy, float textH, Color c) {
        uiFont.getData().setScale(1f);
        uiFont.getData().setScale(textH / uiFont.getCapHeight());
        uiFont.setColor(c);
        com.badlogic.gdx.graphics.g2d.GlyphLayout gl = new com.badlogic.gdx.graphics.g2d.GlyphLayout(uiFont, text);
        uiFont.draw(batch, gl, cx - gl.width / 2f, cy + gl.height / 2f);
    }

    private static void rect(SpriteBatch batch, float rx, float ry, float rw, float rh, Color c) {
        batch.setColor(c);
        batch.draw(pixel, rx, ry, rw, rh);
    }

    /** Box along the bottom of the node: user icons on the left, "count/capacity" on the right. */
    private void drawUsersBox(SpriteBatch batch) {
        float w = size * 0.8f, h = size * 0.2f;
        float bx = x - w / 2f, by = y - size / 2f + size * 0.05f;
        float border = h * 0.07f;
        rect(batch, bx, by, w, h, Color.BLACK);
        rect(batch, bx + border, by + border, w - 2f * border, h - 2f * border, Color.WHITE);

        float icon = h * 0.7f, gap = h * 0.1f;
        int shown = Math.min(users.size(), MAX_USER_ICONS);
        for (int i = 0; i < shown; i++) {
            Texture t = users.get(i).getUserPlaceholderTexture();
            float ix = bx + border + gap + i * (icon + gap), iy = by + (h - icon) / 2f;
            if (t != null) {
                batch.setColor(Color.WHITE);
                batch.draw(t, ix, iy, icon, icon);
            } else {
                rect(batch, ix, iy, icon, icon, Color.GRAY);
            }
        }
        String count = users.size() + "/" + userCapacity;
        float textCx = bx + w - (w * 0.2f);
        boolean full = users.size() >= userCapacity;
        drawCentered(batch, count, textCx, by + h / 2f, h * 0.4f, full ? Color.RED : Color.BLACK);
    }

    /** The node turned into its buttons: a dark panel the size of the node, a header, the buttons and a footer. */
    private void drawButtonPanel(SpriteBatch batch) {
        float pop = Math.min(1f, errorTimer / ERROR_POP_TIME);
        float S = size * (pop >= 1f ? 1f : 0.7f + 0.3f * Interpolation.swingOut.apply(pop));
        rect(batch, x - S / 2f, y - S / 2f, S, S, Color.BLACK);
        rect(batch, x - S / 2f + S * 0.02f, y - S / 2f + S * 0.02f, S * 0.96f, S * 0.96f, new Color(0.15f, 0.15f, 0.18f, 1f));

        String header = nodeType + "  eff " + String.format("%.2f", efficiency) + (broken ? "  BROKEN" : "");
        drawCentered(batch, header, x, y + 0.39f * S, 0.06f * S, broken ? new Color(1f, 0.4f, 0.4f, 1f) : Color.WHITE);

        for (int i = 0; i < BUTTONS.length; i++) {
            float w = btnW(S), h = btnH(S), cx = btnCx(i, S), cy = btnCy(i, S);
            boolean on = buttonEnabled(i);
            rect(batch, cx - w / 2f, cy - h / 2f, w, h, Color.BLACK);
            rect(batch, cx - w / 2f + h * 0.06f, cy - h / 2f + h * 0.06f, w - h * 0.12f, h - h * 0.12f,
                    !on ? Color.DARK_GRAY : (i == 0 ? new Color(0.85f, 0.15f, 0.15f, 1f) : new Color(0.25f, 0.45f, 0.8f, 1f)));
            drawCentered(batch, BUTTONS[i], cx, cy, h * 0.4f, on ? Color.WHITE : Color.GRAY);
        }

        String footer = "Users " + users.size() + "/" + userCapacity + "   Blocked " + blockedNodes.size();
        drawCentered(batch, footer, x, y - 0.39f * S, 0.06f * S, Color.WHITE);
    }

    /**
     * Draws the node CENTERED on (x, y), size x size world units, plus the users box inside it. After a right
     * click the node is drawn as its buttons instead. Call between batch.begin()/end() with the world camera's
     * projection. Broken nodes are tinted red. The node texture is NOT owned by the node (subclasses share it), so
     * there is nothing to dispose here (the shared pixel / font are released by disposeUi()).
     */
    public void draw(SpriteBatch batch) {
        float previous = batch.getPackedColor();
        ensureUiResources();
        if (buttonsOpen) {
            drawButtonPanel(batch);
        } else {
            if (texture != null) {
                batch.setColor(broken ? Color.RED : Color.WHITE);
                batch.draw(texture, x - size / 2f, y - size / 2f, size, size);
            }
            drawUsersBox(batch);
        }
        batch.setPackedColor(previous);
    }

    /**
     * Rolls for an error: the chance is errorRate x (1 - stability), both 0..1 (so errorRate 1 with stability 0
     * always breaks it, and a fully stable node never does). On an error the node breaks, plays the break sound
     * and tells its neighbours so they stop sending to it. A node that is already broken is left alone.
     */
    public void simulateError(float errorRate, float stability) {
        if (broken) return;
        float chance = MathUtils.clamp(errorRate * (1f - stability), 0f, 1f);
        if (MathUtils.random() < chance) {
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
        if (breakSound != null) breakSound.play();
    }

    public void soundFixed() {
        if (fixedSound != null) fixedSound.play();
    }

    public void soundPlaced() {
        if (placedSound != null) placedSound.play();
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
        stopSending(node);
    }

    /** Tells the neighbours this node works again, so they can send to it (undoes broadcastBreak). */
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
        if (bound == null) {
            System.out.println("[Place] Error: no bound given - " + nodeType + " node not placed.");
            return false;
        }
        final float halfW = bound.x / 2f, halfH = bound.y / 2f;
        if (Math.abs(x) > halfW || Math.abs(y) > halfH) {
            System.out.println("[Place] Error: (" + x + ", " + y + ") is out of bound. Allowed: x from "
                    + -halfW + " to " + halfW + ", y from " + -halfH + " to " + halfH + ".");
            return false;
        }
        setPosition(Game.WORLD_WIDTH / 2f + x, Game.WORLD_HEIGHT / 2f + y);
        soundPlaced();
        return true;
    }

    // Start (added: question popup - startQuestion(); its helper functions are in NodeSupport)
    private static final String QUESTIONS_DIR = "src/scripts/builders/questions";
    private static final String QUESTION_BOX_PATH = "src/assets/questionBox.png";
    private static final float QUESTION_ZOOM = 1f;          // CamControls clamps zoom to 1..10, so 1 is the closest
    private static final float QUESTION_BOX_W = 1180f;      // box size in UI units (scaled down on small windows)
    private static final float QUESTION_BOX_H = 760f;
    private static final float QUESTION_BOX_MARGIN = 40f;
    private static final float QUESTION_CLOSE_DELAY = 1.5f; // seconds the result stays up before the box closes
    private static boolean questionActive = false;

    // Efficiency: 1 = normal. An error lowers it, a solved question raises it (more when it is low), a failed one
    // lowers it again. It can go above 1 (see EFFICIENCY_MIN / EFFICIENCY_MAX and the tuning values in NodeSupport).
    private float efficiency = 1f;
    public float getEfficiency() { return efficiency; }
    public void setEfficiency(float efficiency) { this.efficiency = qClampEfficiency(efficiency); }

    /** Same as startQuestion(cam, null). */
    public void startQuestion(OrthographicCamera cam) {
        startQuestion(cam, null);
    }

    /**
     * Zoom-lerps the camera onto this node (middle-left of the screen), then slides in the question box.
     * Picks a random valid .json from QUESTIONS_DIR. When it starts the error hits: efficiency += acceptRateChange.
     * The player gets 2 picks. Every correct pick adds the full reward to efficiency; if both picks are wrong the
     * node is debuffed by (error x (1.2 + 1% per 1% efficiency below 100)) / 2.
     * onFinished (may be null) gets true if solved, false if failed. Pan/zoom is blocked until it closes.
     */
    public void startQuestion(final OrthographicCamera cam, final Consumer<Boolean> onFinished) {
        if (questionActive || cam == null || Game.inGameUIStage == null || Game.multiplexer == null) return;
        final Question q = Question.pickRandom(QUESTIONS_DIR);
        if (q == null) {
            System.out.println("[Question] No valid questions in " + QUESTIONS_DIR + " - nothing started.");
            return;
        }
        questionActive = true;
        if (q.hasAcceptRateChange) setEfficiency(efficiency + q.acceptRateChange);   // the error hits (acceptRateChange is negative)

        // sizes: box sits on the right, everything inside is a fraction of the box
        final Stage stage = Game.inGameUIStage;
        final float stageW = stage.getWidth(), stageH = stage.getHeight();
        final float s = Math.min(1f, Math.min(stageW * 0.62f / QUESTION_BOX_W, stageH * 0.9f / QUESTION_BOX_H));
        final float W = QUESTION_BOX_W * s, H = QUESTION_BOX_H * s;
        final float boxX = stageW - W - QUESTION_BOX_MARGIN, boxY = (stageH - H) / 2f;
        final float nodeScreenFrac = (boxX / 2f) / stageW;

        // resources (disposed in close)
        final Texture pixelTex = makePixel();
        final TextureRegionDrawable pixel = new TextureRegionDrawable(new TextureRegion(pixelTex));
        final BitmapFont font = new BitmapFont();
        font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        final Texture boxTex = Gdx.files.internal(QUESTION_BOX_PATH).exists() ? new Texture(QUESTION_BOX_PATH) : null;

        // box + background sprite (starts off screen, slides in when the camera arrives)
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

        // header: left = accept rate + problem, right = answers correct + reward
        float headerTop = H * 0.955f;
        if (q.hasAcceptRateChange) {
            Label rate = qLabel(font, "User accept rate " + qPercent(q.acceptRateChange), 1.9f * s, Color.BLACK);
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

        // code panel (line numbers added automatically)
        final float panelX = 0.306f * W, panelW = 0.634f * W, panelTop = H * 0.80f, panelBottom = H * 0.18f;
        final float pad = 18f * s;
        final Group highlights = new Group();       // sits behind the code text
        box.addActor(highlights);
        final float lh = addCodePanel(box, font, q.code, panelX, panelW, panelTop, panelBottom, pad, s);
        final float codeTop = panelTop - pad;

        // picked solutions: left column, OK / X, and a bracket pointing at the lines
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
                float change = efficiency - before;      // what really changed (after the min / max limits)
                qSetCentered(rewardLabel, font, (q.isSolved() ? "Solved!  " : q.correctCount > 0 ? "Partly right  " : "Failed - both picks wrong  ")
                        + qPercent(change) + " user accept rate", 1.6f * s, hexW, hexCx, H * 0.873f);
                stage.addAction(Actions.sequence(Actions.delay(QUESTION_CLOSE_DELAY), Actions.run(close)));
            }
        };

        // bottom row of solution buttons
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

        // camera: runs every frame on the stage (after CamControls), then reveals the box once it has arrived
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
    // End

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
    /** Changes how many connection slots the node has (existing connections are kept as far as they fit). */
    protected void setConnectionSlots(int slots) { connections = java.util.Arrays.copyOf(connections, slots); }

    public int getUserCapacity() { return userCapacity; }
    public void setUserCapacity(int userCapacity) { this.userCapacity = userCapacity; }

    public Texture getTexture() { return texture; }
    public void setTexture(Texture texture) { this.texture = texture; }

    public boolean isBroken() { return broken; }
    public void setBroken(boolean broken) { this.broken = broken; }
}