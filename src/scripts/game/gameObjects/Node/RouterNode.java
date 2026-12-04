package scripts.game.gameObjects.Node;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector2;
import java.util.HashMap;
import java.util.Map;
import scripts.game.gameObjects.Connection;
import scripts.game.gameObjects.User;

public class RouterNode extends Node {

    public enum Mode {
        EVEN,
        SPECIFIC
    }

    /** Things that can travel on connections. */
    public enum FilterItem {
        USER("User"),
        DATA_BLOCK("Data Block"),
        STANDARD_USER("Standard"),
        VERIFIED_USER("Verified"),
        QUARANTINED_USER("Quarantined");

        public final String label;

        FilterItem(String label) {
            this.label = label;
        }

        public boolean isUserType() {
            return this == STANDARD_USER || this == VERIFIED_USER || this == QUARANTINED_USER;
        }
    }

    private static final Color MODE_EVEN_COLOR = new Color(0.35f, 0.9f, 1f, 1f);
    private static final Color MODE_SPECIFIC_COLOR = new Color(1f, 0.75f, 0.25f, 1f);
    private static final Color GRID_BACKDROP = new Color(0.08f, 0.08f, 0.08f, 0.82f);
    private static final Color SLOT_BG = new Color(0.16f, 0.16f, 0.18f, 0.9f);
    private static final Color SLOT_SELECTED_BG = new Color(0.32f, 0.24f, 0.06f, 0.95f);
    private static final Color BUTTON_BG = new Color(0f, 0f, 0f, 0.78f);

    private static final Color COLOR_STANDARD = new Color(0.55f, 0.8f, 1f, 1f);
    private static final Color COLOR_VERIFIED = new Color(0.35f, 0.9f, 0.4f, 1f);
    private static final Color COLOR_QUARANTINED = new Color(1f, 0.25f, 0.25f, 1f);

    private Mode mode = Mode.EVEN;
    private int evenCursor = 0;

    // null = no specific filter set yet on that connection
    private final Map<Connection, FilterItem> connectionFilters = new HashMap<>();

    private Connection editingConnection = null;
    private float menuCenterX = 0f;
    private float menuCenterY = 0f;

    public RouterNode(float x, float y, float processRate, float maxThroughput, float stability, int userCapacity) {
        super(x, y, processRate, maxThroughput, stability, userCapacity);
        setNodeType("Router");
    }

    public RouterNode(int x, int y, Vector2 bound, float processRate, float maxThroughput, float stability, int userCapacity) {
        super(x, y, bound, processRate, maxThroughput, stability, userCapacity);
        setNodeType("Router");
    }

    // Routers are pass-through: data blocks route through them but are not consumed here
    @Override
    public boolean canAcceptDataBlock() {
        return true;
    }

    public Mode getMode() {
        return mode;
    }

    public void setMode(Mode mode) {
        if (mode == null) return;
        this.mode = mode;
        evenCursor = 0;
        if (mode != Mode.SPECIFIC) {
            editingConnection = null;
        }
    }

    public void toggleMode() {
        setMode(mode == Mode.EVEN ? Mode.SPECIFIC : Mode.EVEN);
    }

    public int getEvenCursor() {
        return evenCursor;
    }

    public void advanceEvenCursor(int next) {
        evenCursor = Math.max(0, next);
    }

    public FilterItem getFilterFor(Connection conn) {
        if (conn == null) return null;
        return connectionFilters.get(conn);
    }

    public void setFilterFor(Connection conn, FilterItem item) {
        if (conn == null) return;
        if (item == null) {
            connectionFilters.remove(conn);
        } else {
            connectionFilters.put(conn, item);
        }
    }

    public boolean allowsUser(Connection conn, User u) {
        if (mode == Mode.EVEN) return true;
        FilterItem f = getFilterFor(conn);
        if (f == null) return true; // no filter = both pass
        if (f == FilterItem.USER) return true; // any user
        if (u == null) return false;
        String type = u.getValidatedType();
        if (f == FilterItem.STANDARD_USER) return "Standard".equals(type);
        if (f == FilterItem.VERIFIED_USER) return "Verified".equals(type);
        if (f == FilterItem.QUARANTINED_USER) return "Quarantined".equals(type);
        return false;
    }

