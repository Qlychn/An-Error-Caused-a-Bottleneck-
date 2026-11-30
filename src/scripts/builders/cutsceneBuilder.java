package scripts.builders;
// most of these were done with the help of Gemini AI, but some were done with the help of the official libGDX wiki/documentation and gitHub
// and from copying how the MainMenuBuilder.java was done, since it is a similar builder class
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Label.LabelStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;

import scripts.game.Game;

class CutsceneBuilder {

    public static class DialogueStep {
        public final String speaker;
        public final String text;
        public final String bgPath;
        public final String portraitPath;

        public DialogueStep(String speaker, String text, String bgPath, String portraitPath) {
            this.speaker = speaker;
            this.text = text;
            this.bgPath = bgPath;
            this.portraitPath = portraitPath;
        }
    }

    public static class DialogueCutscene {
        private final Stage uiStage;
        private final Actor rootActor;
        private final Table inputTable;
        private final Image bgImage;
        private final Image portraitImage;
        private final Label speakerLabel;
        private final Label dialogueLabel;
        private final Array<DialogueStep> steps;
        private final Array<Texture> ownedTextures;
        private final Runnable onComplete;

        private boolean hadInputHandler = false;
        private int dialogueSequence = 0;
        private boolean active = false;

        private DialogueCutscene(
                Stage uiStage,
                Actor rootActor,
                Table inputTable,
                Image bgImage,
                Image portraitImage,
                Label speakerLabel,
                Label dialogueLabel,
                Array<DialogueStep> steps,
                Array<Texture> ownedTextures,
                Runnable onComplete) {
            this.uiStage = uiStage;
            this.rootActor = rootActor;
            this.inputTable = inputTable;
            this.bgImage = bgImage;
            this.portraitImage = portraitImage;
            this.speakerLabel = speakerLabel;
            this.dialogueLabel = dialogueLabel;
            this.steps = steps;
            this.ownedTextures = ownedTextures;
            this.onComplete = onComplete;
        }

        public void start() {
            if (steps.size == 0) {
                finish();
                return;
            }
            active = true;
            dialogueSequence = 0;

            if (Game.multiplexer != null) {
                hadInputHandler = Game.inputHandler != null
                        && Game.multiplexer.getProcessors().contains(Game.inputHandler, true);
                Game.multiplexer.removeProcessor(Game.inputHandler);
                if (!Game.multiplexer.getProcessors().contains(uiStage, true)) {
                    Game.multiplexer.addProcessor(0, uiStage);
                }
            }

            if (!rootActor.hasParent()) {
                uiStage.addActor(rootActor);
            }
            uiStage.setKeyboardFocus(inputTable);
            applyStep(steps.get(0));
        }

        public void nextStep() {
            if (!active) return;
            dialogueSequence++;
            if (dialogueSequence >= steps.size) {
                finish();
            } else {
                applyStep(steps.get(dialogueSequence));
            }
        }

        private void applyStep(DialogueStep step) {
            speakerLabel.setText(step.speaker != null ? step.speaker : "");
            dialogueLabel.setText(step.text != null ? step.text : "");

            if (step.bgPath != null) {
                Texture tex = loadTexture(step.bgPath);
                bgImage.setDrawable(new TextureRegionDrawable(new TextureRegion(tex)));
                bgImage.setVisible(true);
            }

            if (step.portraitPath != null) {
                Texture tex = loadTexture(step.portraitPath);
                portraitImage.setDrawable(new TextureRegionDrawable(new TextureRegion(tex)));
                portraitImage.setVisible(true);
            } else {
                portraitImage.setDrawable(null);
                portraitImage.setVisible(false);
            }
        }

        private Texture loadTexture(String path) {
            Texture tex = new Texture(Gdx.files.internal(path));
            ownedTextures.add(tex);
            return tex;
        }

        public void finish() {
            if (!active) return;
            active = false;
            rootActor.remove();
            dispose();

            if (Game.multiplexer != null) {
                Game.multiplexer.removeProcessor(uiStage);
                if (hadInputHandler && Game.inputHandler != null
                        && !Game.multiplexer.getProcessors().contains(Game.inputHandler, true)) {
                    Game.multiplexer.addProcessor(Game.inputHandler);
                }
            }

            if (onComplete != null) {
                onComplete.run();
            }
        }

        public boolean isActive() {
            return active;
        }

