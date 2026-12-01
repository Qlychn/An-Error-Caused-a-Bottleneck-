package scripts.game.gameObjects;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Vector2;
import scripts.game.Game;

/**
 * TEMP TEST file (delete when no longer needed).
 *  - TestNode: a tiny concrete Node (Node is abstract) that replaces the removed PlaceholderNode. Game uses it
 *    for the right-click button test.
 *  - main(): console test of Node.place(). Needs no window or graphics, just run this class.
 */
public class NodePlaceTest {

    public static class TestNode extends Node {
        private static Texture sharedTexture;

        public TestNode() { super(0f, 0f, 1f, 1f, 1f, 1); setNodeType("TEST"); }

        /** Loads the node picture. Only call this once the game window exists (Texture needs graphics). */
        public void loadTexture() {
            if (sharedTexture == null) sharedTexture = new Texture("src/assets/placeholderNode.png");
            setTexture(sharedTexture);
        }

        /** Call once when the game closes. */
        public static void disposeTexture() {
            if (sharedTexture != null) { sharedTexture.dispose(); sharedTexture = null; }
        }
    }

    static void check(String name, boolean actual, boolean expected) {
        System.out.println((actual == expected ? "PASS " : "FAIL ") + name);
    }

    public static void main(String[] args) {
        Vector2 bound = new Vector2(2000, 2000);   // allowed: -1000 to 1000 on each axis
        float cx = Game.WORLD_WIDTH / 2f, cy = Game.WORLD_HEIGHT / 2f;
        TestNode n = new TestNode();

        // inside the bound
        check("0,0 is accepted", n.place(0, 0, bound), true);
        check("0,0 puts the node at the world middle", n.getX() == cx && n.getY() == cy, true);

        check("-300,200 is accepted", n.place(-300, 200, bound), true);
        check("-300,200 is 300 left, 200 up of the middle", n.getX() == cx - 300 && n.getY() == cy + 200, true);

        // edges count as inside
        check("1000,-1000 (the edge) is accepted", n.place(1000, -1000, bound), true);

        // outside the bound: should print an error and NOT move the node
        float beforeX = n.getX(), beforeY = n.getY();
        check("1001,0 is rejected", n.place(1001, 0, bound), false);
        check("0,-1001 is rejected", n.place(0, -1001, bound), false);
        check("a rejected place does not move the node", n.getX() == beforeX && n.getY() == beforeY, true);

        // null bound
        check("null bound is rejected", n.place(0, 0, null), false);
    }
}