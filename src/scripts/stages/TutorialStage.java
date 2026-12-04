package scripts.stages;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import scripts.builders.CutsceneBuilder;
import scripts.builders.GameStage;
import scripts.game.Game;
import scripts.game.gameObjects.Connection;
import scripts.game.gameObjects.Node.ExtractNode;
import scripts.game.gameObjects.Node.MonitorNode;
import scripts.game.gameObjects.Node.Node;
import scripts.game.gameObjects.Node.OffboardingNode;
import scripts.game.gameObjects.Node.OnboardingNode;
import scripts.game.gameObjects.Node.RouterNode;
import scripts.game.gameObjects.Node.ServiceNode;
import scripts.game.gameObjects.Node.TowerNode;
import scripts.game.gameObjects.Node.ValidatorNode;
import scripts.game.gameObjects.User;

// The tutorial stage. "Tutorial Cat of Approval" teaches one idea at a time with the cutscene system,
// then waits for the player to try it (a task) before moving on. There is no timer and nothing can be lost.
// Press TAB during a task to skip it.
public class TutorialStage extends GameStage {

    public static final int ENTRY = 0;

    private static final String SPEAKER = "Tutorial Cat of Approval";
    private static final String PORTRAIT = "src/assets/CatThumb.png";

    private enum Phase { IDLE, TALKING, TASK }

    // One lesson: a talk, an optional task the player must do, and an optional talk afterwards
    private static final class Lesson {
        final String[] intro;
        String objective;
        BooleanSupplier done;   // null = talk only
        Runnable onBegin;       // runs when the task starts
        Runnable onDone;        // runs when the task is finished or skipped
        String[] outro;
        boolean supplyUsers;    // keep free users near the Onboarding node while the task runs

        Lesson(String... intro) { this.intro = intro; }

        Lesson task(String objective, BooleanSupplier done) { this.objective = objective; this.done = done; return this; }
        Lesson begin(Runnable r) { this.onBegin = r; return this; }
        Lesson finish(Runnable r) { this.onDone = r; return this; }
        Lesson outro(String... lines) { this.outro = lines; return this; }
        Lesson supply() { this.supplyUsers = true; return this; }
    }

    private final Skin skin;
    private final List<Lesson> lessons = new ArrayList<>();

    private int lessonIndex = -1;
    private Phase phase = Phase.IDLE;
    private int runId = 0;                 // bumped on every reset so callbacks from an old run do nothing
    private boolean cutsceneActive = false;
    private CutsceneBuilder.DialogueCutscene activeCutscene;
    private boolean tutorialComplete = false;
    private float supplyTimer = 0f;

    // Things the tasks need to have seen the player do
    private boolean sawOnboardingOverlay, sawQuestion, sawMoving, errorForced;

    // Objective text at the top of the screen
    private Label objectiveLabel;
    private Texture hudTex;

    public TutorialStage(Skin skin) {
        super(
                ENTRY,
                "Tutorial: Learn Everything",
                0,
                new Vector2(2000, 2000),
                new boolean[]{true, true, true, true, true, true, true, true},
                skin
        );
        this.skin = skin;
        setAutoSpawn(false); // users come from the lessons, nothing random
        setupDefaultBarAndLimits();
        buildLessons();
    }

    // Every node type is available once
    @Override
    protected void setupDefaultBarAndLimits() {
        super.setupDefaultBarAndLimits();
        setNodeLimit("Onboarding", 999);
        setNodeLimit("Offboarding", 999);
        setNodeLimit("Router", 999);
        setNodeLimit("Monitor", 999);
        setNodeLimit("Validator", 999);
        setNodeLimit("ServiceNode", 999);
        setNodeLimit("Tower", 1);
        setNodeLimit("ExtractNode", 999);
    }

    // ================= The lessons =================

