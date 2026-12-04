package scripts.control;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;

import java.util.function.Supplier;

import scripts.builders.GameStage;
import scripts.game.Game;
import scripts.game.gameObjects.Node.Node;
import scripts.game.gameObjects.Node.TowerNode;

public class InGameUI {
    public static final int ONBOARDING_SLOT = 0; 
    public static final int ROUTER_SLOT = 1; 
    public static final int MONITOR_SLOT = 2; 
    public static final int VALIDATOR_SLOT = 3; 
    public static final int SERVICE_SLOT = 4; 
    public static final int TOWER_SLOT = 5; 
    public static final int EXTRACT_SLOT = 6;
    public static final int OFFBOARDING_SLOT = 7; 

    private static final float SLIDE_TIME = 0.2f;
    private static final float OPEN_Y = 0f;
    private static final float CLOSED_Y = -140f;
    private static final float BAR_TOP_Y = 110f;
    private static final float BAR_GHOST_SIZE = 64f;
    private static final float SLOT_ICON_MAX = 42f;
    private static final Color GHOST_VALID = new Color(0.4f, 1f, 0.5f, 0.75f);
    private static final Color GHOST_INVALID = new Color(1f, 0.35f, 0.35f, 0.75f);
    private static final Color GHOST_OVER_BAR = new Color(1f, 1f, 1f, 0.85f);

    public static boolean DEBUG_HOTKEYS = true;

    private static void log(String msg) {
        if (DEBUG_HOTKEYS) System.out.println("[Hotkey] " + msg);
    }

    public static final float NODE_WORLD_SIZE = GameStage.NODE_WORLD_SIZE;

    private static final int[] HOTKEY_CODES = {
            Input.Keys.NUM_1, Input.Keys.NUM_2, Input.Keys.NUM_3, Input.Keys.NUM_4,
            Input.Keys.Q, Input.Keys.W, Input.Keys.E, Input.Keys.R};
    private static final String[] HOTKEY_LABELS = {"1", "2", "3", "4", "Q", "W", "E", "R"};

    private final Stage inGameUIStage;
    private OrthographicCamera worldCam;
    private Supplier<GameStage> stageSupplier;

    private Table inGameUITable;
    private Table inGameUITableBGShowing;
    private Table inGameUITableBGHidden;
    private Table topBarTable;

    private Image inGameUIBG;
    private ImageButton inGameUIBGControlButtonDown;
    private ImageButton inGameUIBGControlButtonUp;

    private static final String WARNING_SKIN_PATH = "src/assets/skin/WarningButton.json";
    private Skin menuSkin;
    private Skin InGameUIButtinBarBG;
    private Skin inGameUIBGControlDown;
    private Skin inGameUIBGControlUp;
    private Skin warningSkin;
    boolean showing = false;

    private Texture uiPixelTex;
    private Texture onboardingTex;
    private Texture offboardingTex;
    private Texture routerTex;
    private Texture validatorTex;
    private Texture serviceTex;
    private Texture towerTex;
    private Texture monitorTex;
    private Texture extractTex;
    private Texture fallbackNodeTex;
    private BitmapFont uiFont;
    private TextButton pauseIconButton;

    private final Table[] slotTables = new Table[GameStage.NODE_BAR_SLOTS];
    private final Image[] slotIcons = new Image[GameStage.NODE_BAR_SLOTS];
    private final Cell<?>[] slotIconCells = new Cell<?>[GameStage.NODE_BAR_SLOTS];
    private final Label[] slotLabels = new Label[GameStage.NODE_BAR_SLOTS];
    private Image dragPreviewIcon;

    private float slideTimer = 0f;
    private int armedSlot = -1;
    private Drawable slotBgNormal;
    private Drawable slotBgArmed;
    private final Vector2 stagePointer = new Vector2();
    private Table hudTable;
    private Label timerLabel, scoreLabel;
    private Label tooFarLabel;
    private final Vector2 ghostA = new Vector2();
    private final Vector2 ghostB = new Vector2();
    private final Vector3 ghostV3 = new Vector3();

