package scripts.game.gameObjects;

import java.util.ArrayList;
import java.util.List;

import scripts.builders.GameStage;
import scripts.game.gameObjects.Node.Node;
import scripts.game.gameObjects.Node.RouterNode;

// A link between two nodes. Users travel from -> to (the order the nodes were clicked).
// When bidirectional, users can also travel to -> from.
public class Connection {

    // A user currently travelling along the connection
    public static final class Transit {
        public final User user;
        public final Node target;   // node the user is heading to
        public float progress;      // 0 = just left the sender, 1 = arrived

        Transit(User user, Node target) {
            this.user = user;
            this.target = target;
        }
    }

    // Connections need at least this much empty space between the two node edges
    public static final float MIN_GAP = 10f;

    private final Node from;
    private final Node to;
    private boolean bidirectional = false;
    private final List<Transit> transit = new ArrayList<>();

    public Connection(Node from, Node to) {
        this.from = from;
        this.to = to;
    }

    public static final class DataTransit {
        public final GameStage.DataBlock block;
        public final Node target;
        public float progress;

        public DataTransit(GameStage.DataBlock block, Node target) {
            this.block = block;
            this.target = target;
            this.progress = 0f;
        }
    }

    private final List<DataTransit> dataTransit = new ArrayList<>();

    public List<DataTransit> getDataTransit() {
        return dataTransit;
    }

    public void addDataTransit(GameStage.DataBlock block, Node target) {
        dataTransit.add(new DataTransit(block, target));
    }

    public Node getFrom() { return from; }
    public Node getTo() { return to; }
    public boolean isBidirectional() { return bidirectional; }
    public void setBidirectional(boolean bidirectional) { this.bidirectional = bidirectional; }

    public RouterNode getAttachedRouter() {
        if (from instanceof RouterNode) return (RouterNode) from;
        if (to instanceof RouterNode) return (RouterNode) to;
        return null;
    }

    public boolean hasRouterEndpoint() {
        return getAttachedRouter() != null;
    }

    // The live list of users in transit (the stage advances and removes them)
    public List<Transit> getTransit() { return transit; }

    public void addTransit(User user, Node target) {
        transit.add(new Transit(user, target));
    }

    // Where a user standing in n can go along this connection, or null if it can't
    public Node targetFrom(Node n) {
        if (n == from) return to;
        if (bidirectional && n == to) return from;
        return null;
    }

    public boolean connects(Node a, Node b) {
        return (from == a && to == b) || (from == b && to == a);
    }

    // Line from the edge of one node to the edge of the other: out = {startX, startY, endX, endY}.
    // False if the nodes are too close for a connection.
    public boolean endpoints(float[] out) {
        return endpoints(from, to, out);
    }

    public static boolean endpoints(Node a, Node b, float[] out) {
        float dx = b.getX() - a.getX(), dy = b.getY() - a.getY();
        float m = Math.max(Math.abs(dx), Math.abs(dy));
        if (m < 1e-3f) return false;
        float fa = (a.getSize() / 2f) / m;   // fraction of the centre-to-centre line inside node a's square
        float fb = (b.getSize() / 2f) / m;
        float length = (float) Math.hypot(dx, dy);
        if ((1f - fa - fb) * length < MIN_GAP) return false;
        out[0] = a.getX() + dx * fa;
        out[1] = a.getY() + dy * fa;
        out[2] = b.getX() - dx * fb;
        out[3] = b.getY() - dy * fb;
        return true;
    }

    // True if the segment passes through the square box (Liang-Barsky). Touching the edge doesn't count.
    public static boolean segmentHitsBox(float x1, float y1, float x2, float y2, float cx, float cy, float half) {
        half -= 0.5f;
        float minX = cx - half, maxX = cx + half, minY = cy - half, maxY = cy + half;
        float dx = x2 - x1, dy = y2 - y1;
        float[] p = {-dx, dx, -dy, dy};
        float[] q = {x1 - minX, maxX - x1, y1 - minY, maxY - y1};
        float t0 = 0f, t1 = 1f;
        for (int i = 0; i < 4; i++) {
            if (p[i] == 0f) {
                if (q[i] < 0f) return false;
            } else {
                float r = q[i] / p[i];
                if (p[i] < 0f) {
                    if (r > t1) return false;
                    if (r > t0) t0 = r;
                } else {
                    if (r < t0) return false;
                    if (r < t1) t1 = r;
                }
            }
        }
        return true;
    }

    public static float distanceToSegment(float px, float py, float x1, float y1, float x2, float y2) {
        float dx = x2 - x1, dy = y2 - y1;
        float lenSq = dx * dx + dy * dy;
        float t = lenSq == 0f ? 0f : ((px - x1) * dx + (py - y1) * dy) / lenSq;
        t = Math.max(0f, Math.min(1f, t));
        float cx = x1 + t * dx, cy = y1 + t * dy;
        return (float) Math.hypot(px - cx, py - cy);
    }
}