package scripts.game.gameObjects;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

// Background of grids. The front (main) grid is fixed to the world, so it moves exactly with the nodes.
// The back grids use a parallax factor below 1: they scroll slower than the camera, which reads as depth.
public class ParallaxGrid {

    private static final class Layer {
        final float parallax;     // 1 = moves with the world, 0 = glued to the screen
        final float spacing;      // world units between lines
        final float lineWidthPx;  // line thickness on screen, in pixels (kept constant when zooming)
        final int majorEvery;     // every Nth line is a brighter "major" line (0 = none)
        final Color color;
        final Color majorColor;

        Layer(float parallax, float spacing, float lineWidthPx, int majorEvery, Color color, Color majorColor) {
            this.parallax = parallax;
            this.spacing = spacing;
            this.lineWidthPx = lineWidthPx;
            this.majorEvery = majorEvery;
            this.color = color;
            this.majorColor = majorColor;
        }
    }

    private static final int MAX_LINES_PER_AXIS = 120; // spacing doubles when zoomed out so it never draws too many

    // Drawn back to front. Edit these to change how the background looks.
    private final Layer[] layers = {
            new Layer(0.20f, 700f, 1.5f, 0, new Color(0.20f, 0.30f, 0.60f, 0.10f), null),
            new Layer(0.40f, 500f, 1.5f, 0, new Color(0.20f, 0.35f, 0.70f, 0.14f), null),
            new Layer(0.65f, 350f, 1.5f, 0, new Color(0.25f, 0.45f, 0.85f, 0.18f), null),
            new Layer(1.00f, 200f, 2f,   5, new Color(0.30f, 0.55f, 1.00f, 0.22f), new Color(0.45f, 0.70f, 1.00f, 0.38f)),
    };

    private Texture pixel;

    public ParallaxGrid() {
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        pixel = new Texture(pm);
        pm.dispose();
    }

    // Call between batch.begin() and batch.end(), with the batch projection set to this camera, before drawing nodes
    public void draw(SpriteBatch batch, OrthographicCamera cam) {
        if (pixel == null) return;
        float halfW = cam.viewportWidth * cam.zoom / 2f;
        float halfH = cam.viewportHeight * cam.zoom / 2f;
        float left = cam.position.x - halfW, right = cam.position.x + halfW;
        float bottom = cam.position.y - halfH, top = cam.position.y + halfH;
        float unitsPerPixel = cam.viewportWidth * cam.zoom / Math.max(1, Gdx.graphics.getWidth());

        for (Layer layer : layers) {
            drawLayer(batch, layer, cam, left, right, bottom, top, unitsPerPixel);
        }
        batch.setColor(Color.WHITE);
    }

    private void drawLayer(SpriteBatch batch, Layer layer, OrthographicCamera cam,
                           float left, float right, float bottom, float top, float unitsPerPixel) {
        // A layer with parallax p appears to move p times as fast as the camera, so shift it by (1 - p) of the camera position
        float shiftX = cam.position.x * (1f - layer.parallax);
        float shiftY = cam.position.y * (1f - layer.parallax);

        float spacing = layer.spacing;
        while ((right - left) / spacing > MAX_LINES_PER_AXIS || (top - bottom) / spacing > MAX_LINES_PER_AXIS) {
            spacing *= 2f;
        }
        float thickness = layer.lineWidthPx * unitsPerPixel;

        int kx0 = (int) Math.floor((left - shiftX) / spacing), kx1 = (int) Math.ceil((right - shiftX) / spacing);
        for (int k = kx0; k <= kx1; k++) {
            float px = k * spacing + shiftX;
            batch.setColor(isMajor(layer, k) ? layer.majorColor : layer.color);
            batch.draw(pixel, px - thickness / 2f, bottom, thickness, top - bottom);
        }

        int ky0 = (int) Math.floor((bottom - shiftY) / spacing), ky1 = (int) Math.ceil((top - shiftY) / spacing);
        for (int k = ky0; k <= ky1; k++) {
            float py = k * spacing + shiftY;
            batch.setColor(isMajor(layer, k) ? layer.majorColor : layer.color);
            batch.draw(pixel, left, py - thickness / 2f, right - left, thickness);
        }
    }

    private static boolean isMajor(Layer layer, int k) {
        return layer.majorEvery > 0 && layer.majorColor != null && Math.floorMod(k, layer.majorEvery) == 0;
    }

    public void dispose() {
        if (pixel != null) {
            pixel.dispose();
            pixel = null;
        }
    }
}
