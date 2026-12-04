package scripts.game;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import scripts.builders.GameStage;
import scripts.control.CamControls;
import scripts.control.InGameUI;
import scripts.control.InputHandler;
import scripts.control.MainMenuUI;
import scripts.control.StagePauseController;
import scripts.control.StageResultController;
import scripts.game.gameObjects.Node.Node;
import scripts.game.gameObjects.ParallaxGrid;
import scripts.game.gameObjects.User;
import scripts.stages.MenuDemoStage;
import scripts.stages.SandboxStage;

public class Game implements ApplicationListener {

    private static Game instance;

    private SpriteBatch batch;
    private BitmapFont font;
    private OrthographicCamera playCamera;
    private OrthographicCamera uiCamera;

    private User playerUser;
    public static MainMenuUI mainMenu;
    public static InGameUI inGameUI;
    public static InputHandler inputHandler;
    public static InputMultiplexer multiplexer;

    public static ExtendViewport gameViewport;
    public static ExtendViewport mainMenuViewport;
    public static ExtendViewport inGameUIViewport;

    public static Stage mainMenuUIStage;
    public static Stage inGameUIStage;

    private Texture node;
    private Texture gradientPixel;           // 1x1 white pixel used to draw the menu gradient
    private final float[] gradientVerts = new float[20];
    private ParallaxGrid grid;
    private final Vector2 cursorWorld = new Vector2();
    private StagePauseController pauseController;
    private StageResultController resultController; // victory / results screen
    private GameStage activeStage; // Active stage while in-game
    private GameStage menuDemoStage; // Self-running background demo shown on the main menu

    private Node testNode, testNode2;
    private User testUser1, testUser2;
    private final Vector2 testClick = new Vector2();
    private TextButton exit;

    public static int[] gameResolution = {1920, 1080};
    public static float baseGameZoom = 3f;
    public static final int WORLD_WIDTH = gameResolution[0] * 10;
    public static final int WORLD_HEIGHT = gameResolution[1] * 10;

    // Initializes cameras, viewports, UI, and pause controller
    @Override
    public void create() {
        instance = this;

        playCamera = new OrthographicCamera();
        uiCamera = new OrthographicCamera();

        gameViewport = new ExtendViewport(gameResolution[0], gameResolution[1], playCamera);
        mainMenuViewport = new ExtendViewport(gameResolution[0], gameResolution[1], uiCamera);
        inGameUIViewport = new ExtendViewport(gameResolution[0], gameResolution[1], uiCamera);

        playCamera.position.set(WORLD_WIDTH / 2f, WORLD_HEIGHT / 2f, 0f);
        playCamera.zoom = baseGameZoom;
        uiCamera.zoom = 1f;
        playCamera.update();

        batch = new SpriteBatch();
        grid = new ParallaxGrid();
        Pixmap gradientPm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        gradientPm.setColor(Color.WHITE);
        gradientPm.fill();
        gradientPixel = new Texture(gradientPm);
        gradientPm.dispose();
        font = new BitmapFont();
        font.getData().setScale(3f);

        mainMenuUIStage = new Stage(mainMenuViewport, batch);
        inGameUIStage = new Stage(inGameUIViewport, batch);

        inputHandler = new InputHandler();
        multiplexer = new InputMultiplexer();
        multiplexer.addProcessor(inGameUIStage);
        multiplexer.addProcessor(inputHandler);
        Gdx.input.setInputProcessor(multiplexer);

        node = new Texture("src/assets/placeholderNode.png");

        AudioManager.load();
        AudioManager.playMusic("main_menu");

        mainMenu = new MainMenuUI(mainMenuUIStage);
        inGameUI = new InGameUI(inGameUIStage, playCamera, () -> activeStage);
        inGameUI.setVisible(false);

        menuDemoStage = new MenuDemoStage(mainMenu.getSkin());
        menuDemoStage.startStage();

        pauseController = new StagePauseController(
                inGameUIStage,
                new StagePauseController.StagePauseCallbacks() {
                    @Override
                    public void onOpenOptions() {
                        mainMenu.loadOptionsMenu();
                    }

                    @Override
                    public void onExitConfirmed() {
                        leaveStage();
                    }
                }
        );

        resultController = new StageResultController(
                inGameUIStage,
                new StageResultController.Callbacks() {
                    @Override
                    public void onRestart() {
                        restartStage();
                    }

                    @Override
                    public void onExitToStageSelect() {
                        leaveStage(true);
                    }
                }
        );

        mainMenu.loadMainMenu();
    }

    // Opens stage and shows stage HUD
    public void enterStage(GameStage stage) {
        if (stage == null) return;
        activeStage = stage;
        mainMenu.unloadMainMenu();
        pauseController.setPaused(false);
        inGameUI.setVisible(true);
        stage.startStage();
        if (stage instanceof SandboxStage) {
            AudioManager.playMusic("sandbox");
        } else {
            AudioManager.playMusic("stage_bg");
        }
    }

