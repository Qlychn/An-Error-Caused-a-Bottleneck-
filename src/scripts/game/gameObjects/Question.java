package scripts.game.gameObjects;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * One quiz question, loaded from a .json file in the questions folder (see README.txt in that folder).
 * Holds the question data AND its live state (what has been picked so far) so Node.startQuestion()
 * does not need extra fields.
 */
public class Question {

    // ---------------------------------------------------------- data (from the json file)
    public String fileName;
    public String problem;
    public boolean hasAcceptRateChange;
    public float acceptRateChange;     // -0.30 = "User accept rate -30%"
    public float reward;               // 0.15 = +15% userAcceptRate for EACH correct answer picked (0 if not given)
    public String[] code;
    public String[] text;              // solution labels
    public boolean[] correct;
    public int[][] lines;              // per solution: {first, last} (1-based) or null when it has no "lines"

    /** The player can only pick this many options per question (right or wrong). */
    public static final int MAX_PICKS = 2;

    // ---------------------------------------------------------- live state
    public boolean[] picked;
    public int correctCount = 0;
    public int wrongCount = 0;
    public int totalCorrect = 0;

    /** Marks solution i as picked. Returns true if it was a correct one. Ignores repeat picks. */
    public boolean pick(int i) {
        if (i < 0 || i >= text.length || picked[i] || isFinished()) return false;
        picked[i] = true;
        if (correct[i]) { correctCount++; return true; }
        wrongCount++;
        return false;
    }

    public int picksUsed() { return correctCount + wrongCount; }

    public boolean isSolved() { return correctCount >= totalCorrect; }

    /** Out of picks with nothing correct (both picks wrong). */
    public boolean isFailed() { return picksUsed() >= MAX_PICKS && correctCount == 0; }

    /** The question ends when every correct answer is found OR the player has used all of their picks. */
    public boolean isFinished() { return isSolved() || picksUsed() >= MAX_PICKS; }

    // ---------------------------------------------------------- loading
    private static final Random RNG = new Random();
    private static String lastFile = null;   // so the same question is not asked twice in a row

    /**
     * Re-reads the folder EVERY call (so files can be added / edited / deleted while the game runs),
     * skips bad files (reason printed to the console) and returns a random valid question, or null if none.
     * Files starting with "_" and files that are not .json are ignored.
     */
    public static Question pickRandom(String folderPath) {
        File folder = new File(folderPath);
        File[] files = folder.listFiles();
        if (files == null) {
            System.out.println("[Question] Folder not found: " + folder.getAbsolutePath());
            return null;
        }
        Arrays.sort(files);

        List<Question> valid = new ArrayList<>();
        for (File f : files) {
            String name = f.getName();
            if (!f.isFile() || name.startsWith("_") || !name.toLowerCase().endsWith(".json")) continue;
            try {
                String raw = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                if (raw.startsWith("\uFEFF")) raw = raw.substring(1);   // strip BOM from some editors
                valid.add(parse(name, new JSONObject(raw)));
            } catch (JSONException | IllegalArgumentException e) {
                System.out.println("[Question] Skipped " + name + ": " + e.getMessage());
            } catch (Exception e) {
                System.out.println("[Question] Could not read " + name + ": " + e);
            }
        }
        if (valid.isEmpty()) return null;

        if (valid.size() > 1 && lastFile != null) {
            List<Question> others = new ArrayList<>();
            for (Question q : valid) if (!q.fileName.equals(lastFile)) others.add(q);
            if (!others.isEmpty()) valid = others;
        }
        Question chosen = valid.get(RNG.nextInt(valid.size()));
        lastFile = chosen.fileName;
        return chosen;
    }

    private static Question parse(String fileName, JSONObject o) {
        Question q = new Question();
        q.fileName = fileName;

        Object problem = o.opt("problem");
        if (!(problem instanceof String) || ((String) problem).trim().isEmpty())
            throw new IllegalArgumentException("\"problem\" is required (text)");
        q.problem = (String) problem;

        Object rate = o.opt("acceptRateChange");
        if (rate != null) {
            if (!(rate instanceof Number)) throw new IllegalArgumentException("\"acceptRateChange\" must be a number like -0.30");
            q.hasAcceptRateChange = true;
            q.acceptRateChange = ((Number) rate).floatValue();
        }

        Object reward = o.opt("reward");
        if (reward != null) {
            if (!(reward instanceof Number)) throw new IllegalArgumentException("\"reward\" must be a number like 0.15");
            q.reward = ((Number) reward).floatValue();
        }

        JSONArray code = o.optJSONArray("code");
        if (code == null || code.length() == 0)
            throw new IllegalArgumentException("\"code\" is required (list of strings, one per line)");
        q.code = new String[code.length()];
        for (int i = 0; i < code.length(); i++) {
            Object line = code.get(i);
            if (!(line instanceof String)) throw new IllegalArgumentException("\"code\" line " + (i + 1) + " must be a string");
            q.code[i] = ((String) line).replace("\t", "    ");
        }

        JSONArray sols = o.optJSONArray("solutions");
        if (sols == null || sols.length() < 2)
            throw new IllegalArgumentException("\"solutions\" is required and needs 2 or more entries");
        int n = sols.length();
        q.text = new String[n];
        q.correct = new boolean[n];
        q.lines = new int[n][];
        q.picked = new boolean[n];
        for (int i = 0; i < n; i++) {
            Object so = sols.get(i);
            if (!(so instanceof JSONObject)) throw new IllegalArgumentException("solution " + (i + 1) + " must be an object { }");
            JSONObject s = (JSONObject) so;
            Object t = s.opt("text");
            if (!(t instanceof String) || ((String) t).trim().isEmpty())
                throw new IllegalArgumentException("solution " + (i + 1) + " needs \"text\"");
            Object c = s.opt("correct");
            if (!(c instanceof Boolean))
                throw new IllegalArgumentException("solution " + (i + 1) + " needs \"correct\": true or false");
            q.text[i] = (String) t;
            q.correct[i] = (Boolean) c;
            if (q.correct[i]) q.totalCorrect++;

            JSONArray l = s.optJSONArray("lines");
            if (s.has("lines") && l == null)
                throw new IllegalArgumentException("solution " + (i + 1) + " \"lines\" must look like [first, last]");
            if (l != null) {
                // [first, last] or just [line] for a single line
                if ((l.length() != 1 && l.length() != 2) || !(l.get(0) instanceof Number)
                        || !(l.get(l.length() - 1) instanceof Number))
                    throw new IllegalArgumentException("solution " + (i + 1) + " \"lines\" must look like [first, last]");
                int a = ((Number) l.get(0)).intValue(), b = ((Number) l.get(l.length() - 1)).intValue();
                if (a < 1 || b < a || b > q.code.length)
                    throw new IllegalArgumentException("solution " + (i + 1) + " \"lines\" [" + a + ", " + b
                            + "] is outside the code (" + q.code.length + " lines)");
                q.lines[i] = new int[]{a, b};
            }
        }
        if (q.totalCorrect == 0) throw new IllegalArgumentException("at least one solution must have \"correct\": true");
        return q;
    }
}