    private void buildLessons() {
        // 0. Welcome and controls
        lessons.add(new Lesson(
                "Meow! I am the Tutorial Cat of Approval. I will teach you everything about this game. Click or press SPACE to continue, or press Skip to jump past a talk.",
                "Your job is to build a network. Little users appear on the map. Guide each one through your nodes to the exit, and every user you finish earns you points.",
                "Look around first. Hold the left mouse button on empty ground and drag to pan the camera. Scroll the mouse wheel to zoom in and out.",
                "Press ESC any time to pause. Press A to hide or show the node bar at the bottom. If you get stuck on a task, press TAB to skip it."
        ));

        // 1. Place the Onboarding node
        lessons.add(new Lesson(
                "The node bar at the bottom holds every node you can build. Drag a node onto the map, or press its hotkey and then left-click to place it. Right-click cancels.",
                "Hotkeys: 1 Onboarding, 2 Router, 3 Monitor, 4 Validator, then Q Service, W Tower, E Extract and R Offboarding. Nodes need free space and cannot overlap.",
                "Start with the Onboarding node, key 1. It is the front door of your network: it pulls in nearby users. Place one anywhere you like."
        ).task("Place an Onboarding node (press 1, then left-click the map)", () -> find(OnboardingNode.class) != null));

        // 2. Users and the right-click panel
        lessons.add(new Lesson(
                "Nice! I am sending some users your way. An Onboarding node grabs free users inside its range, and they drift into the node.",
                "Right-click a node to open its panel. You will see its range circle, the users inside it on the left, and its Efficiency at the top. Right-click again to close it."
        ).begin(() -> spawnUsersNearOnboarding(4))
         .task("Right-click the Onboarding node, then wait for a user to drift in", () -> {
             OnboardingNode onb = find(OnboardingNode.class);
             return onb != null && sawOnboardingOverlay && onb.getUserCount() >= 1;
         })
         .outro("Every node has a capacity. The Onboarding node holds 10 users. A full node cannot take more, so users wait outside until there is room."));

        // 3. Offboarding
        lessons.add(new Lesson(
                "A user is only worth points once it reaches an Offboarding node. It is the exit: it removes users and counts them as finished.",
                "Place one with R. Leave a gap between your nodes, because the arrows between them need some room."
        ).task("Place an Offboarding node (press R, then left-click the map)", () -> find(OffboardingNode.class) != null));

        // 4. Connections
        lessons.add(new Lesson(
                "Now connect them. Left-click the Onboarding node, then left-click the Offboarding node. An arrow appears, and users only travel in the direction it points.",
                "An arrow cannot pass through another node. Left-click an arrow to open its menu, where you can make it two-way. Right-click an arrow to delete it. A user never goes straight back to the node it just left."
        ).task("Connect Onboarding -> Offboarding (click Onboarding first, then Offboarding)",
                () -> linked(find(OnboardingNode.class), find(OffboardingNode.class))));

        // 5. First finished user and scoring
        lessons.add(new Lesson(
                "Watch the arrow. Its colour shows how healthy the nodes at its ends are: cyan is healthy and red is in trouble. Users now ride along it to the exit.",
                "Nodes pass users on at a steady speed, so a busy network needs several paths."
        ).supply()
         .task("Wait for your first user to reach the Offboarding node", () -> getSatisfiedUsers() >= 1)
         .outro("Your first finished user! Each finished user is worth 1000 points, and a user still waiting on the map is worth 250.",
                "You lose 5000 points for deleting a node, and Extract nodes cost points too. I will explain those soon. Your best score on each stage is saved."));

        // 6. Efficiency and errors
        lessons.add(new Lesson(
                "Every node has an Efficiency, shown at the top of its panel. It multiplies everything the node does: higher is faster and lower is slower. It goes from 10% to 200%.",
                "Users can cause errors when they enter a node. The node turns red and runs at half speed, and it loses some efficiency. Let me show you one.",
                "The warning button in the node's panel opens a short code question. You get 2 picks. Right answers fix the node and raise its efficiency. Wrong answers lower it."
        ).begin(() -> {
            OnboardingNode onb = find(OnboardingNode.class);
            if (onb != null) {
                onb.simulateError(1f, 0f); // guaranteed error for the lesson
                errorForced = onb.isBroken();
            }
        }).task("Right-click the red node and press its warning button to answer the question",
                () -> !errorForced || (sawQuestion && !Node.isQuestionOpen()))
         .finish(() -> {
             OnboardingNode onb = find(OnboardingNode.class);
             if (onb != null && onb.isBroken()) onb.setBroken(false);
         })
         .outro("That is how errors work. In a real stage a node you fail to fix stays slow, so answer carefully. I have restored this one for you."));

        // 7. Router
        lessons.add(new Lesson(
                "Time for a Router, key 2. A router splits traffic between several arrows. Place one beside your nodes, then add arrows Onboarding -> Router and Router -> Offboarding.",
                "If the router will not fit, right-click the old Onboarding -> Offboarding arrow to delete it first. Arrows and nodes cannot overlap.",
                "Right-click a router to switch its mode. EVEN shares users between all its outgoing arrows. SPECIFIC lets you choose what each arrow carries.",
                "In SPECIFIC mode, left-click an arrow that touches the router and press its sorting button. Pick User or Data Block for that arrow. Arrows with nothing picked carry nothing.",
                "A router never absorbs data blocks. It only passes them along, which is how you steer them. I will explain data blocks in a moment."
        ).supply()
         .task("Place a Router and connect Onboarding -> Router -> Offboarding", () -> {
             RouterNode r = find(RouterNode.class);
             return r != null && linked(find(OnboardingNode.class), r) && linked(r, find(OffboardingNode.class));
         }));

        // 8. Monitor
        lessons.add(new Lesson(
                "Next is the Monitor, key 3. It adds 25% stability to every other node inside its range. Stable nodes suffer fewer errors.",
                "A user's chance of causing an error is its error rate reduced by the node's stability. So a Monitor placed near busy nodes pays for itself.",
                "Right-click a Monitor to see its range circle. A Monitor does not protect itself."
        ).supply()
         .task("Place a Monitor so its range covers at least one other node", () -> {
             MonitorNode m = find(MonitorNode.class);
             if (m == null) return false;
             for (Node n : getPlacedNodes()) if (n != m && m.covers(n)) return true;
             return false;
         }));

        // 9. Validator
        lessons.add(new Lesson(
                "The Validator, key 4, inspects users and turns each one into a special type. Only validated users are allowed to leave it.",
                "Standard users turn light blue and are worth 1.25x points. Verified users turn green and are worth 1.5x points.",
                "Quarantined users turn red, earn no bonus, and are very likely to cause errors (their error rate is 200%). The type is random.",
                "Place a Validator and run users through it: Onboarding -> Validator -> Offboarding. Delete other arrows if they are in the way."
        ).supply()
         .task("Place a Validator and route users through it until one is validated", () -> {
             ValidatorNode v = find(ValidatorNode.class);
             return v != null && v.getValidatedCount() >= 1;
         })
         .outro("Validated! Users keep their colour so you can always see what they are. Quarantined users are risky, so put a Monitor near the nodes they pass through."));

        // 10. Service
        lessons.add(new Lesson(
                "The Service node, key Q, changes special users into one type you choose. It works very slowly: about 15 seconds per user at full efficiency.",
                "Right-click it and pick Standard, Verified or Quarantined. Every special user that enters is then slowly converted to that type. Plain users just pass through.",
                "A good use: Validator -> Service -> Offboarding, to turn unlucky Quarantined users into Verified ones. Click the picked type again to clear it."
        ).task("Place a Service node and pick a type in its right-click panel", () -> {
            ServiceNode s = find(ServiceNode.class);
            return s != null && s.getTargetType() != null;
        }));

        // 11. Tower
        lessons.add(new Lesson(
                "The Tower, key W, is a magnet. In USERS mode it pulls free users on the map toward itself in a burst every 10 seconds. Great for far-away users.",
                "In NODES mode it pulls your other nodes toward the Tower instead. The Onboarding and Offboarding nodes stay put. Right-click the Tower to switch modes. Switching has a cooldown.",
                "Towers can be moved again after 30 seconds. Every other node needs 60."
        ).task("Place a Tower", () -> find(TowerNode.class) != null));

        // 12. Extract and data blocks
        lessons.add(new Lesson(
                "The Extract node, key E, pulls data out of users. It takes a couple of seconds per user, and every extracted user costs you 1000 points, so use it wisely.",
                "For each user it makes a Data Block. Data blocks ride your arrows just like users. The first node a block reaches absorbs it and gains 15% efficiency, up to 200%.",
                "Routers do not absorb data blocks, so a router in SPECIFIC mode lets you steer them. Aim blocks at your Offboarding node: in stages where users appear at random, a higher Offboarding efficiency makes them appear faster.",
                "Place an Extract node, send users into it with an arrow, and add an arrow out of it to the node you want to boost."
        ).supply()
         .task("Place an Extract node, feed it users and send out a Data Block", () -> {
             ExtractNode e = find(ExtractNode.class);
             return e != null && e.getDataBlocksCreated() >= 1;
         })
         .outro("There goes a Data Block! Watch the node it reaches: its efficiency jumps up."));

        // 13. Move and delete
        lessons.add(new Lesson(
                "Need to rearrange? Hold the left mouse button on a node for 2 seconds to pick it up, then left-click a free spot to drop it. That node then has a 60 second cooldown.",
                "Hold the right mouse button on a node for 2 seconds to delete it. Deleting costs 5000 points, but the node goes back to your bar. Think twice!"
        ).task("Hold left-click on any node for 2 seconds, then click a free spot to move it", () -> sawMoving && !isMoving()));

        // 14. Wrap up
        lessons.add(new Lesson(
                "That is the whole toolbox: Onboarding, Router, Monitor, Validator, Service, Tower, Extract and Offboarding.",
                "Remember: finish users for 1000 points each (more with Standard and Verified), keep efficiency high, answer errors quickly, and do not waste points on deleting and extracting.",
                "Real stages have goals and time limits, and your best score and time are saved. You have earned my approval. Go get them!"
        ));
    }