    // Starts the active stage over from the beginning (used by the results screen)
    public void restartStage() {
        if (activeStage == null) return;
        resultController.hide();
        pauseController.setPaused(false);
        activeStage.startStage();
        inGameUI.refreshSlots();
    }

    // Exits stage and hides stage HUD (back to the main menu)
    public void leaveStage() {
        leaveStage(false);
    }

    // Exits stage; toStageSelect opens the stage list instead of the bare main menu
    public void leaveStage(boolean toStageSelect) {
        resultController.hide();
        pauseController.setPaused(false);
        inGameUI.setVisible(false);
        mainMenu.unloadOptionsMenu();
        if (activeStage != null) {
            activeStage.resetStageState();
            activeStage = null;
        }
        AudioManager.playMusic("main_menu");
        if (toStageSelect) mainMenu.loadStageSelectScreen();
        else mainMenu.loadMainMenu();
    }

    // Static entry point for menus: goes through enterStage so activeStage is set and the HUD shows
    public static void openStage(GameStage stage) {
        if (instance != null) instance.enterStage(stage);
    }

    public static GameStage getActiveStage() {
        return instance != null ? instance.activeStage : null;
    }

    public static boolean isStagePaused() {
        return instance != null && instance.pauseController != null && instance.pauseController.isPaused();
    }

    // True while the results screen is up (the stage is over; the pause menu and node controls are locked)
    public static boolean isResultShowing() {
        return instance != null && instance.resultController != null && instance.resultController.isShowing();
    }

    public static void setStagePaused(boolean paused) {
        if (isResultShowing()) return;
        if (instance != null && instance.activeStage != null && instance.pauseController != null) {
            instance.pauseController.setPaused(paused);
        }
    }

    // Updates viewport dimensions on window resize
    @Override
    public void resize(int width, int height) {
        gameViewport.update(width, height, false);
        mainMenuViewport.update(width, height, true);
        inGameUIViewport.update(width, height, true);
    }

