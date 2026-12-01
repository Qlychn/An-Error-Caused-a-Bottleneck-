package scripts.control;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;

import scripts.game.Game;

// Input processor taken form official libGDX wiki (event handling)
// https://libgdx.com/wiki/input/event-handling


public class InputHandler extends InputAdapter {
   public boolean keyDown (int keycode) {
      return false;
   }

   @Override
   public boolean keyUp(int keycode) {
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
   
   public boolean keyTyped (char character) {
      return false;
   }

   public boolean touchDown(int x, int y, int pointer, int button) {
      CamControls.camPanStart(Game.gameViewport, x, y);
      return true;
   }

   public boolean touchDragged(int x, int y, int pointer) {
      CamControls.mousePosX = x;
      CamControls.mousePosY = y;
      return true;
   }

   public boolean touchUp(int x, int y, int pointer, int button) {
      CamControls.mouseDown = false;
      return true;
   }

   public boolean mouseMoved (int x, int y) {
      return false;
   }

    @Override
    public boolean scrolled(float amountX, float amountY) {
        CamControls.camZoomChange(amountY);
        return true;
    }
}