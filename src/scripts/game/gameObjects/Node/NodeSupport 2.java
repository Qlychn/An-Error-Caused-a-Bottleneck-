package scripts.game.gameObjects.Node;

import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import scripts.control.CamControls;
import scripts.game.gameObjects.Question;

/**
 * Helper functions for Node.startQuestion() (the question popup). Stateless: static methods only.
 * Kept out of Node.java so Node stays short.
 */
final class NodeSupport {
    private NodeSupport() {}

    // ---- efficiency rules (tune these numbers) -----------------------------------------------------------------
    static final float EFFICIENCY_MIN = 0.1f;      // a node is never fully dead, so the player can always recover
    static final float EFFICIENCY_MAX = 2f;        // success may push a node above 1, but not forever
    static final float PUNISHMENT_MULT = 1.5f;     // every efficiency loss (the error hit and the both-wrong penalty) is multiplied by this
    static final float FAIL_BASE_MULT = 1.2f;      // debuff multiplier at full efficiency (1.2 = 120%)
    static final float REDEMPTION_BELOW = 0.5f;    // the comeback boost only applies while efficiency is below this (50%)
    static final float REDEMPTION_MIN = 0.10f;     // reward boost just below REDEMPTION_BELOW (+10%)
    static final float REDEMPTION_MAX = 0.15f;     // reward boost at EFFICIENCY_MIN (+15%)

    static float qClampEfficiency(float e) {
        return MathUtils.clamp(e, EFFICIENCY_MIN, EFFICIENCY_MAX);
    }

    /** Redemption (comeback boost): 0 unless efficiency is below 50%, then a 10% - 15% reward boost (bigger the lower the efficiency). */
    static float qRedemption(float efficiency) {
        if (efficiency >= REDEMPTION_BELOW) return 0f;
        float t = MathUtils.clamp((REDEMPTION_BELOW - efficiency) / (REDEMPTION_BELOW - EFFICIENCY_MIN), 0f, 1f);
        return REDEMPTION_MIN + (REDEMPTION_MAX - REDEMPTION_MIN) * t;
    }

    /** Efficiency gained: every correct pick gives the full reward (2 correct = double), x redemption boost if the node is below 50%. */
    static float qGain(Question q, float efficiency) {
        return q.reward * q.correctCount * (1f + qRedemption(efficiency));
    }

    /**
     * Efficiency lost when BOTH picks are wrong: (efficiency reduced x multiplier) / 2.
     * efficiency reduced = the error's size |acceptRateChange|.
     * multiplier = 1.2, plus 1% (0.01) for every 1% the node's efficiency is below 100%.
     */
    static float qFailDebuff(Question q, float efficiency) {
        float mult = FAIL_BASE_MULT + Math.max(0f, 1f - efficiency);
        return Math.abs(q.acceptRateChange) * mult / 2f * PUNISHMENT_MULT;
    }

    /** The error's hit on efficiency when a question starts (negative values are scaled by PUNISHMENT_MULT). */
    static float qErrorChange(Question q) {
        return q.acceptRateChange < 0f ? q.acceptRateChange * PUNISHMENT_MULT : q.acceptRateChange;
    }

    /** 0.15 -> "+15%", -0.30 -> "-30%". */
    static String qPercent(float v) {
        return String.format("%+d%%", Math.round(v * 100f));
    }

    /** A 1x1 white texture; stretch + tint it to draw rectangles and lines. Caller disposes it. */
    static Texture makePixel() {
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        Texture t = new Texture(pm);
        pm.dispose();
        return t;
    }

    static Image qRect(TextureRegionDrawable pixel, float x, float y, float w, float h, Color c) {
        Image im = new Image(pixel);
        im.setColor(c);
        im.setBounds(x, y, w, h);
        return im;
    }