    public InGameUI(Stage stage) {
        this(stage, null, null);
    }

    public InGameUI(Stage stage, OrthographicCamera worldCam, Supplier<GameStage> stageSupplier) {
        this.inGameUIStage = stage;
        this.worldCam = worldCam;
        this.stageSupplier = stageSupplier;

        menuSkin = new Skin(Gdx.files.internal("src/assets/skin/skin.json"));
        InGameUIButtinBarBG = new Skin(Gdx.files.internal("src/assets/skin/InGameUIButtinBarBG.json"));
        inGameUIBGControlDown = new Skin(Gdx.files.internal("src/assets/skin/InGameUIBottomBarBGControlDown.json"));
        inGameUIBGControlUp = new Skin(Gdx.files.internal("src/assets/skin/InGameUIBottomBarBGControlUp.json"));
        if (Gdx.files.internal(WARNING_SKIN_PATH).exists()) {
            warningSkin = new Skin(Gdx.files.internal(WARNING_SKIN_PATH));
        } else {
            System.out.println("[InGameUI] " + WARNING_SKIN_PATH + " not found - nodes will show a plain red warning button.");
        }
        Node.setWarningSkin(warningSkin);
        BitmapFont projectFont = menuSkin.has("default-font", BitmapFont.class)
                ? menuSkin.getFont("default-font")
                : (menuSkin.has("default", Label.LabelStyle.class) ? menuSkin.get(Label.LabelStyle.class).font : null);
        Node.setFont(projectFont);

        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        uiPixelTex = new Texture(pm);
        pm.dispose();

        onboardingTex = loadTextureIfExists("src/assets/Onboarding.png");
        offboardingTex = loadTextureIfExists("src/assets/Offboarding.png");
        routerTex = loadTextureIfExists("src/assets/Router.png");
        validatorTex = loadTextureIfExists("src/assets/Validate.png");
        serviceTex = loadTextureIfExists("src/assets/Service.png");
        if (serviceTex == null) serviceTex = loadTextureIfExists("src/assets/ServiceNode.png");
        towerTex = loadTextureIfExists("src/assets/Tower.png");
        monitorTex = loadTextureIfExists("src/assets/Monitor.png");
        extractTex = loadTextureIfExists("src/assets/Extract.png");
        fallbackNodeTex = loadTextureIfExists("src/assets/placeholderNode.png");

        uiFont = new BitmapFont();
        uiFont.getRegion().getTexture().setFilter(TextureFilter.Linear, TextureFilter.Linear);

        initTopPauseButton();
        initBottomBar();
        initDragPreview();
    }

    private Texture loadTextureIfExists(String path) {
        return Gdx.files.internal(path).exists() ? new Texture(Gdx.files.internal(path)) : null;
    }

    private String nodeTypeForSlot(int slot) {
        return switch (slot) {
            case ONBOARDING_SLOT -> "Onboarding";
            case OFFBOARDING_SLOT -> "Offboarding";
            case ROUTER_SLOT -> "Router";
            case VALIDATOR_SLOT -> "Validator";
            case SERVICE_SLOT -> "ServiceNode";
            case TOWER_SLOT -> "Tower";
            case MONITOR_SLOT -> "Monitor";
            case EXTRACT_SLOT -> "ExtractNode";
            default -> null;
        };
    }

    private String shortLabelForSlot(int slot) {
        return switch (slot) {
            case ONBOARDING_SLOT -> "Onboard";
            case OFFBOARDING_SLOT -> "Offboard";
            case ROUTER_SLOT -> "Router";
            case VALIDATOR_SLOT -> "Validate";
            case SERVICE_SLOT -> "Service";
            case TOWER_SLOT -> "Tower";
            case MONITOR_SLOT -> "Monitor";
            case EXTRACT_SLOT -> "Extract";
            default -> "Slot " + (slot + 1);
        };
    }