        public void dispose() {
            for (Texture tex : ownedTextures) {
                if (tex != null) tex.dispose();
            }
            ownedTextures.clear();
        }
    }

    private final Stage uiStage;
    private final BitmapFont font;
    private final Array<DialogueStep> steps = new Array<>();
    private String initialBgPath;
    private boolean skippable = true;
    private Runnable onComplete;

    public CutsceneBuilder(Stage uiStage, BitmapFont font) {
        this.uiStage = uiStage;
        this.font = font;
    }

    public CutsceneBuilder setInitialBackground(String path) {
        this.initialBgPath = path;
        return this;
    }

    public CutsceneBuilder setSkippable(boolean skippable) {
        this.skippable = skippable;
        return this;
    }

    public CutsceneBuilder addStep(String text) {
        steps.add(new DialogueStep("", text, null, null));
        return this;
    }

    public CutsceneBuilder addStep(String speaker, String text) {
        steps.add(new DialogueStep(speaker, text, null, null));
        return this;
    }

    public CutsceneBuilder addStep(String speaker, String text, String bgPath, String portraitPath) {
        steps.add(new DialogueStep(speaker, text, bgPath, portraitPath));
        return this;
    }

    public CutsceneBuilder onComplete(Runnable onComplete) {
        this.onComplete = onComplete;
        return this;
    }

    public DialogueCutscene build() {
        Array<Texture> ownedTextures = new Array<>();

        LabelStyle speakerStyle = new LabelStyle(font, Color.CYAN);
        LabelStyle textStyle = new LabelStyle(font, Color.WHITE);
        TextButtonStyle skipStyle = new TextButtonStyle();
        skipStyle.font = font;

        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(0f, 0f, 0.08f, 0.88f);
        pixmap.fill();
        Texture boxTex = new Texture(pixmap);
        pixmap.dispose();
        ownedTextures.add(boxTex);

        Image bgImage = new Image();
        bgImage.setVisible(false);
        if (initialBgPath != null) {
            Texture bgTex = new Texture(Gdx.files.internal(initialBgPath));
            ownedTextures.add(bgTex);
            bgImage.setDrawable(new TextureRegionDrawable(new TextureRegion(bgTex)));
            bgImage.setVisible(true);
        }

        Image portraitImage = new Image();
        portraitImage.setVisible(false);

        Label speakerLabel = new Label("", speakerStyle);
        speakerLabel.setAlignment(Align.topLeft);

        Label dialogueLabel = new Label("", textStyle);
        dialogueLabel.setWrap(true);
        dialogueLabel.setAlignment(Align.topLeft);

        // Right side inside box: Speaker header above dialogue lines
        Table textColumn = new Table();
        textColumn.top().left();
        textColumn.add(speakerLabel).left().padBottom(12).row();
        textColumn.add(dialogueLabel).grow().top().left();

        // Dialogue box: Square portrait on left, speaker + text on right
        Table dialogueBox = new Table();
        dialogueBox.setBackground(new TextureRegionDrawable(new TextureRegion(boxTex)));
        dialogueBox.pad(25);
        dialogueBox.add(portraitImage).size(250, 210).left().padRight(25);
        dialogueBox.add(textColumn).grow().top().left();

        TextButton skipButton = new TextButton("Skip >>", skipStyle);
        skipButton.setVisible(skippable);

        Table foregroundTable = new Table();
        foregroundTable.setFillParent(true);
        foregroundTable.add(skipButton).top().right().pad(20).expandY().row();
        foregroundTable.add(dialogueBox).growX().height(265).pad(30).bottom();

        Stack stack = new Stack();
        stack.setFillParent(true);
        stack.add(bgImage);
        stack.add(foregroundTable);

        DialogueCutscene cutscene = new DialogueCutscene(
                uiStage, stack, foregroundTable, bgImage, portraitImage,
                speakerLabel, dialogueLabel, steps, ownedTextures, onComplete
        );

        skipButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                cutscene.finish();
            }
        });

        foregroundTable.addListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                if (button == Input.Buttons.LEFT || button == Input.Buttons.RIGHT) {
                    cutscene.nextStep();
                    return true;
                }
                return false;
            }

            @Override
            public boolean keyDown(InputEvent event, int keycode) {
                if (keycode == Input.Keys.SPACE || keycode == Input.Keys.ENTER) {
                    cutscene.nextStep();
                    return true;
                }
                return false;
            }
        });

        return cutscene;
    }
}