    /** Line from (x1,y1) to (x2,y2) with square caps, made from a stretched + rotated pixel. */
    static void qLine(Group g, TextureRegionDrawable pixel, float x1, float y1, float x2, float y2, float th, Color c) {
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.001f) return;
        Image im = new Image(pixel);
        im.setColor(c);
        im.setSize(len + th, th);
        im.setOrigin(0f, th / 2f);
        im.setPosition(x1 - dx / len * th / 2f, y1 - dy / len * th / 2f - th / 2f);
        im.setRotation(MathUtils.atan2(dy, dx) * MathUtils.radiansToDegrees);
        g.addActor(im);
    }

    static Label qLabel(BitmapFont font, String text, float scale, Color c) {
        Label l = new Label(text, new Label.LabelStyle(font, c));
        l.setFontScale(scale);
        l.setSize(l.getPrefWidth(), l.getPrefHeight());
        return l;
    }

    /** Shrinks the label's scale (never grows it) so the text fits in maxW, then resizes it. */
    static void qFit(Label l, BitmapFont font, String text, float scale, float maxW) {
        float w = text.isEmpty() ? 0f : new GlyphLayout(font, text).width;
        l.setFontScale(w > 0f ? Math.min(scale, maxW / w) : scale);
        l.setSize(l.getPrefWidth(), l.getPrefHeight());
    }

    static void qSetCentered(Label l, BitmapFont font, String text, float scale, float maxW, float cx, float cy) {
        l.setText(text);
        qFit(l, font, text, scale, maxW);
        l.setPosition(cx - l.getWidth() / 2f, cy - l.getHeight() / 2f);
    }

    /** Black outlined button/pill: group child 0 = border, child 1 = fill, child 2 = text. */
    static Group qPill(TextureRegionDrawable pixel, float w, float h, float border, String text,
                       BitmapFont font, float scale, Color fill) {
        Group g = new Group();
        g.setSize(w, h);
        g.addActor(qRect(pixel, 0, 0, w, h, Color.BLACK));
        g.addActor(qRect(pixel, border, border, w - 2f * border, h - 2f * border, fill));
        Label l = qLabel(font, text, scale, Color.BLACK);
        qFit(l, font, text, scale, w - 2f * border - 16f);
        l.setPosition((w - l.getWidth()) / 2f, (h - l.getHeight()) / 2f);
        l.setTouchable(Touchable.disabled);
        g.addActor(l);
        return g;
    }

    /**
     * Adds the numbered code lines to the box. Returns the height of one line (lh); line i (0-based) has its top at
     * panelTop - pad - i * lh. "highlights" is the group that should sit behind the text (add it to the box first).
     */
    static float addCodePanel(Group box, BitmapFont font, String[] code, float panelX, float panelW,
                              float panelTop, float panelBottom, float pad, float s) {
        final float numW = 52f * s;
        final float lh = Math.min((panelTop - panelBottom) * 0.12f, (panelTop - panelBottom - 2f * pad) / code.length);
        final float codeTop = panelTop - pad;
        final float space = font.getData().spaceXadvance;

        float maxLineW = 1f;
        for (String line : code) {
            int lead = leadingSpaces(line);
            maxLineW = Math.max(maxLineW, new GlyphLayout(font, line.substring(lead)).width + lead * space);
        }
        final float scale = Math.min(Math.min(lh * 0.62f / font.getLineHeight(), (panelW - 2f * pad - numW) / maxLineW), 2.6f * s);

        for (int i = 0; i < code.length; i++) {
            float yMid = codeTop - i * lh - lh / 2f;
            Label num = qLabel(font, String.valueOf(i + 1), scale, Color.GRAY);
            num.setPosition(panelX + pad, yMid - num.getHeight() / 2f);
            box.addActor(num);
            int lead = leadingSpaces(code[i]);
            Label text = qLabel(font, code[i].substring(lead), scale, Color.BLACK);
            text.setPosition(panelX + pad + numW + lead * space * scale, yMid - text.getHeight() / 2f);
            box.addActor(text);
        }
        return lh;
    }

    private static int leadingSpaces(String line) {
        int n = 0;
        while (n < line.length() && line.charAt(n) == ' ') n++;
        return n;
    }

    /** Swallows world pan / zoom input but forwards clicks to the given stages so their buttons still work. */
    static InputAdapter makeBlocker(final Stage... stages) {
        return new InputAdapter() {
            @Override public boolean touchDown(int x, int y, int p, int b) { for (Stage st : stages) if (st != null) st.touchDown(x, y, p, b); return true; }
            @Override public boolean touchUp(int x, int y, int p, int b) { for (Stage st : stages) if (st != null) st.touchUp(x, y, p, b); return true; }
            @Override public boolean touchDragged(int x, int y, int p) { for (Stage st : stages) if (st != null) st.touchDragged(x, y, p); return true; }
            @Override public boolean mouseMoved(int x, int y) { for (Stage st : stages) if (st != null) st.mouseMoved(x, y); return false; }
            @Override public boolean scrolled(float ax, float ay) { return true; }
        };
    }

    /**
     * One frame of the camera lerp (call every frame AFTER CamControls ran). Moves the camera towards (tx, ty) and
     * the zoom towards targetZoom. Returns true once it has arrived.
     * CamControls keeps its target zoom private, so the zoom is steered through its public camZoomChange().
     */
    static boolean steerCamera(OrthographicCamera cam, float tx, float ty, float targetZoom, float dt) {
        float k = 1f - (float) Math.exp(-8f * dt);

        // kill any pan that was in progress / still coasting
        CamControls.mouseDown = false;
        CamControls.camVelocityX = 0f;
        CamControls.camVelocityY = 0f;

        float zoomTargetNow = cam.zoom + 0.9f * CamControls.camZoomDifference;
        CamControls.camZoomChange((targetZoom - zoomTargetNow) * k * 5f);

        cam.position.x += (tx - cam.position.x) * k;
        cam.position.y += (ty - cam.position.y) * k;
        cam.update();

        return Math.abs(cam.position.x - tx) < 3f && Math.abs(cam.position.y - ty) < 3f
                && Math.abs(cam.zoom - targetZoom) < 0.03f;
    }
}