package scripts.builders;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Align;

public class GameStage {

    // shared by all stages, loaded once
    private static Texture bgUnplayed, bgPlayed, bgCompleted;

    private int entry; // stage num
    private String stageDesc;
    private int highScore;
    private Vector2 bounds; // limit to where the users can spawn
    private boolean[] avalableNodes;
    private ImageButton button;
    private Label label;
    

    public GameStage(int entry, String stageDesc, int highScore, Vector2 bounds, boolean[] avalableNodes, Skin skin){
        this.entry = entry;
        this.stageDesc = stageDesc;
        this.highScore = highScore;
        this.bounds = bounds;
        this.avalableNodes = avalableNodes;

        loadTextures();
        button = new ImageButton(buildStyle(pickBackground()));

        label = new Label(buildText(), skin);
        label.setAlignment(Align.left);
        label.setTouchable(Touchable.disabled); // clicks pass through to the button

        button.clearChildren(); // remove the empty built-in icon cell
        button.add(label).expand().left().bottom().pad(15);
    }

    private String buildText(){
        return stageDesc + "\nHigh score: " + highScore;
    }

    private static void loadTextures() {
        if (bgUnplayed != null) return;
        bgUnplayed  = new Texture(Gdx.files.internal("src/assets/stages/unplayed.png"));
        bgPlayed    = new Texture(Gdx.files.internal("src/assets/stages/played.png"));
        bgCompleted = new Texture(Gdx.files.internal("src/assets/stages/completed.png"));
    }

    private Texture pickBackground() {
        if (highScore >= 75000) return bgCompleted;
        if (highScore > 0)      return bgPlayed;
        return bgUnplayed; // highScore == 0
    }

    private ImageButtonStyle buildStyle(Texture tex) {
        TextureRegionDrawable bg = new TextureRegionDrawable(tex);
        ImageButtonStyle style = new ImageButtonStyle();
        style.up = bg;
        style.down = bg.tint(new Color(0.7f, 0.7f, 0.7f, 1f));
        return style;
    }

    public void setHighScore(int newScore){
        this.highScore = newScore;
        button.setStyle(buildStyle(pickBackground()));
        label.setText(buildText());
    }

    public ImageButton getButton() { return button; }
    public int getEntry() { return entry; }

    public static void disposeTextures() {
        if (bgUnplayed != null)  bgUnplayed.dispose();
        if (bgPlayed != null)    bgPlayed.dispose();
        if (bgCompleted != null) bgCompleted.dispose();
        bgUnplayed = bgPlayed = bgCompleted = null;
    }

    public void startStage() {
        playCutscene();
    }

    public void playCutscene() {
        System.out.print("Cutscene not made yet");
    }

    public boolean checkWinCon() {
        boolean win = false;
        System.out.print("Wincon undefined");
        return win;
    }
}