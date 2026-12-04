package scripts.control;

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
    private GameStage tutorial, stage1, stage2, practice, stage3, sandbox;

    Skin skin;

    public StageSelectUI(Stage stage, Skin skin, MainMenuUI mainMenu) {
        this.uiStage = stage;
        this.skin = skin;
        this.mainMenu = mainMenu;

        initStageSelect();
    }

    public void initStageSelect(){

        tutorial = new scripts.stages.TutorialStage(skin);
        stage1 = new scripts.stages.testStage1(skin);
        stage2 = new scripts.stages.Stage2(skin);
        practice = new scripts.stages.RouterValidatorPractice(skin);
        stage3 = new scripts.stages.Stage3(skin);
        sandbox = new scripts.stages.SandboxStage(skin);

        tutorial.getButton().addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                Game.openStage(tutorial);
            }
        });

        stage1.getButton().addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                Game.openStage(stage1);
            }
        });

        stage2.getButton().addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                Game.openStage(stage2);
            }
        });

        practice.getButton().addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                Game.openStage(practice);
            }
        });

        stage3.getButton().addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                Game.openStage(stage3);
            }
        });

        sandbox.getButton().addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                Game.openStage(sandbox);
            }
        });

        stageSelectTable = new Table();
        stageSelectTable.align(Align.right);
        stageSelectTable.add(tutorial.getButton()).width(760).height(95).pad(12);
        stageSelectTable.row();
        stageSelectTable.add(stage1.getButton()).width(760).height(95).pad(12);
        stageSelectTable.row();
        stageSelectTable.add(stage2.getButton()).width(760).height(95).pad(12);
        stageSelectTable.row();
        stageSelectTable.add(practice.getButton()).width(760).height(95).pad(12);
        stageSelectTable.row();
        stageSelectTable.add(stage3.getButton()).width(760).height(95).pad(12);
        stageSelectTable.row();
        stageSelectTable.add(sandbox.getButton()).width(760).height(95).pad(12);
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