    // Runs frame updates, world render, and UI stages
    @Override
    public void render() {
        float dt = Gdx.graphics.getDeltaTime();

        if (activeStage != null && !resultController.isShowing() && Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            if (inGameUI != null && inGameUI.isArmed()) {
                inGameUI.disarm(); // First ESC cancels a node that is being placed
            } else if (activeStage.isMoving()) {
                activeStage.cancelMove(); // ...or a node that is being moved
            } else {
                pauseController.togglePaused();
                if (!pauseController.isPaused()) mainMenu.unloadOptionsMenu(); // Don't leave Options open after unpausing
            }
        }

        Gdx.gl.glClearColor(0f, 0f, 0.05f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        AudioManager.update(dt);

        boolean paused = isStagePaused();
        if (activeStage != null && !paused) {
            activeStage.updateStage(dt);
            inputHandler.update(dt); // hold-to-move / hold-to-delete timers
        }
        if (activeStage != null && activeStage.isFinished() && !resultController.isShowing()) {
            resultController.show(activeStage); // the stage just ended
        }

        if (!paused && activeStage != null) { // camera is locked on the main menu
            CamControls.mainCamZoomHandler(playCamera, baseGameZoom);
            CamControls.mainCamPanHandler(playCamera, gameViewport);
        }

        gameViewport.apply();
        batch.setProjectionMatrix(playCamera.combined);

        if (activeStage != null) {
            batch.begin();
            grid.draw(batch, playCamera); // background first, behind nodes and users
            cursorWorld.set(Gdx.input.getX(), Gdx.input.getY());
            gameViewport.unproject(cursorWorld);
            activeStage.drawConnections(batch, playCamera, cursorWorld.x, cursorWorld.y); // behind the nodes
            for (Node placed : activeStage.getPlacedNodes()) {
                if (placed != null) placed.draw(batch);
            }
            activeStage.drawMoveGhost(batch, cursorWorld.x, cursorWorld.y); // node being repositioned
            inputHandler.drawHoldIndicator(batch, activeStage);
            for (User u : activeStage.getActiveUsers()) {
                if (u != null && !u.isPlaced()) {
                    u.draw(batch); // free users, including ones drifting toward a node
                }
            }
            activeStage.drawRouterOverlays(batch, playCamera, cursorWorld.x, cursorWorld.y); // router badges/menus on top of nodes
            activeStage.drawConnectionMenu(batch); // connection options render above everything else
            batch.end();
        } else if (menuDemoStage != null && !isStagePaused()) {
            // Self-running background demo behind the main menu — center the camera on the demo.
            menuDemoStage.updateStage(dt);
            float prevCamX = playCamera.position.x;
            float prevCamY = playCamera.position.y;
            float prevZoom = playCamera.zoom;
            // Demo nodes live around the world centre (stage offsets are added to it), so look there, not at (0, 0).
            playCamera.zoom = baseGameZoom;
            playCamera.position.set(WORLD_WIDTH / 2f, WORLD_HEIGHT / 2f, 0f);
            playCamera.update();
            batch.begin();
            grid.draw(batch, playCamera);
            menuDemoStage.drawConnections(batch, playCamera, 0f, 0f);
            for (Node placed : menuDemoStage.getPlacedNodes()) {
                if (placed != null) placed.draw(batch);
            }
            for (User u : menuDemoStage.getActiveUsers()) {
                if (u != null && !u.isPlaced()) {
                    u.draw(batch);
                }
            }
            batch.end();
            playCamera.position.set(prevCamX, prevCamY, 0f);
            playCamera.zoom = prevZoom;
            playCamera.update();
        }

        mainMenuViewport.apply();
        if (activeStage == null) drawMenuGradient(); // darken the left side so the menu text stays readable
        mainMenuUIStage.act(dt);
        mainMenuUIStage.draw();

        inGameUIViewport.apply();
        if (inGameUI != null) {
            inGameUI.update(dt);
        }
        if (pauseController != null) {
            // While the Options screen is open it must stay on top and keep input; tell the pause
            // menu not to re-front over it. When Options closes, the pause menu returns to front.
            pauseController.setExternalOverlay(mainMenu != null && mainMenu.isOptionsOpen());
            pauseController.update(dt);
        }
        if (resultController != null) {
            resultController.update(); // keep the results screen above the HUD
        }
        inGameUIStage.act(dt);
        inGameUIStage.draw();
    }

    // Dark-to-transparent gradients drawn between the demo and the menu UI so the text stays readable:
    // always on the left (main menu buttons), and on the right too while Options or Stage Select is open.
    private void drawMenuGradient() {
        if (gradientPixel == null) return;
        float w = mainMenuViewport.getWorldWidth(), h = mainMenuViewport.getWorldHeight();
        batch.setProjectionMatrix(uiCamera.combined);
        batch.begin();
        // Left (main menu buttons): shorter range
        float hold = w * MENU_GRADIENT_HOLD_FRAC, end = w * MENU_GRADIENT_END_FRAC;
        drawGradientQuad(0f, hold, h, GRADIENT_MAX_ALPHA, GRADIENT_MAX_ALPHA);
        drawGradientQuad(hold, end, h, GRADIENT_MAX_ALPHA, 0f);
        if (mainMenu != null && (mainMenu.isOptionsOpen() || mainMenu.isStageSelectOpen())) {
            // Right (Options / Stage Select): full range, reaching past the middle of the screen
            hold = w * GRADIENT_HOLD_FRAC;
            end = w * GRADIENT_END_FRAC;
            drawGradientQuad(w - hold, w, h, GRADIENT_MAX_ALPHA, GRADIENT_MAX_ALPHA);
            drawGradientQuad(w - end, w - hold, h, 0f, GRADIENT_MAX_ALPHA);
        }
        batch.end();
    }

    // Horizontal gradient quad from x0 (alpha a0) to x1 (alpha a1), full height
    private void drawGradientQuad(float x0, float x1, float h, float a0, float a1) {
        float c0 = new Color(0f, 0f, 0.05f, a0).toFloatBits();
        float c1 = new Color(0f, 0f, 0.05f, a1).toFloatBits();
        float[] v = gradientVerts;
        // bottom-left, top-left, top-right, bottom-right (x, y, color, u, v)
        v[0] = x0; v[1] = 0f; v[2] = c0; v[3] = 0f; v[4] = 0f;
        v[5] = x0; v[6] = h;  v[7] = c0; v[8] = 0f; v[9] = 0f;
        v[10] = x1; v[11] = h; v[12] = c1; v[13] = 0f; v[14] = 0f;
        v[15] = x1; v[16] = 0f; v[17] = c1; v[18] = 0f; v[19] = 0f;
        batch.draw(gradientPixel, v, 0, 20);
    }

    private static final float MENU_GRADIENT_HOLD_FRAC = 0.28f; // main menu (left): dark behind the buttons
    private static final float MENU_GRADIENT_END_FRAC = 0.45f;  // main menu (left): fade finishes here
    private static final float GRADIENT_HOLD_FRAC = 0.30f;  // fully dark this far in from the edge (behind the text)
    private static final float GRADIENT_END_FRAC = 0.62f;   // fade finishes here (past the middle of the screen)
    private static final float GRADIENT_MAX_ALPHA = 0.70f;  // opacity at the screen edge

    @Override
    public void pause() {
    }

    @Override
    public void resume() {
    }

    // Disposes textures, stages, and controllers
    @Override
    public void dispose() {
        if (inGameUI != null) inGameUI.dispose();
        if (pauseController != null) pauseController.dispose();
        if (resultController != null) resultController.dispose();
        if (grid != null) grid.dispose();
        if (gradientPixel != null) gradientPixel.dispose();
        if (batch != null) batch.dispose();
        if (font != null) font.dispose();
        if (node != null) node.dispose();
        if (playerUser != null) playerUser.dispose();
        if (testUser1 != null) testUser1.dispose();
        if (testUser2 != null) testUser2.dispose();
        Node.disposeUi();
        GameStage.disposeTextures();
        AudioManager.dispose();
        if (mainMenuUIStage != null) mainMenuUIStage.dispose();
        if (inGameUIStage != null) inGameUIStage.dispose();
    }
}