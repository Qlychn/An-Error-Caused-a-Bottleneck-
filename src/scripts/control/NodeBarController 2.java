package scripts.control;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import java.util.function.Supplier;
import scripts.builders.GameStage;
import scripts.game.Game;
import scripts.game.gameObjects.Node.Node;
import scripts.game.gameObjects.Node.OffboardingNode;
import scripts.game.gameObjects.Node.OnboardingNode;

/**
 * Bottom node bar with drag and drop placement.
 *
 * Press a slot and drag: a ghost of the node follows the pointer, sized to the node's real
 * footprint in the world (so it scales with camera zoom) and snapped to the integer offset the
 * node will land on. Green means the drop will place it, red means it won't (outside stage
 * bounds). Releasing over the bar itself cancels the drag.
 *
 * Coordinates: Node.place(x, y, bound) takes an offset from the CENTRE OF THE WORLD
 * (Game.WORLD_WIDTH / 2, Game.WORLD_HEIGHT / 2) and rejects |x| > bound.x / 2 or |y| > bound.y / 2,
 * so the drop point is converted pointer -> world -> offset from world centre. Node.place needs
 * no changes for this.
 */
public class NodeBarController {

    private static final float SLIDE_TIME = 0.2f;
    private static final float DEFAULT_NODE_WORLD_SIZE = 300f; // Matches Node's default size
    private static final float BAR_GHOST_SIZE = 64f;           // Ghost size while still over the bar

    private static final Color GHOST_VALID = new Color(0.4f, 1f, 0.5f, 0.75f);
    private static final Color GHOST_INVALID = new Color(1f, 0.35f, 0.35f, 0.75f);
    private static final Color GHOST_OVER_BAR = new Color(1f, 1f, 1f, 0.6f);

    private static final Color ONBOARD_TINT = new Color(0.25f, 0.85f, 0.45f, 1f);
    private static final Color OFFBOARD_TINT = new Color(0.95f, 0.55f, 0.2f, 1f);
    private static final Color UNAVAILABLE_TINT = new Color(0.4f, 0.4f, 0.4f, 0.5f);

    private final Stage uiStage;
    private final OrthographicCamera worldCam;
    private final Supplier<GameStage> stageSupplier;

    private final Texture pixelTex;
    private final Texture placeholderTex;
    private final Texture onboardingTex;
    private final Texture offboardingTex;
    private final Texture validatorTex;
    private final BitmapFont font;
    private final Group barGroup;
    private final Label[] slotLabels = new Label[GameStage.NODE_BAR_SLOTS];
    private final Image[] slotIcons = new Image[GameStage.NODE_BAR_SLOTS];
    private final Image ghost;

    private final float openX;
    private final float openY = 12f;
    private final float closedY;
    private boolean open = false;
    private float animTimer = 0f; // 0..SLIDE_TIME

    private int draggingSlot = -1;
    private int dragPointer = -1;

    // Scratch objects (no per-frame allocation while dragging)
    private final Vector2 tmp = new Vector2();
    private final Vector2 tmpA = new Vector2();
    private final Vector2 tmpB = new Vector2();
    private final Vector3 tmp3 = new Vector3();

    // Builds 8-slot bottom node bar with slot 1 and 8 node previews
    public NodeBarController(Stage uiStage, OrthographicCamera worldCam, Supplier<GameStage> stageSupplier) {
        this.uiStage = uiStage;
        this.worldCam = worldCam;
        this.stageSupplier = stageSupplier;

        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        this.pixelTex = new Texture(pm);
        pm.dispose();

        this.placeholderTex = loadTextureIfExists("src/assets/placeholderNode.png");
        this.onboardingTex = loadTextureIfExists("src/assets/Onboarding.png");
        this.offboardingTex = loadTextureIfExists("src/assets/Offboarding.png");
        this.validatorTex = loadTextureIfExists("src/assets/Validate.png");

        this.font = new BitmapFont();
        this.font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);

        TextureRegionDrawable whiteDraw = new TextureRegionDrawable(new TextureRegion(pixelTex));

        float slotW = 110f;
        float slotH = 92f;
        float gap = 10f;
        float totalW = GameStage.NODE_BAR_SLOTS * slotW + (GameStage.NODE_BAR_SLOTS - 1) * gap;

        this.barGroup = new Group() {
            @Override
            public void act(float delta) {
                super.act(delta);
                stepAnimation(delta);
                guardDrag();
            }
        };
        this.barGroup.setSize(totalW + 20f, slotH + 20f);
        this.openX = (uiStage.getWidth() - this.barGroup.getWidth()) / 2f;
        this.closedY = -this.barGroup.getHeight() - 10f;
        this.barGroup.setPosition(this.openX, this.closedY);
        this.barGroup.setVisible(false);