    public boolean allowsDataBlock(Connection conn) {
        if (mode == Mode.EVEN) return true;
        FilterItem f = getFilterFor(conn);
        if (f == null) return true;
        return f == FilterItem.DATA_BLOCK;
    }

    /** Opens the 2-item selector grid for a connection attached to this router. */
    public boolean beginEditConnection(Connection conn, float worldX, float worldY) {
        if (conn == null || (conn.getFrom() != this && conn.getTo() != this)) return false;
        setMode(Mode.SPECIFIC);
        editingConnection = conn;
        menuCenterX = worldX;
        menuCenterY = worldY;
        return true;
    }

    public void closeFilterMenu() {
        editingConnection = null;
    }

    public boolean isEditingConnection() {
        return editingConnection != null && mode == Mode.SPECIFIC;
    }

    private float slotSize() { return getSize() * 0.24f; }
    private float slotGap() { return getSize() * 0.04f; }
    private float gridPad() { return getSize() * 0.04f; }

    private int slotIndexAt(float wx, float wy) {
        if (!isEditingConnection()) return -1;
        FilterItem[] items = FilterItem.values();
        float s = slotSize();
        float gap = slotGap();
        float totalW = items.length * s + (items.length - 1) * gap;
        float startX = menuCenterX - totalW / 2f;
        float bottomY = menuCenterY - s / 2f;

        for (int i = 0; i < items.length; i++) {
            float sx = startX + i * (s + gap);
            if (wx >= sx && wx <= sx + s && wy >= bottomY && wy <= bottomY + s) {
                return i;
            }
        }
        return -1;
    }

    /** Handles clicks on the mode pill or the open filter grid. */
    public boolean handleWorldClick(float wx, float wy) {
        if (isEditingConnection()) {
            int idx = slotIndexAt(wx, wy);
            if (idx >= 0) {
                FilterItem picked = FilterItem.values()[idx];
                FilterItem current = getFilterFor(editingConnection);
                // Clicking the already-selected item clears it; clicking the other assigns it
                setFilterFor(editingConnection, current == picked ? null : picked);
            }
            editingConnection = null;
            return true;
        }
        return onOverlayClick(wx, wy);
    }

    private float panelLeft() { return getX() + getSize() / 2f + getSize() * 0.05f; }
    private float panelWidth() { return getSize() * 0.85f; }
    private float buttonHeight() { return getSize() * 0.16f; }
    private float modeBottom() { return getY() + getSize() * 0.16f; }

    @Override
    protected boolean onOverlayClick(float wx, float wy) {
        float left = panelLeft();
        float bottom = modeBottom();
        if (wx >= left && wx <= left + panelWidth() && wy >= bottom && wy <= bottom + buttonHeight()) {
            toggleMode();
            return true;
        }
        return false;
    }

    @Override
    protected void drawOverlayExtras(SpriteBatch batch) {
        float left = panelLeft();
        float w = panelWidth();
        float h = buttonHeight();
        float border = h * 0.08f;
        float textH = getSize() * 0.052f;
        Color accent = (mode == Mode.SPECIFIC) ? MODE_SPECIFIC_COLOR : MODE_EVEN_COLOR;

        drawOverlayRect(batch, left, modeBottom(), w, h, accent);
        drawOverlayRect(batch, left + border, modeBottom() + border,
                w - 2f * border, h - 2f * border, BUTTON_BG);
        drawOverlayText(batch, "Router: " + mode.name(),
                left + w / 2f, modeBottom() + h / 2f, textH, accent);
    }