    private boolean isNodeSlot(int slot) {
        return nodeTypeForSlot(slot) != null;
    }

    private TextureRegionDrawable getDrawableForSlot(int slot) {
        Texture tex = switch (slot) {
            case ONBOARDING_SLOT -> onboardingTex != null ? onboardingTex : fallbackNodeTex;
            case OFFBOARDING_SLOT -> offboardingTex != null ? offboardingTex : fallbackNodeTex;
            case ROUTER_SLOT -> routerTex != null ? routerTex : fallbackNodeTex;
            case VALIDATOR_SLOT -> validatorTex != null ? validatorTex : fallbackNodeTex;
            case SERVICE_SLOT -> serviceTex != null ? serviceTex : fallbackNodeTex;
            case TOWER_SLOT -> towerTex != null ? towerTex : fallbackNodeTex;
            case MONITOR_SLOT -> monitorTex != null ? monitorTex : fallbackNodeTex;
            case EXTRACT_SLOT -> extractTex != null ? extractTex : fallbackNodeTex;
            default -> null;
        };
        if (tex != null) return new TextureRegionDrawable(new TextureRegion(tex));
        return new TextureRegionDrawable(new TextureRegion(uiPixelTex));
    }

    private float[] fitAspect(Drawable d, float maxW, float maxH) {
        float dw = d != null ? d.getMinWidth() : 0f;
        float dh = d != null ? d.getMinHeight() : 0f;
        if (dw <= 0f || dh <= 0f) return new float[]{maxW, maxH};
        float scale = Math.min(maxW / dw, maxH / dh);
        return new float[]{Math.max(1f, dw * scale), Math.max(1f, dh * scale)};
    }

    private float[] ghostAspectDims(Drawable d, float baseW, float baseH) {
        float dw = d != null ? d.getMinWidth() : 0f;
        float dh = d != null ? d.getMinHeight() : 0f;
        if (dw <= 0f || dh <= 0f) return new float[]{baseW, baseH};
        float aspect = dw / dh;
        if (aspect < 1f) {
            return new float[]{baseW, baseW / aspect};
        } else if (aspect > 1f) {
            return new float[]{baseH * aspect, baseH};
        }
        return new float[]{baseW, baseH};
    }

    private void applySlotIconSize(int slot) {
        Cell<?> cell = slotIconCells[slot];
        Image icon = slotIcons[slot];
        if (cell == null || icon == null) return;
        float[] wh = fitAspect(icon.getDrawable(), SLOT_ICON_MAX, SLOT_ICON_MAX);
        cell.size(wh[0], wh[1]);
        if (slotTables[slot] != null) slotTables[slot].invalidateHierarchy();
    }

    public void setStageContext(OrthographicCamera worldCam, Supplier<GameStage> stageSupplier) {
        this.worldCam = worldCam;
        this.stageSupplier = stageSupplier;
        refreshSlots();
    }