    // ================= Stage flow =================

    @Override
    public void startStage() {
        super.startStage(); // resets the stage (and the tutorial state, see resetStageState)
        ensureHud();
        beginLesson(0);
    }

    @Override
    public void playCutscene() {
        // the tutorial plays its own cutscenes, lesson by lesson
    }

    @Override
    public void resetStageState() {
        runId++; // anything still waiting from the previous run is now ignored
        if (activeCutscene != null) {
            activeCutscene.finish();
            activeCutscene = null;
        }
        cutsceneActive = false;
        removeHud();
        lessonIndex = -1;
        phase = Phase.IDLE;
        tutorialComplete = false;
        supplyTimer = 0f;
        resetFlags();
        super.resetStageState();
    }

    @Override
    public void updateStage(float dt) {
        if (isFinished()) return;
        if (cutsceneActive) { // the world holds still while the cat is talking
            layoutHud();
            return;
        }
        float step = Math.max(0f, Math.min(dt, 0.1f));
        super.updateStage(step);
        layoutHud();

        if (phase != Phase.TASK || lessonIndex < 0 || lessonIndex >= lessons.size()) return;
        Lesson l = lessons.get(lessonIndex);

        trackFlags();
        if (l.supplyUsers) supplyUsers(step);

        if (Gdx.input.isKeyJustPressed(Input.Keys.TAB)) { // skip this task
            setObjective(null);
            if (l.onDone != null) l.onDone.run();
            beginLesson(lessonIndex + 1);
        } else if (l.done != null && l.done.getAsBoolean()) {
            finishLesson(l);
        }
    }

