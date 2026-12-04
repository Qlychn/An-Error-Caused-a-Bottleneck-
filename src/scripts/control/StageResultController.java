package scripts.control;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;

import scripts.builders.GameStage;

// Screen shown when a stage ends: how the run went (time, score) with Restart and Stage Select buttons.
public class StageResultController {

    public interface Callbacks {
        void onRestart();
        void onExitToStageSelect();
    }

    private final Stage uiStage;
    private final Callbacks callbacks;
    private final Skin skin;
    private final Texture dimTex;
    private final Table rootTable;
    private final Label titleLabel, timeLabel, scoreLabel, highScoreLabel, newHighLabel;
    private boolean showing = false;

    public StageResultController(Stage uiStage, Callbacks callbacks) {
        this.uiStage = uiStage;
        this.callbacks = callbacks;
        this.skin = new Skin(Gdx.files.internal("src/assets/skin/skin.json"));

        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        dimTex = new Texture(pm);
        pm.dispose();

        titleLabel = new Label("", skin);
        titleLabel.setFontScale(1.6f);
        titleLabel.setAlignment(Align.center);
        timeLabel = new Label("", skin);
        scoreLabel = new Label("", skin);
        highScoreLabel = new Label("", skin);
        newHighLabel = new Label("New high score!", skin);
        newHighLabel.setColor(Color.GOLD);

        TextButton restartButton = new TextButton("Restart", skin);
        TextButton exitButton = new TextButton("Stage Select", skin);
        restartButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (callbacks != null) callbacks.onRestart();
            }
        });
        exitButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (callbacks != null) callbacks.onExitToStageSelect();
            }
        });

        Table panel = new Table();
        panel.align(Align.center);
        panel.add(titleLabel).padBottom(25).row();
        panel.add(timeLabel).pad(4).row();
        panel.add(scoreLabel).pad(4).row();
        panel.add(highScoreLabel).pad(4).row();
        panel.add(newHighLabel).pad(4).row();
        panel.add(restartButton).width(360).height(90).padTop(25).pad(8).row();
        panel.add(exitButton).width(360).height(90).pad(8);

        rootTable = new Table();
        rootTable.setFillParent(true);
        rootTable.setBackground(new TextureRegionDrawable(new TextureRegion(dimTex)).tint(new Color(0f, 0f, 0f, 0.7f)));
        rootTable.setTouchable(Touchable.enabled); // swallows clicks so nothing behind it can be used
        rootTable.align(Align.center);
        rootTable.add(panel);
        rootTable.setVisible(false);
        uiStage.addActor(rootTable);
    }

    // Fills in the results of the stage that just ended and shows the screen
    public void show(GameStage stage) {
        if (stage == null) return;
        boolean win = stage.wasLastRunCleared();
        titleLabel.setText(win ? "Stage Cleared!" : "Time's Up!");
        titleLabel.setColor(win ? Color.GOLD : new Color(1f, 0.45f, 0.45f, 1f));
        timeLabel.setText("Time: " + GameStage.formatTime(stage.getLastRunTime()));
        scoreLabel.setText("Score: " + String.format("%,d", stage.getLastRunScore()));
        highScoreLabel.setText("High score: " + String.format("%,d", stage.getHighScore()));
        newHighLabel.setVisible(stage.wasLastRunNewHighScore());
        showing = true;
        rootTable.setVisible(true);
        rootTable.toFront();
    }

    public void hide() {
        showing = false;
        rootTable.setVisible(false);
    }

    public boolean isShowing() {
        return showing;
    }

    // Keeps the screen on top of the HUD
    public void update() {
        if (showing) rootTable.toFront();
    }

    public void dispose() {
        rootTable.remove();
        dimTex.dispose();
        skin.dispose();
    }
}
