package scripts.game;

import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.MathUtils;

public class AudioManager {

    // How far SFX pitch can randomize (+-15% by default)
    private static final float SFX_PITCH_VARIANCE = 0.15f;

    // Minimum seconds between two plays of the same effect, so rapid events don't stack into a loud wall of sound
    private static final float TOWER_DRAG_COOLDOWN = 0.35f;
    private static final float USER_SPAWN_COOLDOWN = 0.12f;
    private static final float ERROR_COOLDOWN = 0.08f;

    private static final String MUSIC_DIR = "src/assets/sounds/music/";
    private static final String SFX_DIR = "src/assets/sounds/soundeffects/";

    // Music (loaded once, shared: never dispose one until the game closes)
    private static Music musicMainMenu;
    private static Music musicSandbox;
    private static Music[] musicStageBg = new Music[0];

    // Sound effects
    private static Sound sfxErrorSolved;
    private static Sound sfxErrorStart;
    private static Sound sfxTowerDrag;
    private static Sound sfxUserSpawn;

    private static Music currentMusic;
    private static String currentMusicKey = null;
    private static int lastStageBgIndex = -1;

    private static float towerDragCooldown = 0f;
    private static float userSpawnCooldown = 0f;
    private static float errorStartCooldown = 0f;
    private static float errorSolvedCooldown = 0f;

    // A missing file is skipped (with a message) instead of crashing the game at startup
    private static Music loadMusic(String file) {
        try {
            if (!Gdx.files.internal(MUSIC_DIR + file).exists()) {
                System.out.println("[Audio] Missing music file: " + MUSIC_DIR + file);
                return null;
            }
            Music m = Gdx.audio.newMusic(Gdx.files.internal(MUSIC_DIR + file));
            m.setLooping(true);
            return m;
        } catch (Exception e) {
            System.out.println("[Audio] Couldn't load music " + file + ": " + e.getMessage());
            return null;
        }
    }

    private static Sound loadSfx(String file) {
        try {
            if (!Gdx.files.internal(SFX_DIR + file).exists()) {
                System.out.println("[Audio] Missing sound file: " + SFX_DIR + file);
                return null;
            }
            return Gdx.audio.newSound(Gdx.files.internal(SFX_DIR + file));
        } catch (Exception e) {
            System.out.println("[Audio] Couldn't load sound " + file + ": " + e.getMessage());
            return null;
        }
    }

    public static void load() {
        musicMainMenu = loadMusic("Main_Menu.mp3");
        musicSandbox = loadMusic("Sandbox.mp3");

        java.util.List<Music> bg = new java.util.ArrayList<>();
        for (String f : new String[]{"Stage_Background_Option1.wav", "Stage_Background_Option2.wav", "Stage_Background_Option3.wav"}) {
            Music m = loadMusic(f);
            if (m != null) bg.add(m);
        }
        musicStageBg = bg.toArray(new Music[0]);

        sfxErrorSolved = loadSfx("Error_Solved.wav");
        sfxErrorStart = loadSfx("Error_Start.wav");
        sfxTowerDrag = loadSfx("Tower_Drag.wav");
        sfxUserSpawn = loadSfx("User_Spawn.wav");

        updateMusicVolume();
    }

    public static void update(float dt) {
        if (towerDragCooldown > 0f) towerDragCooldown = Math.max(0f, towerDragCooldown - dt);
        if (userSpawnCooldown > 0f) userSpawnCooldown = Math.max(0f, userSpawnCooldown - dt);
        if (errorStartCooldown > 0f) errorStartCooldown = Math.max(0f, errorStartCooldown - dt);
        if (errorSolvedCooldown > 0f) errorSolvedCooldown = Math.max(0f, errorSolvedCooldown - dt);
    }

    public static void playMusic(String key) {
        if (key != null && key.equals(currentMusicKey) && currentMusic != null && currentMusic.isPlaying()) return;

        // Stop (don't dispose): these tracks are reused the next time the player comes back to this screen
        if (currentMusic != null) currentMusic.stop();

        Music m = null;
        if ("main_menu".equals(key)) {
            m = musicMainMenu;
        } else if ("sandbox".equals(key)) {
            m = musicSandbox;
        } else if ("stage_bg".equals(key) && musicStageBg.length > 0) {
            int idx = MathUtils.random(musicStageBg.length - 1);
            if (musicStageBg.length > 1 && idx == lastStageBgIndex) idx = (idx + 1) % musicStageBg.length; // avoid repeats
            lastStageBgIndex = idx;
            m = musicStageBg[idx];
        }

        currentMusic = m;
        currentMusicKey = key;
        if (m != null) {
            m.setVolume(GameSettings.effectiveMusicVolume());
            m.setPosition(0f);
            m.play();
        }
    }

    public static void stopMusic() {
        if (currentMusic != null) currentMusic.stop();
        currentMusic = null;
        currentMusicKey = null;
    }

    public static void playSfx(String key) {
        if (key == null) return;
        float volume = GameSettings.effectiveSfxVolume();
        if (volume <= 0f) return;
        float pitch = 1f + (MathUtils.random() - 0.5f) * 2f * SFX_PITCH_VARIANCE;
        if ("error_solved".equals(key)) {
            if (errorSolvedCooldown <= 0f && sfxErrorSolved != null) {
                sfxErrorSolved.play(volume, pitch, 0f);
                errorSolvedCooldown = ERROR_COOLDOWN;
            }
        } else if ("error_start".equals(key)) {
            if (errorStartCooldown <= 0f && sfxErrorStart != null) {
                sfxErrorStart.play(volume, pitch, 0f);
                errorStartCooldown = ERROR_COOLDOWN;
            }
        } else if ("tower_drag".equals(key)) {
            if (towerDragCooldown <= 0f && sfxTowerDrag != null) {
                sfxTowerDrag.play(volume, pitch, 0f);
                towerDragCooldown = TOWER_DRAG_COOLDOWN;
            }
        } else if ("user_spawn".equals(key)) {
            if (userSpawnCooldown <= 0f && sfxUserSpawn != null) {
                sfxUserSpawn.play(volume, pitch, 0f);
                userSpawnCooldown = USER_SPAWN_COOLDOWN;
            }
        }
    }

    public static void towerDrag() {
        playSfx("tower_drag");
    }

    // Call after the volume settings change so the music that is already playing follows the sliders
    public static void updateMusicVolume() {
        if (currentMusic != null) currentMusic.setVolume(GameSettings.effectiveMusicVolume());
    }

    public static void dispose() {
        stopMusic();
        if (musicMainMenu != null) musicMainMenu.dispose();
        if (musicSandbox != null) musicSandbox.dispose();
        for (Music m : musicStageBg) if (m != null) m.dispose();
        musicMainMenu = null;
        musicSandbox = null;
        musicStageBg = new Music[0];
        if (sfxErrorSolved != null) sfxErrorSolved.dispose();
        if (sfxErrorStart != null) sfxErrorStart.dispose();
        if (sfxTowerDrag != null) sfxTowerDrag.dispose();
        if (sfxUserSpawn != null) sfxUserSpawn.dispose();
    }
}