    // The tutorial is cleared once the last lesson is done
    @Override
    public boolean checkWinCon() {
        return tutorialComplete;
    }

    private void beginLesson(int index) {
        lessonIndex = index;
        resetFlags();
        if (index >= lessons.size()) {
            tutorialComplete = true;
            setObjective(null);
            finishStage();
            return;
        }
        final Lesson l = lessons.get(index);
        setObjective(null);
        phase = Phase.TALKING;
        play(l.intro, () -> {
            if (l.onBegin != null) l.onBegin.run();
            if (l.done == null) {
                finishLesson(l);
                return;
            }
            phase = Phase.TASK;
            setObjective(l.objective);
        });
    }

    private void finishLesson(Lesson l) {
        setObjective(null);
        if (l.onDone != null) l.onDone.run();
        phase = Phase.TALKING;
        play(l.outro, () -> beginLesson(lessonIndex + 1));
    }

    // Shows a cutscene of the cat talking, then runs `then`
    private void play(String[] lines, final Runnable then) {
        if (lines == null || lines.length == 0 || Game.inGameUIStage == null || skin == null) {
            then.run();
            return;
        }
        final int run = runId;
        String portrait = Gdx.files.internal(PORTRAIT).exists() ? PORTRAIT : null;
        CutsceneBuilder builder = new CutsceneBuilder(Game.inGameUIStage, skin).setSkippable(true);
        for (int i = 0; i < lines.length; i++) {
            builder.addStep(SPEAKER, lines[i], null, i == 0 ? portrait : null); // the portrait stays after the first step
        }
        builder.onComplete(() -> {
            if (run != runId) return;
            cutsceneActive = false;
            activeCutscene = null;
            then.run();
        });
        cutsceneActive = true;
        activeCutscene = builder.build();
        activeCutscene.start();
    }

