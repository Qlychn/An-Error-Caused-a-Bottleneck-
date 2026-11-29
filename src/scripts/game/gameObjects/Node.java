package scripts.game.gameObjects;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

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
import java.util.HashSet;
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
    private float x;                    
    private float y;                    
    private String nodeType;          
    private float userAcceptRate;       
    private float processRate;          
    private float stability;          
    private float simulateErrorRate;   
    private float size;                 
    private Node[] connections;         
    private int userCapacity;           
    private Texture texture;          

    private boolean broken = false;
    private final Set<Node> blockedNodes = new HashSet<>();  

    protected Node(float x, float y, String nodeType, float userAcceptRate, float processRate,
                   float stability, float simulateErrorRate, float size,
                   int connectionSlots, int userCapacity) {

        this.x = x;
        this.y = y;
        this.nodeType = nodeType;
        this.userAcceptRate = userAcceptRate;
        this.processRate = processRate;
        this.stability = stability;
        this.simulateErrorRate = simulateErrorRate;
        this.size = size;
        this.connections = new Node[connectionSlots];
        this.userCapacity = userCapacity;
    }

    // ------------------------------------------------------------- functions

    /**
     * Draws the node CENTERED on (x, y), size x size world units. Call between batch.begin()/end()
     * with the world camera's projection. Broken nodes are tinted red. The texture is NOT owned by the
     * node (subclasses share it), so there is nothing to dispose here.
     */
    public void draw(SpriteBatch batch) {
        if (texture == null) return;
        float previous = batch.getPackedColor();
        batch.setColor(broken ? Color.RED : Color.WHITE);
        batch.draw(texture, x - size / 2f, y - size / 2f, size, size);
        batch.setPackedColor(previous);
    }

    public void simulateError(float errorRate, float stability) {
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

    public void stopSending(Node node) {
        blockedNodes.add(node);
    }

    public boolean canSendTo(Node node) {
        return node != null && !blockedNodes.contains(node);
    }

    public void setConnection(int slot, Node node) {
        connections[slot] = node;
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
     * Solving adds the reward to efficiency (bigger when efficiency is low). Failing (maxWrong reached) debuffs it
     * by how many correct answers were missed.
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
            if (q.maxWrong > 0) a += "  (Wrong " + q.wrongCount + "/" + q.maxWrong + ")";
            qSetCentered(answersLabel, font, a, 1.8f * s, hexW, hexCx, H * 0.925f);
            if (!q.isSolved() && !q.isFailed())
                qSetCentered(rewardLabel, font, q.reward != 0f ? "Reward: " + qPercent(q.reward) + " user accept rate" : "",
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

            if (q.isSolved() || q.isFailed()) {
                done[0] = true;
                float before = efficiency;
                if (q.isSolved()) {
                    setEfficiency(efficiency + qGain(q.reward, efficiency));
                    soundFixed();
                } else {
                    setEfficiency(efficiency - qFailDebuff(q));
                }
                float change = efficiency - before;      // what really changed (after the min / max limits)
                qSetCentered(rewardLabel, font, (q.isSolved() ? "Solved!  " : "Failed - too many wrong answers  ")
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

    public float getUserAcceptRate() { return userAcceptRate; }
    public void setUserAcceptRate(float userAcceptRate) { this.userAcceptRate = userAcceptRate; }

    public float getProcessRate() { return processRate; }
    public void setProcessRate(float processRate) { this.processRate = processRate; }

    public float getStability() { return stability; }
    public void setStability(float stability) { this.stability = stability; }

    public float getSimulateErrorRate() { return simulateErrorRate; }
    public void setSimulateErrorRate(float simulateErrorRate) { this.simulateErrorRate = simulateErrorRate; }

    public float getSize() { return size; }
    public void setSize(float size) { this.size = size; }

    public Node[] getConnections() { return connections; }

    public int getUserCapacity() { return userCapacity; }
    public void setUserCapacity(int userCapacity) { this.userCapacity = userCapacity; }

    public Texture getTexture() { return texture; }
    public void setTexture(Texture texture) { this.texture = texture; }

    public boolean isBroken() { return broken; }
    public void setBroken(boolean broken) { this.broken = broken; }
}