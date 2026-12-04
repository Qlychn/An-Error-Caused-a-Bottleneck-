package scripts.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

// Progress that survives closing the game: per stage, the high score, best clear time and whether it was played / cleared.
// Stored with libGDX Preferences (a small "progress" file in the user's home folder).
public final class SaveData {

    private static Preferences prefs;

    private SaveData() {}

    private static Preferences p() {
        if (prefs == null) prefs = Gdx.app.getPreferences("progress");
        return prefs;
    }

    private static String key(int stage, String field) {
        return "stage" + stage + "_" + field;
    }

    public static int getHighScore(int stage) { return p().getInteger(key(stage, "highScore"), 0); }

    // Fastest clear in seconds, or -1 if the stage has never been cleared
    public static float getBestTime(int stage) { return p().getFloat(key(stage, "bestTime"), -1f); }

    public static boolean isCleared(int stage) { return p().getBoolean(key(stage, "cleared"), false); }

    public static boolean isPlayed(int stage) { return p().getBoolean(key(stage, "played"), false); }

    // The stage was started (even if the player quit part-way)
    public static void markPlayed(int stage) {
        if (isPlayed(stage)) return;
        p().putBoolean(key(stage, "played"), true);
        p().flush();
    }

    // Saves a finished run. The high score only ever goes up, and the best time only improves, and only on a clear.
    // Returns true if this run set a new high score.
    public static boolean recordResult(int stage, int score, float timeSeconds, boolean cleared) {
        Preferences pr = p();
        pr.putBoolean(key(stage, "played"), true);

        boolean newHigh = score > getHighScore(stage);
        if (newHigh) pr.putInteger(key(stage, "highScore"), score);

        if (cleared) {
            pr.putBoolean(key(stage, "cleared"), true);
            float best = getBestTime(stage);
            if (best < 0f || timeSeconds < best) pr.putFloat(key(stage, "bestTime"), timeSeconds);
        }
        pr.flush();
        return newHigh;
    }
}