    /** Draws the Mindustry-style translucent grid showing the filter items. */
    public void drawFilterMenu(SpriteBatch batch, Texture userTex, Texture dataBlockTex) {
        if (!isEditingConnection()) return;
        FilterItem[] items = FilterItem.values();
        FilterItem current = getFilterFor(editingConnection);

        float s = slotSize();
        float gap = slotGap();
        float pad = gridPad();
        float totalW = items.length * s + (items.length - 1) * gap;
        float startX = menuCenterX - totalW / 2f;
        float bottomY = menuCenterY - s / 2f;

        drawOverlayRect(batch, startX - pad, bottomY - pad,
                totalW + 2f * pad, s + 2f * pad, GRID_BACKDROP);

        for (int i = 0; i < items.length; i++) {
            FilterItem item = items[i];
            float sx = startX + i * (s + gap);
            boolean selected = (item == current);

            drawOverlayRect(batch, sx, bottomY, s, s, selected ? SLOT_SELECTED_BG : SLOT_BG);
            if (selected) {
                float b = Math.max(2f, s * 0.06f);
                drawOverlayRect(batch, sx, bottomY + s - b, s, b, MODE_SPECIFIC_COLOR);
                drawOverlayRect(batch, sx, bottomY, s, b, MODE_SPECIFIC_COLOR);
                drawOverlayRect(batch, sx, bottomY, b, s, MODE_SPECIFIC_COLOR);
                drawOverlayRect(batch, sx + s - b, bottomY, b, s, MODE_SPECIFIC_COLOR);
            }

            Color col = null;
            Texture icon = null;
            switch (item) {
                case USER:
                    icon = userTex;
                    break;
                case DATA_BLOCK:
                    icon = dataBlockTex;
                    break;
                case STANDARD_USER:
                    col = COLOR_STANDARD;
                    break;
                case VERIFIED_USER:
                    col = COLOR_VERIFIED;
                    break;
                case QUARANTINED_USER:
                    col = COLOR_QUARANTINED;
                    break;
            }
            float iconPad = s * 0.18f;
            float iconSize = s - 2f * iconPad;
            batch.setColor(Color.WHITE);
            if (icon != null) {
                batch.draw(icon, sx + iconPad, bottomY + iconPad, iconSize, iconSize);
            } else if (col != null) {
                drawOverlayRect(batch, sx + iconPad, bottomY + iconPad, iconSize, iconSize, col);
            } else {
                drawOverlayRect(batch, sx + iconPad, bottomY + iconPad, iconSize, iconSize, Color.WHITE);
            }
        }
    }

    /** Draws a small filter badge on a connection when in SPECIFIC mode. */
    public void drawConnectionFilterBadge(SpriteBatch batch, Connection conn, float midX, float midY,
                                          Texture userTex, Texture dataBlockTex) {
        if (mode != Mode.SPECIFIC) return;
        FilterItem filter = getFilterFor(conn);
        if (filter == null) return;

        float badgeSize = getSize() * 0.14f;
        float pad = badgeSize * 0.15f;
        drawOverlayRect(batch, midX - badgeSize / 2f - pad, midY - badgeSize / 2f - pad,
                badgeSize + 2f * pad, badgeSize + 2f * pad, GRID_BACKDROP);

        Color col = null;
        Texture icon = null;
        switch (filter) {
            case USER:
                icon = userTex;
                break;
            case DATA_BLOCK:
                icon = dataBlockTex;
                break;
            case STANDARD_USER:
                col = COLOR_STANDARD;
                break;
            case VERIFIED_USER:
                col = COLOR_VERIFIED;
                break;
            case QUARANTINED_USER:
                col = COLOR_QUARANTINED;
                break;
        }
        if (icon != null) {
            batch.setColor(Color.WHITE);
            batch.draw(icon, midX - badgeSize / 2f, midY - badgeSize / 2f, badgeSize, badgeSize);
        } else if (col != null) {
            drawOverlayRect(batch, midX - badgeSize / 2f, midY - badgeSize / 2f,
                    badgeSize, badgeSize, col);
        } else {
            drawOverlayRect(batch, midX - badgeSize / 2f, midY - badgeSize / 2f,
                    badgeSize, badgeSize, Color.WHITE);
        }
    }
}