    private void initTopPauseButton() {
        pauseIconButton = new TextButton("||", menuSkin);
        pauseIconButton.setVisible(true);
        pauseIconButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                Game.setStagePaused(!Game.isStagePaused());
            }
        });

        topBarTable = new Table();
        topBarTable.setFillParent(true);
        topBarTable.setTouchable(Touchable.childrenOnly);
        topBarTable.top().left();
        topBarTable.add(pauseIconButton).width(90).height(75).pad(15);
        inGameUIStage.addActor(topBarTable);

        timerLabel = new Label("0:00", menuSkin);
        timerLabel.setFontScale(1.4f);
        scoreLabel = new Label("Score: 0", menuSkin);
        scoreLabel.setFontScale(1.4f);

        hudTable = new Table();
        hudTable.setFillParent(true);
        hudTable.setTouchable(Touchable.disabled);
        hudTable.top().pad(15);
        hudTable.add().expandX().uniformX();
        hudTable.add(timerLabel).expandX().uniformX().center();
        hudTable.add(scoreLabel).expandX().uniformX().right();
        inGameUIStage.addActor(hudTable);
    }

    private void updateHud() {
        GameStage st = stageSupplier != null ? stageSupplier.get() : null;
        if (hudTable == null || st == null) return;
        int secs = (int) Math.ceil(Math.max(0f, st.getTimerDisplaySeconds()));
        timerLabel.setText(String.format("%d:%02d", secs / 60, secs % 60));
        scoreLabel.setText("Score: " + String.format("%,d", st.getScore()));
    }

    public void initBottomBar() {
        TextureRegionDrawable whiteDraw = new TextureRegionDrawable(new TextureRegion(uiPixelTex));
        slotBgNormal = whiteDraw.tint(new Color(0.18f, 0.2f, 0.28f, 0.9f));
        slotBgArmed = whiteDraw.tint(new Color(0.25f, 0.55f, 0.3f, 0.95f));

        inGameUIBGControlButtonDown = new ImageButton(inGameUIBGControlDown);
        inGameUIBGControlButtonUp = new ImageButton(inGameUIBGControlUp);
        inGameUIBG = new Image(InGameUIButtinBarBG.getDrawable("InGameUIBottomBarBG"));
        inGameUIBG.setTouchable(Touchable.disabled);

        inGameUITableBGHidden = new Table();
        inGameUITableBGHidden.bottom();
        inGameUITableBGHidden.add(inGameUIBGControlButtonUp).height(30).width(50);
        inGameUITableBGHidden.setFillParent(true);
        inGameUITableBGHidden.setTouchable(Touchable.childrenOnly);
        inGameUITableBGHidden.setDebug(false);

        inGameUITableBGShowing = new Table();
        inGameUITableBGShowing.bottom();
        inGameUITableBGShowing.add(inGameUIBGControlButtonDown).height(30).width(50);
        inGameUITableBGShowing.row();
        inGameUITableBGShowing.add(inGameUIBG).growX().height(100);
        inGameUITableBGShowing.setFillParent(true);
        inGameUITableBGShowing.setTouchable(Touchable.childrenOnly);
        inGameUITableBGShowing.setDebug(false);

        inGameUIBGControlButtonDown.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                hideInGameUI();
            }
        });

        inGameUIBGControlButtonUp.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                showInGameUI();
            }
        });

        inGameUITable = new Table();
        inGameUITable.align(Align.bottom);
        inGameUITable.setFillParent(true);
        inGameUITable.setTouchable(Touchable.childrenOnly);
        inGameUITable.setDebug(false);

        for (int i = 0; i < GameStage.NODE_BAR_SLOTS; i++) {
            final int slotIndex = i;
            final Label keyLbl = new Label(i < HOTKEY_LABELS.length ? HOTKEY_LABELS[i] : "", new Label.LabelStyle(uiFont, new Color(1f, 0.9f, 0.4f, 1f)));
            keyLbl.setFontScale(0.9f);
            keyLbl.setTouchable(Touchable.disabled);
            keyLbl.pack();
            Table slot = new Table() {
                @Override
                public void layout() {
                    super.layout();
                    keyLbl.setPosition(getWidth() - keyLbl.getWidth() - 5f, 3f);
                }
            };
            slot.addActor(keyLbl);
            slot.setBackground(slotBgNormal);
            slot.setTouchable(Touchable.enabled);

            if (isNodeSlot(slotIndex)) {
                Drawable d = getDrawableForSlot(slotIndex);
                Image icon = new Image(d);
                icon.setTouchable(Touchable.disabled);
                slotIcons[i] = icon;
                float[] wh = fitAspect(d, SLOT_ICON_MAX, SLOT_ICON_MAX);
                slotIconCells[i] = slot.add(icon).size(wh[0], wh[1]).padTop(3f);
                slot.row();
            }

            Label lbl = new Label(slotText(slotIndex, null), new Label.LabelStyle(uiFont, Color.WHITE));
            lbl.setFontScale(0.78f);
            lbl.setAlignment(Align.center);
            lbl.setTouchable(Touchable.disabled);
            slotLabels[i] = lbl;
            slot.add(lbl).padBottom(3f);

            slot.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    armSlot(slotIndex);
                }
            });

            slotTables[i] = slot;
            inGameUITable.add(slot).width(95).height(90).pad(0, 12, 3, 12);
        }

        inGameUITable.setPosition(0f, CLOSED_Y);
        inGameUITableBGShowing.setPosition(0f, CLOSED_Y);
    }

    private void initDragPreview() {
        dragPreviewIcon = new Image(new TextureRegionDrawable(new TextureRegion(uiPixelTex)));
        dragPreviewIcon.setSize(64f, 64f);
        dragPreviewIcon.setColor(1f, 1f, 1f, 0.85f);
        dragPreviewIcon.setTouchable(Touchable.disabled);
        dragPreviewIcon.setVisible(false);
        inGameUIStage.addActor(dragPreviewIcon);

        tooFarLabel = new Label("Too Far!", menuSkin);
        tooFarLabel.setColor(1f, 0.25f, 0.25f, 1f);
        tooFarLabel.setTouchable(Touchable.disabled);
        tooFarLabel.setVisible(false);
        inGameUIStage.addActor(tooFarLabel);
    }

    private void updateDragPreviewToScreen(int screenX, int screenY) {
        if (dragPreviewIcon == null) return;
        stagePointer.set(screenX, screenY);
        inGameUIStage.screenToStageCoordinates(stagePointer);
        float sx = stagePointer.x, sy = stagePointer.y;

        GameStage stage = stageSupplier != null ? stageSupplier.get() : null;
        if (stage == null || Game.gameViewport == null || armedSlot == -1 || sy <= barTop()) {
            if (tooFarLabel != null) tooFarLabel.setVisible(false);
            dragPreviewIcon.setColor(GHOST_OVER_BAR);
            float[] wh = fitAspect(dragPreviewIcon.getDrawable(), BAR_GHOST_SIZE, BAR_GHOST_SIZE);
            dragPreviewIcon.setBounds(sx - wh[0] / 2f, sy - wh[1] / 2f, wh[0], wh[1]);
            dragPreviewIcon.toFront();
            return;
        }

        ghostV3.set(screenX, screenY, 0f);
        Game.gameViewport.unproject(ghostV3);
        int ox = Math.round(ghostV3.x - Game.WORLD_WIDTH / 2f);
        int oy = Math.round(ghostV3.y - Game.WORLD_HEIGHT / 2f);
        float cx = Game.WORLD_WIDTH / 2f + ox;
        float cy = Game.WORLD_HEIGHT / 2f + oy;

        float nodeScale = (armedSlot == TOWER_SLOT) ? TowerNode.TOWER_DRAW_SCALE : 1f;
        float half = (NODE_WORLD_SIZE * nodeScale) / 2f;
        worldToStage(cx - half, cy - half, ghostA);
        worldToStage(cx + half, cy + half, ghostB);
        float boxLeft = Math.min(ghostA.x, ghostB.x);
        float boxBottom = Math.min(ghostA.y, ghostB.y);
        float boxW = Math.abs(ghostB.x - ghostA.x);
        float boxH = Math.abs(ghostB.y - ghostA.y);
        float[] wh = ghostAspectDims(dragPreviewIcon.getDrawable(), boxW, boxH);
        dragPreviewIcon.setBounds(
                boxLeft + (boxW - wh[0]) / 2f,
                boxBottom + (boxH - wh[1]) / 2f,
                wh[0],
                wh[1]);

        boolean valid = stage.isPlacementFree(NODE_WORLD_SIZE, ox, oy);
        dragPreviewIcon.setColor(valid ? GHOST_VALID : GHOST_INVALID);
        dragPreviewIcon.toFront();

        if (tooFarLabel != null) tooFarLabel.setVisible(false);
    }

    private void worldToStage(float worldX, float worldY, Vector2 out) {
        ghostV3.set(worldX, worldY, 0f);
        Game.gameViewport.project(ghostV3);
        out.set(ghostV3.x, Gdx.graphics.getHeight() - ghostV3.y - 1f);
        inGameUIStage.screenToStageCoordinates(out);
    }

    private void hideDragPreview() {
        if (tooFarLabel != null) tooFarLabel.setVisible(false);
        if (dragPreviewIcon != null) {
            dragPreviewIcon.setVisible(false);
        }
    }

    private boolean hasSlotNode(GameStage stage, int slot) {
        String type = nodeTypeForSlot(slot);
        return type != null && stage.canPlaceNode(type);
    }

    private String slotText(int slot, GameStage stage) {
        String type = nodeTypeForSlot(slot);
        if (type != null) {
            int rem = stage != null ? stage.getRemainingNodeCount(type) : 0;
            return shortLabelForSlot(slot) + " x" + rem;
        }
        return "Slot " + (slot + 1);
    }

    private float barTop() {
        return showing ? BAR_TOP_Y : 30f;
    }

    private Node createNodeForSlot(GameStage stage, int slot) {
        return switch (slot) {
            case ONBOARDING_SLOT -> stage.createOnboardingNode();
            case OFFBOARDING_SLOT -> stage.createOffboardingNode();
            case ROUTER_SLOT -> stage.createRouterNode();
            case VALIDATOR_SLOT -> stage.createValidatorNode();
            case SERVICE_SLOT -> stage.createServiceNode();
            case TOWER_SLOT -> stage.createTowerNode();
            case MONITOR_SLOT -> stage.createMonitorNode();
            case EXTRACT_SLOT -> stage.createExtractNode();
            default -> null;
        };
    }

    private boolean tryPlaceNode(int slot, int screenX, int screenY) {
        GameStage stage = stageSupplier != null ? stageSupplier.get() : null;
        if (stage == null || Game.gameViewport == null) return false;

        ghostV3.set(screenX, screenY, 0f);
        Game.gameViewport.unproject(ghostV3);
        int ox = Math.round(ghostV3.x - Game.WORLD_WIDTH / 2f);
        int oy = Math.round(ghostV3.y - Game.WORLD_HEIGHT / 2f);
        Vector2 bnd = stage.getBounds();
        log("unprojected world=(" + ghostV3.x + "," + ghostV3.y + ") -> offset=(" + ox + "," + oy + ") | allowed |x|<="
                + (bnd != null ? bnd.x / 2f : -1f) + " |y|<=" + (bnd != null ? bnd.y / 2f : -1f));

        Node created = createNodeForSlot(stage, slot);
        boolean placed = created != null && stage.placeNodeInStage(created, ox, oy);
        log(placed ? "PLACED node at offset (" + ox + "," + oy + "), size " + NODE_WORLD_SIZE
                : "NOT placed (out of bounds, overlaps another node, or no limit left) - see the [Stage]/[Place] line above");
        refreshSlots();
        return placed;
    }

    public static int slotForKey(int keycode) {
        for (int i = 0; i < HOTKEY_CODES.length; i++) {
            if (HOTKEY_CODES[i] == keycode) return i;
        }
        if (keycode >= Input.Keys.NUMPAD_1 && keycode <= Input.Keys.NUMPAD_4) return keycode - Input.Keys.NUMPAD_1;
        return -1;
    }

    public boolean isArmed() {
        return armedSlot != -1;
    }

    public void armSlot(int slot) {
        GameStage st = stageSupplier != null ? stageSupplier.get() : null;
        if (st == null) {
            log("slot " + (slot + 1) + " ignored: no active stage (stageSupplier "
                    + (stageSupplier == null ? "is null" : "returned null") + ")");
            return;
        }
        if (Game.isStagePaused()) {
            log("slot " + (slot + 1) + " ignored: stage is paused");
            return;
        }
        if (slot == armedSlot) {
            log("slot " + (slot + 1) + " pressed again -> cancelled");
            disarm();
            return;
        }
        if (!hasSlotNode(st, slot)) {
            log("slot " + (slot + 1) + " ignored: no node available or remaining count is 0");
            return;
        }
        armedSlot = slot;
        if (dragPreviewIcon != null) {
            dragPreviewIcon.setDrawable(getDrawableForSlot(slot));
            dragPreviewIcon.setVisible(true);
        }
        updateDragPreviewToScreen(Gdx.input.getX(), Gdx.input.getY());
        refreshSlots();
        log("ARMED slot " + (slot + 1) + " | ghost x=" + dragPreviewIcon.getX() + " y=" + dragPreviewIcon.getY()
                + " w=" + dragPreviewIcon.getWidth() + " h=" + dragPreviewIcon.getHeight()
                + " visible=" + dragPreviewIcon.isVisible() + " alpha=" + dragPreviewIcon.getColor().a
                + " | camZoom=" + (worldCam != null ? worldCam.zoom : -1f)
                + " | pointer(screen)=" + Gdx.input.getX() + "," + Gdx.input.getY());
    }

    public void disarm() {
        armedSlot = -1;
        hideDragPreview();
        refreshSlots();
    }

    public boolean placeArmedAt(int screenX, int screenY) {
        if (armedSlot == -1) return false;
        stagePointer.set(screenX, screenY);
        inGameUIStage.screenToStageCoordinates(stagePointer);
        log("click at screen(" + screenX + "," + screenY + ") stageY=" + stagePointer.y + " barTop=" + barTop());
        if (stagePointer.y <= barTop()) {
            log("click ignored: it landed on the bar area");
            return true;
        }
        if (tryPlaceNode(armedSlot, screenX, screenY)) disarm();
        return true;
    }

    public void refreshSlots() {
        GameStage stage = stageSupplier != null ? stageSupplier.get() : null;
        for (int i = 0; i < slotLabels.length; i++) {
            if (slotTables[i] != null) {
                slotTables[i].setBackground(i == armedSlot ? slotBgArmed : slotBgNormal);
            }
            if (slotLabels[i] != null) {
                slotLabels[i].setText(slotText(i, stage));
            }
            if (slotIcons[i] != null) {
                applySlotIconSize(i);
                boolean available = stage != null && hasSlotNode(stage, i);
                slotIcons[i].setColor(available ? Color.WHITE : new Color(0.5f, 0.5f, 0.5f, 0.5f));
            }
        }
    }

    public void update(float dt) {
        float clampedDt = Math.max(0f, Math.min(dt, 0.1f));
        slideTimer += showing ? clampedDt : -clampedDt;
        if (slideTimer < 0f) slideTimer = 0f;
        if (slideTimer > SLIDE_TIME) slideTimer = SLIDE_TIME;

        float t = Interpolation.smooth.apply(slideTimer / SLIDE_TIME);
        float y = CLOSED_Y + (OPEN_Y - CLOSED_Y) * t;
        inGameUITable.setY(y);
        inGameUITableBGShowing.setY(y);

        if (!showing && slideTimer <= 0f) {
            inGameUITable.remove();
            inGameUITableBGShowing.remove();
        }

        if (armedSlot != -1) {
            GameStage st = stageSupplier != null ? stageSupplier.get() : null;
            if (st == null || Game.isStagePaused()) disarm();
            else updateDragPreviewToScreen(Gdx.input.getX(), Gdx.input.getY());
        }

        refreshSlots();
        updateHud();
        if (hudTable != null) {
            inGameUIStage.addActor(hudTable);
            hudTable.toBack();
        }
        if (topBarTable != null) {
            inGameUIStage.addActor(topBarTable);
            topBarTable.toFront();
        }
        if (dragPreviewIcon != null && dragPreviewIcon.isVisible()) {
            dragPreviewIcon.toFront();
        }
    }

    public void setVisible(boolean visible) {
        if (!visible) disarm();
        if (topBarTable != null) {
            topBarTable.setVisible(visible);
        }
        if (hudTable != null) {
            hudTable.setVisible(visible);
        }
        if (pauseIconButton != null) {
            pauseIconButton.setVisible(visible);
        }
        if (visible) {
            showInGameUI();
        } else {
            hideAllInGameUI();
        }
    }

    public void showInGameUI() {
        Game.multiplexer.removeProcessor(inGameUIStage);
        Game.multiplexer.addProcessor(0, inGameUIStage);
        inGameUITableBGHidden.remove();
        inGameUITable.setY(CLOSED_Y);
        inGameUITableBGShowing.setY(CLOSED_Y);
        slideTimer = 0f;
        inGameUIStage.addActor(inGameUITableBGShowing);
        inGameUIStage.addActor(inGameUITable);
        if (dragPreviewIcon != null) {
            inGameUIStage.addActor(dragPreviewIcon);
        }
        if (topBarTable != null) {
            topBarTable.setVisible(true);
            inGameUIStage.addActor(topBarTable);
            topBarTable.toFront();
        }
        if (pauseIconButton != null) {
            pauseIconButton.setVisible(true);
        }
        showing = true;
    }

    public void hideInGameUI() {
        Game.multiplexer.removeProcessor(inGameUIStage);
        Game.multiplexer.addProcessor(0, inGameUIStage);
        inGameUIStage.addActor(inGameUITableBGHidden);
        if (topBarTable != null) {
            topBarTable.setVisible(true);
            inGameUIStage.addActor(topBarTable);
            topBarTable.toFront();
        }
        if (pauseIconButton != null) {
            pauseIconButton.setVisible(true);
        }
        showing = false;
    }

    public void hideAllInGameUI() {
        disarm();
        inGameUITable.remove();
        inGameUITableBGShowing.remove();
        inGameUITableBGHidden.remove();
        slideTimer = 0f;
        if (topBarTable != null) {
            topBarTable.setVisible(false);
        }
        if (pauseIconButton != null) {
            pauseIconButton.setVisible(false);
        }
        Game.multiplexer.removeProcessor(inGameUIStage);
        showing = false;
    }

    public boolean isLoaded() {
        return showing;
    }

    public void dispose() {
        if (dragPreviewIcon != null) dragPreviewIcon.remove();
        if (tooFarLabel != null) tooFarLabel.remove();
        if (topBarTable != null) topBarTable.remove();
        if (hudTable != null) hudTable.remove();
        if (uiPixelTex != null) uiPixelTex.dispose();
        if (onboardingTex != null) onboardingTex.dispose();
        if (offboardingTex != null) offboardingTex.dispose();
        if (routerTex != null) routerTex.dispose();
        if (validatorTex != null) validatorTex.dispose();
        if (serviceTex != null) serviceTex.dispose();
        if (towerTex != null) towerTex.dispose();
        if (monitorTex != null) monitorTex.dispose();
        if (extractTex != null) extractTex.dispose();
        if (fallbackNodeTex != null) fallbackNodeTex.dispose();
        if (uiFont != null) uiFont.dispose();
        if (menuSkin != null) menuSkin.dispose();
        if (warningSkin != null) warningSkin.dispose();
        if (InGameUIButtinBarBG != null) InGameUIButtinBarBG.dispose();
        if (inGameUIBGControlDown != null) inGameUIBGControlDown.dispose();
        if (inGameUIBGControlUp != null) inGameUIBGControlUp.dispose();
    }
}