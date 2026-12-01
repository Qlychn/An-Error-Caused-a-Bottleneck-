package scripts.control;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.utils.Array;

import scripts.builders.CutsceneBuilder.DialogueCutscene;
import scripts.game.Game;

public class InputHandler extends InputAdapter {

   public int inputSequence = 0;

   private final Array<DialogueCutscene> cutscenes = new Array<>();

   public void addCutscene(DialogueCutscene cutscene) {
      if (!cutscenes.contains(cutscene, true)) cutscenes.add(cutscene);
   }

   public void removeCutscene(DialogueCutscene cutscene) {
      cutscenes.removeValue(cutscene, true);
   }

   /** The most recently started cutscene that is still running, or null. */
   private DialogueCutscene activeCutscene() {
      for (int i = cutscenes.size - 1; i >= 0; i--) {
         if (cutscenes.get(i).isActive()) return cutscenes.get(i);
      }
      return null;
   }

   @Override
   public boolean keyDown(int keycode) {
      DialogueCutscene cutscene = activeCutscene();
      if (cutscene != null) {
         if (keycode == Input.Keys.SPACE || keycode == Input.Keys.ENTER) {
            cutscene.nextStep();
         }
         return true; // swallow all keys during a cutscene
      }
      return false;
   }

   @Override
   public boolean keyUp(int keycode) {
      if (activeCutscene() != null) return true;

      if (keycode == Input.Keys.ESCAPE) {
         if (Game.mainMenu.isLoaded()) {
            Game.mainMenu.unloadMainMenu();
            Game.inGameUI.showInGameUI();
         } else {
            Game.inGameUI.hideAllInGameUI();
            Game.mainMenu.loadMainMenu();
         }
         return true;
      }

      if (keycode == Input.Keys.A) {
         if (Game.inGameUI.isLoaded()) {
            Game.inGameUI.hideInGameUI();
         } else {
            Game.inGameUI.showInGameUI();
         }
         return true;
      }
      return false;
   }

   @Override
   public boolean keyTyped(char character) {
      return activeCutscene() != null;
   }

   @Override
   public boolean touchDown(int x, int y, int pointer, int button) {
      DialogueCutscene cutscene = activeCutscene();
      if (cutscene != null) {
         // let the stage handle the Skip button; if nothing was hit, advance the dialogue
         boolean hitUI = cutscene.getStage().touchDown(x, y, pointer, button);
         if (!hitUI) cutscene.nextStep();
         return true;
      }

      CamControls.camPanStart(Game.gameViewport, x, y);
      inputSequence++;
      System.out.println(inputSequence);
      return true;
   }

   @Override
   public boolean touchDragged(int x, int y, int pointer) {
      DialogueCutscene cutscene = activeCutscene();
      if (cutscene != null) {
         cutscene.getStage().touchDragged(x, y, pointer);
         return true;
      }
      CamControls.mousePosX = x;
      CamControls.mousePosY = y;
      return true;
   }

   @Override
   public boolean touchUp(int x, int y, int pointer, int button) {
      DialogueCutscene cutscene = activeCutscene();
      if (cutscene != null) {
         cutscene.getStage().touchUp(x, y, pointer, button); // needed so the Skip button fires
         return true;
      }
      CamControls.mouseDown = false;
      return true;
   }

   @Override
   public boolean mouseMoved(int x, int y) {
      return false;
   }

   @Override
   public boolean scrolled(float amountX, float amountY) {
      if (activeCutscene() != null) return true;
      CamControls.camZoomChange(amountY);
      return true;
   }
}