        Image panelBg = new Image(whiteDraw);
        panelBg.setSize(this.barGroup.getWidth(), this.barGroup.getHeight());
        panelBg.setColor(0.1f, 0.1f, 0.14f, 0.9f);
        panelBg.setTouchable(Touchable.disabled);
        this.barGroup.addActor(panelBg);

        for (int i = 0; i < GameStage.NODE_BAR_SLOTS; i++) {
            final int slotIndex = i;
            Group slot = new Group();
            slot.setSize(slotW, slotH);
            slot.setPosition(10f + i * (slotW + gap), 10f);

            Image slotBg = new Image(whiteDraw);
            slotBg.setSize(slotW, slotH);
            slotBg.setColor(0.22f, 0.25f, 0.34f, 1f);
            slotBg.setTouchable(Touchable.disabled);
            slot.addActor(slotBg);

            if (slotIndex == GameStage.ONBOARDING_SLOT || slotIndex == GameStage.OFFBOARDING_SLOT
                    || slotIndex == GameStage.VALIDATOR_SLOT) {
                Image icon = new Image(drawableFor(slotIndex));
                icon.setSize(40f, 40f);
                icon.setPosition((slotW - 40f) / 2f, 38f);
                icon.setColor(availableTint(slotIndex));
                icon.setTouchable(Touchable.disabled);
                slotIcons[i] = icon;
                slot.addActor(icon);
            }

            Label lbl = new Label(slotText(slotIndex, null), new Label.LabelStyle(font, Color.WHITE));
            lbl.setFontScale(0.9f);
            lbl.setPosition(6f, 6f);
            lbl.setTouchable(Touchable.disabled);
            slotLabels[i] = lbl;
            slot.addActor(lbl);

            // InputListener (not ClickListener): gets touchDragged, and touch focus keeps
            // delivering drag/up events even after the pointer leaves the slot
            slot.addListener(new InputListener() {
                @Override
                public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                    if (button != 0 || draggingSlot != -1 || Game.isStagePaused()) return false;
                    GameStage st = stageSupplier.get();
                    if (st == null || !hasSlotNode(st, slotIndex)) return false;
                    beginDrag(slotIndex, pointer, event.getStageX(), event.getStageY());
                    return true;
                }

                @Override
                public void touchDragged(InputEvent event, float x, float y, int pointer) {
                    if (draggingSlot != slotIndex || pointer != dragPointer) return;
                    updateDrag(event.getStageX(), event.getStageY());
                }

                @Override
                public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
                    if (draggingSlot != slotIndex || pointer != dragPointer || button != 0) return;
                    int slotDropped = draggingSlot;
                    cancelDrag();
                    tryPlaceDraggedNode(slotDropped, event.getStageX(), event.getStageY());
                }
            });

            this.barGroup.addActor(slot);
        }

        this.ghost = new Image(whiteDraw);
        this.ghost.setTouchable(Touchable.disabled);
        this.ghost.setVisible(false);

        this.uiStage.addActor(this.barGroup);
        this.uiStage.addActor(this.ghost);
    }

    private Texture loadTextureIfExists(String path) {
        return Gdx.files.internal(path).exists() ? new Texture(Gdx.files.internal(path)) : null;
    }

    // Dedicated texture for the slot if there is one, otherwise the shared placeholder (may be null)
    private Texture textureFor(int slot) {
        Texture own = slot == GameStage.ONBOARDING_SLOT ? onboardingTex
                : slot == GameStage.OFFBOARDING_SLOT ? offboardingTex
                : slot == GameStage.VALIDATOR_SLOT ? validatorTex : null;
        return own != null ? own : placeholderTex;
    }

    private boolean hasOwnTexture(int slot) {
        return slot == GameStage.ONBOARDING_SLOT ? onboardingTex != null
                : slot == GameStage.OFFBOARDING_SLOT ? offboardingTex != null
                : slot == GameStage.VALIDATOR_SLOT ? validatorTex != null
                : false;
    }

    private TextureRegionDrawable drawableFor(int slot) {
        Texture tex = textureFor(slot);
        return new TextureRegionDrawable(new TextureRegion(tex != null ? tex : pixelTex));
    }

    // Slot colour when available; placeholder art is tinted per node type, real art is left alone
    private Color availableTint(int slot) {
        if (hasOwnTexture(slot)) return Color.WHITE;
        return slot == GameStage.ONBOARDING_SLOT ? ONBOARD_TINT : OFFBOARD_TINT;
    }

    private boolean hasSlotNode(GameStage stage, int slot) {
        if (slot == GameStage.ONBOARDING_SLOT) return stage.canPlaceNode("Onboarding");
        if (slot == GameStage.OFFBOARDING_SLOT) return stage.canPlaceNode("Offboarding");
        if (slot == GameStage.VALIDATOR_SLOT) return stage.canPlaceNode("Validator");
        return false;
    }

    private String slotText(int slot, GameStage stage) {
        if (slot == GameStage.ONBOARDING_SLOT) {
            int rem = stage != null ? stage.getRemainingNodeCount("Onboarding") : 1;
            return "Onboard x" + rem;
        }
        if (slot == GameStage.OFFBOARDING_SLOT) {
            int rem = stage != null ? stage.getRemainingNodeCount("Offboarding") : 1;
            return "Offboard x" + rem;
        }
        if (slot == GameStage.VALIDATOR_SLOT) {
            int rem = stage != null ? stage.getRemainingNodeCount("Validator") : 1;
            return "Validate x" + rem;
        }
        return "Slot " + (slot + 1);
    }

    // ------------------------------------------------------------------ drag and drop

    private void beginDrag(int slot, int pointer, float stageX, float stageY) {
        draggingSlot = slot;
        dragPointer = pointer;
        ghost.setDrawable(drawableFor(slot));
        ghost.setVisible(true);
        updateDrag(stageX, stageY);
    }

    // Ends the drag without placing anything
    private void cancelDrag() {
        draggingSlot = -1;
        dragPointer = -1;
        ghost.setVisible(false);
    }

    // Drops a drag that can no longer finish (stage paused or left mid-drag)
    private void guardDrag() {
        if (draggingSlot != -1 && (Game.isStagePaused() || stageSupplier.get() == null)) cancelDrag();
    }

    public boolean isDragging() {
        return draggingSlot != -1;
    }

    // Moves the ghost to the pointer and colours it by whether a drop here would place the node
    private void updateDrag(float stageX, float stageY) {
        GameStage stage = stageSupplier.get();
        if (stage == null) {
            cancelDrag();
            return;
        }
        ghost.toFront();

        if (isOverBar(stageX, stageY) || !stageToWorld(stageX, stageY, tmpA)) {
            ghost.setColor(GHOST_OVER_BAR);
            ghost.setBounds(stageX - BAR_GHOST_SIZE / 2f, stageY - BAR_GHOST_SIZE / 2f, BAR_GHOST_SIZE, BAR_GHOST_SIZE);
            return;
        }

        int ox = worldToOffsetX(tmpA.x);
        int oy = worldToOffsetY(tmpA.y);
        float cx = Game.WORLD_WIDTH / 2f + ox; // Where the node will actually sit after snapping
        float cy = Game.WORLD_HEIGHT / 2f + oy;
        float half = nodeWorldSize(stage, draggingSlot) / 2f;

        // Project the node's footprint to the UI stage so the ghost matches its on-screen size
        worldToStage(cx - half, cy - half, tmpA);
        worldToStage(cx + half, cy + half, tmpB);
        ghost.setBounds(Math.min(tmpA.x, tmpB.x), Math.min(tmpA.y, tmpB.y),
                Math.abs(tmpB.x - tmpA.x), Math.abs(tmpB.y - tmpA.y));
        ghost.setColor(canDropAt(stage, draggingSlot, ox, oy) ? GHOST_VALID : GHOST_INVALID);
    }

    // Converts drop point to an offset from world centre and places node
    private void tryPlaceDraggedNode(int slot, float stageX, float stageY) {
        GameStage stage = stageSupplier.get();
        if (stage == null || isOverBar(stageX, stageY)) return;
        if (!stageToWorld(stageX, stageY, tmpA)) return;

        int ox = worldToOffsetX(tmpA.x);
        int oy = worldToOffsetY(tmpA.y);

        Node node = createNode(slot, stage);
        if (node != null && stage.placeNodeInStage(node, ox, oy)) {
            node.setTexture(textureFor(slot)); // Node has no art of its own until given one
        }
        refreshSlots();
    }

    private Node createNode(int slot, GameStage stage) {
        if (slot == GameStage.ONBOARDING_SLOT) {
            OnboardingNode node = new OnboardingNode(0f, 0f, 1.5f, 1f, 0.9f, 10, OnboardingNode.DEFAULT_RANGE);
            node.setUserProvider(stage::getActiveUsers);
            return node;
        }
        if (slot == GameStage.OFFBOARDING_SLOT) {
            return new OffboardingNode(0f, 0f, 1f, 1.5f, 0.9f, 10);
        }
        if (slot == GameStage.VALIDATOR_SLOT) {
            return stage.createValidatorNode();
        }
        return null;
    }

    // Mirrors the checks in GameStage.placeNodeInStage / Node.place, for ghost colouring only
    private boolean canDropAt(GameStage stage, int slot, int ox, int oy) {
        Vector2 b = stage.getBounds();
        if (b == null || !hasSlotNode(stage, slot)) return false;
        return Math.abs(ox) <= b.x / 2f && Math.abs(oy) <= b.y / 2f;
    }

    private float nodeWorldSize(GameStage stage, int slot) {
        Node ref = slot == GameStage.ONBOARDING_SLOT ? stage.getOnboardingNode()
                : slot == GameStage.OFFBOARDING_SLOT ? stage.getOffboardingNode()
                : slot == GameStage.VALIDATOR_SLOT ? null : null;
        if (slot == GameStage.VALIDATOR_SLOT) return GameStage.NODE_WORLD_SIZE;
        return ref != null ? ref.getSize() : DEFAULT_NODE_WORLD_SIZE;
    }

    private boolean isOverBar(float stageX, float stageY) {
        return stageX >= barGroup.getX() && stageX <= barGroup.getRight() && stageY <= barGroup.getTop();
    }

    private int worldToOffsetX(float worldX) {
        return Math.round(worldX - Game.WORLD_WIDTH / 2f);
    }

    private int worldToOffsetY(float worldY) {
        return Math.round(worldY - Game.WORLD_HEIGHT / 2f);
    }

    // UI stage coords -> screen -> world, through the game viewport so letterboxing is handled
    private boolean stageToWorld(float stageX, float stageY, Vector2 out) {
        tmp.set(stageX, stageY);
        uiStage.stageToScreenCoordinates(tmp);
        tmp3.set(tmp.x, tmp.y, 0f);
        if (Game.gameViewport != null) Game.gameViewport.unproject(tmp3);
        else if (worldCam != null) worldCam.unproject(tmp3);
        else return false;
        out.set(tmp3.x, tmp3.y);
        return true;
    }

    // World -> screen -> UI stage coords (inverse of stageToWorld)
    private void worldToStage(float worldX, float worldY, Vector2 out) {
        tmp3.set(worldX, worldY, 0f);
        if (Game.gameViewport != null) Game.gameViewport.project(tmp3);
        else if (worldCam != null) worldCam.project(tmp3);
        // project() returns y-up; stage conversion wants y-down screen coords (same flip unproject applies)
        out.set(tmp3.x, Gdx.graphics.getHeight() - tmp3.y - 1f);
        uiStage.screenToStageCoordinates(out);
    }

    // ------------------------------------------------------------------ bar animation / state

    // Coordinate lerp along Y over SLIDE_TIME
    private void stepAnimation(float dt) {
        float clampedDt = Math.max(0f, Math.min(dt, 0.1f));
        animTimer += open ? clampedDt : -clampedDt;
        if (animTimer < 0f) animTimer = 0f;
        if (animTimer > SLIDE_TIME) animTimer = SLIDE_TIME;

        float t = Interpolation.smooth.apply(animTimer / SLIDE_TIME);
        float y = closedY + (openY - closedY) * t;
        barGroup.setPosition(openX, y);
        barGroup.setVisible(open || animTimer > 0f);
        refreshSlots();
    }

    // The slide animation runs from the bar's own act(), so this only refreshes slot text/icons.
    // Safe to call every frame from a host, it will not double-step the animation.
    public void update(float dt) {
        refreshSlots();
    }

    // Updates slot text and icon visibility
    public void refreshSlots() {
        GameStage stage = stageSupplier.get();
        for (int i = 0; i < slotLabels.length; i++) {
            slotLabels[i].setText(slotText(i, stage));
            if (slotIcons[i] != null) {
                boolean available = stage != null && hasSlotNode(stage, i);
                slotIcons[i].setColor(available ? availableTint(i) : UNAVAILABLE_TINT);
            }
        }
    }

    public void setOpen(boolean open) {
        if (open && !this.open) {
            animTimer = 0f;
            barGroup.setPosition(openX, closedY);
        }
        if (!open) cancelDrag();
        this.open = open;
        if (open) {
            barGroup.setVisible(true);
            barGroup.toFront();
        }
    }

    public void setVisible(boolean visible) {
        setOpen(visible);
    }

    // Placed nodes borrow these textures, so dispose only after the stage's nodes are gone
    public void dispose() {
        cancelDrag();
        ghost.remove();
        barGroup.remove();
        pixelTex.dispose();
        if (placeholderTex != null) placeholderTex.dispose();
        if (onboardingTex != null) onboardingTex.dispose();
        if (offboardingTex != null) offboardingTex.dispose();
        if (validatorTex != null) validatorTex.dispose();
        font.dispose();
    }
}