    // ================= Helpers =================

    private void resetFlags() {
        sawOnboardingOverlay = false;
        sawQuestion = false;
        sawMoving = false;
        errorForced = false;
    }

    private void trackFlags() {
        OnboardingNode onb = find(OnboardingNode.class);
        if (onb != null && onb.areButtonsOpen()) sawOnboardingOverlay = true;
        if (Node.isQuestionOpen()) sawQuestion = true;
        if (isMoving()) sawMoving = true;
    }

    private <T extends Node> T find(Class<T> type) {
        for (Node n : getPlacedNodes()) {
            if (type.isInstance(n)) return type.cast(n);
        }
        return null;
    }

    // True if users can travel from `from` to `to`
    private boolean linked(Node from, Node to) {
        if (from == null || to == null) return false;
        for (Connection c : getConnections()) {
            if (c.targetFrom(from) == to) return true;
        }
        return false;
    }

    // Keeps a couple of free users around the Onboarding node so lessons never run dry
    private void supplyUsers(float dt) {
        supplyTimer += dt;
        if (supplyTimer < 3f) return;
        supplyTimer = 0f;
        int free = 0;
        for (User u : getActiveUsers()) {
            if (u != null && !u.isPlaced() && !u.isCompleted() && !u.isDrifting()) free++;
        }
        if (free < 2 && getActiveUsers().size() < 14) spawnUsersNearOnboarding(2);
    }

    private void spawnUsersNearOnboarding(int count) {
        OnboardingNode onb = find(OnboardingNode.class);
        int cx = 0, cy = 0;
        if (onb != null) {
            cx = Math.round(onb.getX() - Game.WORLD_WIDTH / 2f);
            cy = Math.round(onb.getY() - Game.WORLD_HEIGHT / 2f);
        }
        Vector2 b = getBounds();
        int limX = b != null ? (int) (b.x / 2f) - 50 : 900;
        int limY = b != null ? (int) (b.y / 2f) - 50 : 900;
        for (int i = 0; i < count; i++) {
            float angle = MathUtils.random(0f, MathUtils.PI2);
            float dist = MathUtils.random(450f, 900f); // outside the node itself, inside its range
            int ox = MathUtils.clamp(Math.round(cx + MathUtils.cos(angle) * dist), -limX, limX);
            int oy = MathUtils.clamp(Math.round(cy + MathUtils.sin(angle) * dist), -limY, limY);
            spawnUserAt(ox, oy);
        }
    }

    // ================= Objective text =================

    private void ensureHud() {
        if (objectiveLabel != null || Game.inGameUIStage == null || skin == null) return;
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(0f, 0f, 0.08f, 0.75f);
        pm.fill();
        hudTex = new Texture(pm);
        pm.dispose();

        Label.LabelStyle style = new Label.LabelStyle(skin.get("default", Label.LabelStyle.class));
        style.background = new TextureRegionDrawable(new TextureRegion(hudTex));
        objectiveLabel = new Label("", style);
        objectiveLabel.setWrap(true);
        objectiveLabel.setAlignment(Align.center);
        objectiveLabel.setTouchable(Touchable.disabled);
        objectiveLabel.setVisible(false);
        Game.inGameUIStage.addActor(objectiveLabel);
    }

    private void removeHud() {
        if (objectiveLabel != null) {
            objectiveLabel.remove();
            objectiveLabel = null;
        }
        if (hudTex != null) {
            hudTex.dispose();
            hudTex = null;
        }
    }

    private void setObjective(String text) {
        if (objectiveLabel == null) return;
        if (text == null || text.isEmpty()) {
            objectiveLabel.setVisible(false);
            return;
        }
        objectiveLabel.setText("OBJECTIVE: " + text + "     [TAB: skip]");
        objectiveLabel.setVisible(true);
        layoutHud();
    }

    private void layoutHud() {
        if (objectiveLabel == null || !objectiveLabel.isVisible() || Game.inGameUIStage == null) return;
        float w = Game.inGameUIStage.getWidth() * 0.7f;
        objectiveLabel.setWidth(w);
        objectiveLabel.setHeight(objectiveLabel.getPrefHeight() + 20f);
        objectiveLabel.setPosition((Game.inGameUIStage.getWidth() - w) / 2f,
                Game.inGameUIStage.getHeight() - objectiveLabel.getHeight() - 24f);
    }
}
