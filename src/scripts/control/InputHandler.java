package scripts.control;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.utils.Array;

import scripts.builders.CutsceneBuilder.DialogueCutscene;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;
import scripts.builders.GameStage;
import scripts.game.Game;
import scripts.game.gameObjects.Node.Node;

public class InputHandler extends InputAdapter {

   public int inputSequence = 0;

   // A left press only counts as a click if the mouse barely moves before release (otherwise it was a camera drag)
   private static final float CLICK_SLOP_PX = 8f;
   private boolean clickCandidate = false;
   private int clickDownX, clickDownY;

   /** True while the stage pause menu (StagePauseController) or the legacy main-menu pause is up. */
   private static boolean paused() {
      return Game.isStagePaused() || Game.isResultShowing() || (Game.mainMenu != null && Game.mainMenu.isPaused());
   }

   // Holding a node: left = move it (then it has a cooldown), right = delete it. Both need GameStage.HOLD_SECONDS.
   private static final Color HOLD_MOVE = new Color(0.3f, 0.9f, 1f, 1f);
   private static final Color HOLD_WAIT = new Color(0.6f, 0.6f, 0.6f, 1f);
   private static final Color HOLD_DELETE = new Color(1f, 0.25f, 0.25f, 1f);
   private Node holdNode;
   private int holdButton = -1;
   private float holdTime = 0f;
   private boolean holdTriggered = false;
   private int holdDownX, holdDownY;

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
      if (InGameUI.DEBUG_HOTKEYS) System.out.println("[Hotkey] InputHandler.keyDown " + Input.Keys.toString(keycode));
      DialogueCutscene cutscene = activeCutscene();
      if (cutscene != null) {
         if (keycode == Input.Keys.SPACE || keycode == Input.Keys.ENTER) {
            cutscene.nextStep();
         }
         return true; // swallow all keys during a cutscene
      }
      if (paused()) {
         if (InGameUI.DEBUG_HOTKEYS) System.out.println("[Hotkey] ignored: game is paused");
         return false;
      }

