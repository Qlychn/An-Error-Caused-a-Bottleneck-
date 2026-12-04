package scripts.control;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;

public class StagePauseController {

    public interface StagePauseCallbacks {
        void onOpenOptions();
        void onExitConfirmed();
    }

    private final Stage uiStage;
    private final StagePauseCallbacks callbacks;
    private final Skin skin;
    private final boolean ownsSkin;

    private boolean paused = false;
    private final Table rootTable;
    private final Table pauseMenuTable;
    private final Table confirmExitTable;
    private Texture dimTexture;
    private Image dimActor;
    private boolean externalOverlay = false;

    public StagePauseController(Stage uiStage, StagePauseCallbacks callbacks) {
        this(uiStage, new Skin(Gdx.files.internal("src/assets/skin/skin.json")), true, callbacks);
    }

    public StagePauseController(Stage uiStage, Skin skin, StagePauseCallbacks callbacks) {
        this(uiStage, skin, false, callbacks);
    }

    private StagePauseController(Stage uiStage, Skin skin, boolean ownsSkin, StagePauseCallbacks callbacks) {
        this.uiStage = uiStage;
        this.skin = skin;
        this.ownsSkin = ownsSkin;
        this.callbacks = callbacks;

        this.rootTable = new Table();
        this.rootTable.setFillParent(true);
        this.rootTable.setVisible(false);
        this.rootTable.setTouchable(Touchable.enabled);

        // Full-screen dark backdrop so the world/UI behind the pause menu is dimmed.
        // Separate actor (touchable disabled) so it never blocks the menu buttons.
        dimTexture = makeDimTexture();
        this.dimActor = new Image(new TextureRegionDrawable(dimTexture));
        this.dimActor.setFillParent(true);
        this.dimActor.setTouchable(Touchable.disabled);
        this.dimActor.setVisible(false);

        this.pauseMenuTable = buildPauseMenuTable();
        this.confirmExitTable = buildConfirmExitTable();
        this.confirmExitTable.setVisible(false);

        this.rootTable.add(this.pauseMenuTable).center();
        this.uiStage.addActor(this.dimActor);
        this.uiStage.addActor(this.rootTable);
        this.uiStage.addActor(this.confirmExitTable);
    }

    private static Texture makeDimTexture() {
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(0f, 0f, 0f, 0.7f);
        pm.fill();
        Texture t = new Texture(pm);
        pm.dispose();
        return t;
    }

    // Pause menu using MainMenuUI's skin and Table style: Options, Continue, Exit
    private Table buildPauseMenuTable() {
        Table table = new Table();
        table.align(Align.center);

        if (skin.has("default", Label.LabelStyle.class)) {
            Label title = new Label("Paused", skin);
            title.setAlignment(Align.center);
            table.add(title).padBottom(15);
            table.row();
        }

        TextButton optionsButton = new TextButton("Options", skin);
        TextButton continueButton = new TextButton("Continue", skin);
        TextButton exitButton = new TextButton("Exit", skin);

        optionsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (callbacks != null) {
                    callbacks.onOpenOptions();
                }
            }
        });

        continueButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                setPaused(false);
            }
        });

        exitButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                pauseMenuTable.setVisible(false);
                confirmExitTable.setVisible(true);
                confirmExitTable.toFront();
            }
        });

        table.add(optionsButton).width(360).height(90).pad(8);
        table.row();
        table.add(continueButton).width(360).height(90).pad(8);
        table.row();
        table.add(exitButton).width(360).height(90).pad(8);
        return table;
    }

    private Table buildConfirmExitTable() {
        Table table = new Table();
        table.setFillParent(true);
        table.align(Align.center);

        if (skin.has("default", Label.LabelStyle.class)) {
            Label prompt = new Label("Exit stage?", skin);
            prompt.setAlignment(Align.center);
            table.add(prompt).colspan(2).padBottom(15);
            table.row();
        }

        TextButton yesButton = new TextButton("Exit", skin);
        TextButton cancelButton = new TextButton("Continue", skin);

        yesButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                setPaused(false);
                if (callbacks != null) {
                    callbacks.onExitConfirmed();
                }
            }
        });

        cancelButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                confirmExitTable.setVisible(false);
                pauseMenuTable.setVisible(true);
                rootTable.toFront();
            }
        });

        table.add(yesButton).width(170).height(80).pad(8);
        table.add(cancelButton).width(170).height(80).pad(8);
        return table;
    }

    public void update(float dt) {
        if (paused && !externalOverlay) {
            if (confirmExitTable.isVisible()) {
                confirmExitTable.toFront();
            } else {
                rootTable.toFront();
            }
        }
    }

    /** True while another screen (e.g. Options) is on top; keeps the pause menu from re-fronting over it. */
    public void setExternalOverlay(boolean external) {
        this.externalOverlay = external;
        if (external) {
            // Push the pause menu behind whatever was just added on top.
            rootTable.toBack();
            if (dimActor != null) dimActor.toBack();
        } else if (paused) {
            rootTable.toFront();
        }
    }

    public boolean isPaused() {
        return paused;
    }

    public void togglePaused() {
        setPaused(!paused);
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
        this.rootTable.setVisible(paused);
        this.pauseMenuTable.setVisible(paused);
        this.confirmExitTable.setVisible(false);
        if (dimActor != null) dimActor.setVisible(paused);
        if (paused) {
            this.rootTable.toFront();
        }
    }

    public Actor getRootActor() {
        return rootTable;
    }

    public void dispose() {
        rootTable.remove();
        confirmExitTable.remove();
        if (dimTexture != null) {
            dimTexture.dispose();
            dimTexture = null;
        }
        if (ownsSkin && skin != null) {
            skin.dispose();
        }
    }
}