package scripts.control;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;

import scripts.builders.GameStage;
import scripts.game.Game;

public class StageSelectUI {
    private final Stage uiStage;
    private final MainMenuUI mainMenu;
    private Table stageSelectTable;
    private GameStage stage1, stage2, stage3;

    Skin skin;

    public StageSelectUI(Stage stage, Skin skin, MainMenuUI mainMenu) {
        this.uiStage = stage;
        this.skin = skin;
        this.mainMenu = mainMenu;

        initStageSelect();
    }

    public void initStageSelect(){

        stage1 = new GameStage(1, "Stage 1", 0, new Vector2(100, 100), new boolean[]{true, false}, skin);
        stage2 = new GameStage(2, "Stage 2", 5000, new Vector2(100, 100), new boolean[]{true, true}, skin);
        stage3 = new GameStage(3, "Stage 3", 80000, new Vector2(100, 100), new boolean[]{true, true}, skin);

        stage1.getButton().addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                mainMenu.unloadMainMenu();
                Game.inGameUI.hideInGameUI();
                stage1.startStage();
            }
        });

        stage2.getButton().addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                mainMenu.unloadMainMenu();
                Game.inGameUI.hideInGameUI();
                stage2.startStage();
            }
        });

        stage3.getButton().addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                mainMenu.unloadMainMenu();
                Game.inGameUI.hideInGameUI();
                stage3.startStage();
            }
        });

        stageSelectTable = new Table();
        stageSelectTable.align(Align.right);
        stageSelectTable.add(stage1.getButton()).width(500).height(70).pad(10);
        stageSelectTable.row();
        stageSelectTable.add(stage2.getButton()).width(500).height(70).pad(10);
        stageSelectTable.row();
        stageSelectTable.add(stage3.getButton()).width(500).height(70).pad(10);
        stageSelectTable.row();
        stageSelectTable.setFillParent(true);
    }

    public void loadStageSelect(){
        uiStage.addActor(stageSelectTable);
    }

    public void unloadStageSelect(){
        stageSelectTable.remove();
    }

    public boolean isLoaded(){
        return stageSelectTable.hasParent();
    }

    public void dispose(){
        GameStage.disposeTextures();
    }
}