      // Node hotkeys: 1-4 -> bar slots 1-4, Q/W/E/R -> bar slots 5-8
      int slot = InGameUI.slotForKey(keycode);
      if (slot != -1 && Game.inGameUI != null) {
         if (Game.getActiveStage() != null) Game.getActiveStage().cancelMove();
         Game.inGameUI.armSlot(slot);
         return true;
      }
      return false;
   }

   @Override
   public boolean keyUp(int keycode) {
      if (activeCutscene() != null) return true;

      // ESC is handled once, in Game.render (StagePauseController). Pausing here as well opened two menus.
      if (keycode == Input.Keys.ESCAPE) return true;

      if (keycode == Input.Keys.A) {
         if (paused()) return true;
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
      clickCandidate = false;
      if (paused()) return false;

      DialogueCutscene cutscene = activeCutscene();
      if (cutscene != null) {
         boolean hitUI = cutscene.getStage().touchDown(x, y, pointer, button);
         if (!hitUI) cutscene.nextStep();
         return true;
      }

      // A node is armed: left click places it, any other button cancels. No camera pan either way.
      if (Game.inGameUI != null && Game.inGameUI.isArmed()) {
         if (InGameUI.DEBUG_HOTKEYS) System.out.println("[Hotkey] InputHandler.touchDown button " + button + " while armed");
         if (button == Input.Buttons.LEFT) Game.inGameUI.placeArmedAt(x, y);
         else Game.inGameUI.disarm();
         return true;
      }

      GameStage stage = Game.getActiveStage();

      // A node is being repositioned: left click drops it, any other button cancels. No camera pan either way.
      if (stage != null && stage.isMoving() && Game.gameViewport != null) {
         if (button == Input.Buttons.LEFT) {
            Vector2 world = Game.gameViewport.unproject(new Vector2(x, y));
            stage.finishMoveAt(world.x, world.y);
         } else {
            stage.cancelMove();
         }
         return true;
      }

      Node hit = null;
      if (stage != null && Game.gameViewport != null && !Node.isQuestionOpen()) {
         Vector2 world = Game.gameViewport.unproject(new Vector2(x, y));
         hit = stage.getNodeAt(world.x, world.y);
      }

      if (button == Input.Buttons.RIGHT) {
         if (hit != null) { // decided later: a quick click toggles the overlay, a 2 s hold deletes the node
            stage.clearConnectionSource();
            startHold(hit, button, x, y);
            return true;
         }
         if (handleRightClick(x, y)) return true;
      } else if (button == Input.Buttons.LEFT) {
         clickCandidate = true; // decided on release; the press still starts a camera pan
         clickDownX = x;
         clickDownY = y;
         if (hit != null) startHold(hit, button, x, y);
      }

      CamControls.camPanStart(Game.gameViewport, x, y);
      inputSequence++;
      System.out.println(inputSequence);
      return true;
   }

   private void startHold(Node node, int button, int x, int y) {
      holdNode = node;
      holdButton = button;
      holdTime = 0f;
      holdTriggered = false;
      holdDownX = x;
      holdDownY = y;
   }

   private void clearHold() {
      holdNode = null;
      holdButton = -1;
      holdTime = 0f;
      holdTriggered = false;
   }

   /** Called every frame the stage is running. Fires the move / delete once a node has been held long enough. */
   public void update(float dt) {
      if (holdNode == null) return;
      GameStage stage = Game.getActiveStage();
      if (stage == null || !stage.getPlacedNodes().contains(holdNode) || Node.isQuestionOpen()
            || activeCutscene() != null || !Gdx.input.isButtonPressed(holdButton)) {
         clearHold();
         return;
      }
      if (holdTriggered) return;
      // Moving the mouse means it is a camera drag (left) or not a hold (right)
      if (Math.hypot(Gdx.input.getX() - holdDownX, Gdx.input.getY() - holdDownY) > CLICK_SLOP_PX) {
         clearHold();
         return;
      }
      holdTime += dt;
      if (holdTime < GameStage.HOLD_SECONDS) return;
      holdTriggered = true;

      if (holdButton == Input.Buttons.RIGHT) {
         stage.removeNode(holdNode);
         if (Game.inGameUI != null) Game.inGameUI.refreshSlots(); // the node's limit was given back
         holdNode = null; // holdButton stays set so the release is swallowed
      } else if (holdButton == Input.Buttons.LEFT) {
         clickCandidate = false; // this press was a hold, not a click (also when the move is still on cooldown)
         if (stage.beginMove(holdNode)) {
            CamControls.mouseDown = false; // and not a camera pan
            if (Game.inGameUI != null) Game.inGameUI.disarm();
            holdNode = null;
         }
      }
   }

   /** Progress bar under the node being held: cyan = move, grey = move still on cooldown, red = delete. */
   public void drawHoldIndicator(SpriteBatch batch, GameStage stage) {
      if (holdNode == null || holdTriggered || stage == null || holdTime <= 0f) return;
      Color c = holdButton == Input.Buttons.RIGHT ? HOLD_DELETE : (holdNode.isMoveReady() ? HOLD_MOVE : HOLD_WAIT);
      stage.drawHoldBar(batch, holdNode, holdTime / GameStage.HOLD_SECONDS, c);
   }

   // Right-click on a node opens/closes its overlay; on a connection line it removes the connection.
   // Any right-click also cancels a pending connection.
   // The UI stage sits before this handler in the multiplexer, so UI buttons win over nodes.
    private boolean handleRightClick(int screenX, int screenY) {
       GameStage stage = Game.getActiveStage();
       if (stage == null || Game.gameViewport == null) return false;
       stage.clearConnectionSource();
       stage.closeConnectionMenu();
       stage.closeAllRouterMenus();

      Vector2 world = Game.gameViewport.unproject(new Vector2(screenX, screenY));
      boolean used = false;
      for (Node n : stage.getPlacedNodes()) {
         if (n == null) continue;
         if (n.rightClickAt(world.x, world.y)) used = true; // every node is told, so the others close
      }
      if (!used) { // right-click on a connection line (not on a node) removes it
         OrthographicCamera cam = (OrthographicCamera) Game.gameViewport.getCamera();
         float unitsPerPixel = cam.viewportWidth * cam.zoom / Math.max(1, Gdx.graphics.getWidth());
         used = stage.removeConnectionAt(world.x, world.y, 12f * unitsPerPixel);
      }
      return used;
   }

    // Left-click, in this order: an open connection-options menu, an open router filter grid,
    // a node's warning button, a node (starts/finishes a connection), then a connection line
    // (opens its options menu: single/double arrow, and sorting if it touches a router).
    private void handleLeftClick(int screenX, int screenY) {
       GameStage stage = Game.getActiveStage();
       if (stage == null || Game.gameViewport == null || Node.isQuestionOpen()) return;

       Vector2 world = Game.gameViewport.unproject(new Vector2(screenX, screenY));
       OrthographicCamera cam = (OrthographicCamera) Game.gameViewport.getCamera();

       // An open router filter grid consumes the click first.
       if (stage.hasOpenRouterMenu()) {
          stage.handleRouterWorldClick(world.x, world.y);
          return;
       }

       // An open connection-options menu consumes the click next.
       if (stage.hasOpenConnectionMenu()) {
          stage.handleConnectionMenuClick(world.x, world.y);
          return;
       }

       for (Node n : stage.getPlacedNodes()) {
          if (n != null && n.clickAt(world.x, world.y, cam)) {
             stage.clearConnectionSource();
             return;
          }
       }

       Node hit = stage.getNodeAt(world.x, world.y);
       if (hit != null) {
          stage.clickNodeForConnection(hit);
          return;
       }

       float unitsPerPixel = cam.viewportWidth * cam.zoom / Math.max(1, Gdx.graphics.getWidth());
       stage.openConnectionMenuAt(world.x, world.y, 12f * unitsPerPixel);
    }

   @Override
   public boolean touchDragged(int x, int y, int pointer) {
      if (paused()) return false;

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
      if (paused()) {
         CamControls.mouseDown = false; // Don't leave the camera stuck mid-pan if the pause menu opened
         return false;
      }

      DialogueCutscene cutscene = activeCutscene();
      if (cutscene != null) {
         cutscene.getStage().touchUp(x, y, pointer, button);
         return true;
      }
      CamControls.mouseDown = false;
      if (button == Input.Buttons.RIGHT && holdButton == Input.Buttons.RIGHT) {
         boolean wasHold = holdTriggered || holdNode == null; // deleted, or the hold ran out
         clearHold();
         if (!wasHold) handleRightClick(x, y); // quick right-click on a node: toggle its overlay as before
         return true;
      }
      if (button == Input.Buttons.LEFT && holdButton == Input.Buttons.LEFT) clearHold();
      if (button == Input.Buttons.LEFT && clickCandidate) {
         clickCandidate = false;
         if (Math.hypot(x - clickDownX, y - clickDownY) <= CLICK_SLOP_PX) handleLeftClick(x, y);
      }
      return true;
   }

   @Override
   public boolean mouseMoved(int x, int y) {
      return false;
   }

   @Override
   public boolean scrolled(float amountX, float amountY) {
      if (paused()) return true;
      if (activeCutscene() != null) return true;
      CamControls.camZoomChange(amountY);
      return true;
   }
}