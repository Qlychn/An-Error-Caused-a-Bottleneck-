package scripts.control;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;

import scripts.game.AudioManager;
import scripts.game.Game;
import scripts.game.GameSettings;

import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.Graphics.DisplayMode;
import com.badlogic.gdx.Graphics.Monitor;

public class MainMenuUI {
    private final Stage uiStage;
    private Table mainMenuTable;
    private Table optionsTable;
    private Table libraryTable;
    private LibraryUI libraryUI;
    boolean showing = true;
    private boolean paused = false;

    // Volumes live in GameSettings so the rest of the game (sounds, music) actually uses them
    private int masterVol = GameSettings.masterVolume;
    private int sfxVol = GameSettings.sfxVolume;
    private int musicVol = GameSettings.musicVolume;

    private SelectBox<String> monitorSelect;
    private TextButton title, startButton, libraryButton, optionsButton, exitButton;
    private TextButton masterVolButton, sfxVolButton, musicVolButton, windowedButton, fullScreenButton, backButton, giveUpButton;
    private TextButton errorsButton, usersButton, nodesButton, libraryBackButton;

    private StageSelectUI stageSelectUI;

    Skin skin;

    public MainMenuUI(Stage stage) {
        this.uiStage = stage;

        skin = new Skin(Gdx.files.internal("src/assets/skin/skin.json"));

        initOptionsMenu();
        initLibrary();
        stageSelectUI = new StageSelectUI(uiStage, skin, this);

        libraryUI = new LibraryUI(uiStage, skin, () -> {
            uiStage.addActor(mainMenuTable);
        });

        title = new TextButton("An Error caused a \nbottleneck 0^0", skin);
        startButton = new TextButton("Start", skin);
        libraryButton = new TextButton("Library", skin);
        optionsButton = new TextButton("Options", skin);
        exitButton = new TextButton("Exit", skin);

        startButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                unloadOptionsMenu();
                unloadLibrary();
                stageSelectUI.loadStageSelect();
            }
        });

        libraryButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                loadLibrary();
            }
        });

        optionsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                loadOptionsMenu();
            }
        });

        exitButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                Gdx.app.exit();
            }
        });

        mainMenuTable = new Table();
        mainMenuTable.align(Align.left);
        mainMenuTable.setFillParent(true);
        mainMenuTable.add(title).width(500).height(200).pad(10);
        mainMenuTable.row();
        mainMenuTable.add(startButton).width(500).height(140).pad(10);
        mainMenuTable.row();
        mainMenuTable.add(libraryButton).width(500).height(140).pad(10);
        mainMenuTable.row();
        mainMenuTable.add(optionsButton).width(500).height(140).pad(10);
        mainMenuTable.row();
        mainMenuTable.add(exitButton).width(500).height(140).pad(10);
    }

    public void initOptionsMenu() {
        Monitor[] monitors = Gdx.graphics.getMonitors();

        String[] monitorNames = new String[monitors.length];
        for (int i = 0; i < monitors.length; i++) {
            monitorNames[i] = (i + 1) + ": " + monitors[i].name;
        }

        monitorSelect = new SelectBox<String>(skin);
        monitorSelect.setItems(monitorNames);

        Monitor current = Gdx.graphics.getMonitor();
        for (int i = 0; i < monitors.length; i++) {
            if (monitors[i].virtualX == current.virtualX && monitors[i].virtualY == current.virtualY) {
                monitorSelect.setSelectedIndex(i);
                break;
            }
        }

        String masterVolText = String.valueOf(masterVol);
        String sfxVolText = String.valueOf(sfxVol);
        String musicVolTest = String.valueOf(musicVol);

        masterVolButton = new TextButton("Master (" + masterVolText + "%)", skin);
        sfxVolButton = new TextButton("SFX (" + sfxVolText + "%)", skin);
        musicVolButton = new TextButton("Music (" + musicVolTest + "%)", skin);

        Slider masterVolSlider = new Slider(0, 100, 1, false, skin);
        Slider sfxVolSlider = new Slider(0, 100, 1, false, skin);
        Slider musicVolSlider = new Slider(0, 100, 1, false, skin);

        masterVolSlider.setValue(masterVol);
        sfxVolSlider.setValue(sfxVol);
        musicVolSlider.setValue(musicVol);

        windowedButton = new TextButton("Windowed", skin);
        fullScreenButton = new TextButton("Fullscreen", skin);
        backButton = new TextButton("Back", skin);
        giveUpButton = new TextButton("Give Up", skin);

        monitorSelect.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                Monitor target = monitors[monitorSelect.getSelectedIndex()];
                DisplayMode mode = Gdx.graphics.getDisplayMode(target);

                if (Gdx.graphics.isFullscreen()) {
                    Gdx.graphics.setFullscreenMode(mode);
                } else {
                    int x = target.virtualX + (mode.width - Gdx.graphics.getWidth()) / 2;
                    int y = target.virtualY + (mode.height - Gdx.graphics.getHeight()) / 2;
                    ((Lwjgl3Graphics) Gdx.graphics).getWindow().setPosition(x, y);
                }
            }
        });

        masterVolSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                masterVol = (int) masterVolSlider.getValue();
                GameSettings.masterVolume = (byte) masterVol;
                AudioManager.updateMusicVolume();
                masterVolButton.setText("Master (" + masterVol + "%)");
            }
        });
        sfxVolSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                sfxVol = (int) sfxVolSlider.getValue();
                GameSettings.sfxVolume = (byte) sfxVol;
                sfxVolButton.setText("SFX (" + sfxVol + "%)");
            }
        });
        musicVolSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                musicVol = (int) musicVolSlider.getValue();
                GameSettings.musicVolume = (byte) musicVol;
                AudioManager.updateMusicVolume();
                musicVolButton.setText("Music (" + musicVol + "%)");
            }
        });
        if (Gdx.graphics.supportsDisplayModeChange()) {
            windowedButton.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    Gdx.graphics.setWindowedMode(1280, 720);
                }
            });
            fullScreenButton.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    Monitor currMonitor = Gdx.graphics.getMonitor();
                    DisplayMode displayMode = Gdx.graphics.getDisplayMode(currMonitor);
                    if (!Gdx.graphics.setFullscreenMode(displayMode)) {
                    }
                }
            });
        }

        backButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (paused) {
                    unpauseGame();
                } else {
                    unloadOptionsMenu();
                }
            }
        });

        giveUpButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                giveUpToStageSelect();
            }
        });

        optionsTable = new Table();
        optionsTable.align(Align.right);
        optionsTable.add(monitorSelect).width(600).height(60).pad(10).colspan(2);
        optionsTable.row();
        optionsTable.add(masterVolButton).width(200).height(100).pad(10);
        optionsTable.add(masterVolSlider).width(400).height(60).pad(10);
        optionsTable.row();
        optionsTable.add(sfxVolButton).width(200).height(100).pad(10);
        optionsTable.add(sfxVolSlider).width(400).height(60).pad(10);
        optionsTable.row();
        optionsTable.add(musicVolButton).width(200).height(100).pad(10);
        optionsTable.add(musicVolSlider).width(400).height(60).pad(10);
        optionsTable.row();
        optionsTable.add(windowedButton).width(300).height(100).pad(10);
        optionsTable.add(fullScreenButton).width(300).height(100).pad(10);
        optionsTable.row();
        optionsTable.add(backButton).width(300).height(100).pad(10);
        optionsTable.add(giveUpButton).width(300).height(100).pad(10);
        optionsTable.setFillParent(true);
    }

    public void pauseGame() {
        paused = true;
        showing = true;
        giveUpButton.setVisible(true);
        mainMenuTable.remove();
        libraryUI.unload();
        if (stageSelectUI != null) {
            stageSelectUI.unloadStageSelect();
        }
        Game.multiplexer.removeProcessor(Game.mainMenuUIStage);
        Game.multiplexer.addProcessor(0, Game.mainMenuUIStage);
        uiStage.addActor(optionsTable);
        optionsTable.toFront();
    }

    public void unpauseGame() {
        paused = false;
        showing = false;
        optionsTable.remove();
        Game.multiplexer.removeProcessor(Game.mainMenuUIStage);
        if (!Game.multiplexer.getProcessors().contains(Game.inputHandler, true)) {
            Game.multiplexer.addProcessor(Game.inputHandler);
        }
        if (Game.inGameUI != null) {
            Game.inGameUI.showInGameUI();
        }
    }

    public void giveUpToStageSelect() {
        paused = false;
        optionsTable.remove();
        mainMenuTable.remove();
        libraryUI.unload();
        if (Game.inGameUI != null) {
            Game.inGameUI.hideAllInGameUI();
        }
        Game.multiplexer.removeProcessor(Game.mainMenuUIStage);
        Game.multiplexer.addProcessor(0, Game.mainMenuUIStage);
        showing = true;
        if (stageSelectUI != null) {
            stageSelectUI.loadStageSelect();
            loadMainMenu();
        }
    }

    public boolean isPaused() {
        return paused;
    }

    // Opens options over active stage or menu
    public void loadOptionsMenu() {
        if (!paused) {
            giveUpButton.setVisible(false);
        }
        // During a stage (pause menu) Options goes on the in-game stage so it draws above the pause dim.
        // On the main menu it must stay on the menu stage: the in-game stage is removed from the input
        // multiplexer while the HUD is hidden, so anything added to it can't be clicked.
        boolean inStage = Game.getActiveStage() != null && Game.inGameUIStage != null;
        Stage top = inStage ? Game.inGameUIStage : uiStage;
        top.addActor(optionsTable);
        optionsTable.toFront();
        if (!paused && stageSelectUI != null) {
            stageSelectUI.unloadStageSelect();
        }
    }

    public void unloadOptionsMenu() {
        optionsTable.remove();
    }

    public boolean isStageSelectOpen() {
        return stageSelectUI != null && stageSelectUI.isLoaded();
    }

    public boolean isOptionsOpen() {
        return optionsTable.hasParent();
    }

    public void initLibrary() {
        errorsButton = new TextButton("Errors", skin);
        usersButton = new TextButton("Users", skin);
        nodesButton = new TextButton("Nodes", skin);
        libraryBackButton = new TextButton("Back", skin);

        libraryBackButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                unloadLibrary();
            }
        });

        libraryTable = new Table();
        libraryTable.align(Align.center);
        libraryTable.add(errorsButton).width(200).height(100).pad(10);
        libraryTable.add(usersButton).width(200).height(100).pad(10);
        libraryTable.add(nodesButton).width(200).height(100).pad(10);
        libraryTable.row();
        libraryTable.add(libraryBackButton).width(200).height(100).pad(10).colspan(3);
        libraryTable.setFillParent(true);
        libraryTable.setDebug(false);
    }

    public void unloadLibrary() {
        libraryUI.unload();
    }

    public void loadMainMenu() {
        paused = false;
        giveUpButton.setVisible(false);
        Game.multiplexer.removeProcessor(Game.mainMenuUIStage);
        Game.multiplexer.addProcessor(0, Game.mainMenuUIStage);
        uiStage.addActor(mainMenuTable);
        showing = true;
    }

    // Main menu with the stage list open (where a finished stage returns to)
    public void loadStageSelectScreen() {
        loadMainMenu();
        stageSelectUI.loadStageSelect();
    }

    public void loadLibrary() {
        paused = false;
        libraryUI.load();
        mainMenuTable.remove();
        optionsTable.remove();
        stageSelectUI.unloadStageSelect();
    }

    public void unloadMainMenu() {
        paused = false;
        Game.multiplexer.removeProcessor(Game.mainMenuUIStage);
        if (!Game.multiplexer.getProcessors().contains(Game.inputHandler, true)) {
            Game.multiplexer.addProcessor(Game.inputHandler);
        }
        mainMenuTable.remove();
        stageSelectUI.unloadStageSelect();
        optionsTable.remove();
        showing = false;
    }

    public boolean isLoaded() {
        return showing;
    }

    public void dispose() {
        stageSelectUI.dispose();
        skin.dispose();
        if (libraryUI != null) {
            libraryUI.dispose();
        }
    }

    public Skin getSkin() {
        return skin;
    }
}