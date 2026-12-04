package scripts.game;
public final class GameSettings {

    // displayMode values
    public static final byte DISPLAY_FULLSCREEN = 0;
    public static final byte DISPLAY_BORDERLESS = 1;

    public static byte monitorIndex = 0;             
    public static byte displayMode = DISPLAY_FULLSCREEN;

    public static byte masterVolume = 100;               // 0-100
    public static byte musicVolume = 60;                 // 0-100
    public static byte sfxVolume = 60;                   // 0-100

    private GameSettings() {}

    // Overall loudness trim for each channel (1 = unchanged). Lower these if a channel is still too loud.
    private static final float MUSIC_GAIN = 0.6f;
    private static final float SFX_GAIN = 0.6f;

    // Sliders are linear but hearing is not: squaring makes the lower half of a slider usable instead of
    // everything sounding loud until the very bottom.
    private static float curve(float master, float channel) {
        float v = (master / 100f) * (channel / 100f);
        return v * v;
    }

    /** Final music volume as 0..1 (master x music, tapered). Pass this to Music.setVolume(). */
    public static float effectiveMusicVolume() {
        return clamp01(curve(masterVolume, musicVolume) * MUSIC_GAIN);
    }

    /** Final sfx volume as 0..1 (master x sfx, tapered). Pass this to Sound.play(volume). */
    public static float effectiveSfxVolume() {
        return clamp01(curve(masterVolume, sfxVolume) * SFX_GAIN);
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }
}
