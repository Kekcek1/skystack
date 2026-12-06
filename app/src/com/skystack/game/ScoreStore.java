package com.skystack.game;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Offline top-10 table. The online table lives in GlobalLeaderboard. */
public final class ScoreStore {
    private static final int MAX = 10;
    private final SharedPreferences prefs;

    public static final class Entry {
        public final int score;
        public final int combo;
        public final long time;

        Entry(int score, int combo, long time) {
            this.score = score;
            this.combo = combo;
            this.time = time;
        }
    }

    public ScoreStore(Context context) {
        prefs = context.getSharedPreferences("skystack_scores", Context.MODE_PRIVATE);
    }

    public List<Entry> load() {
        ArrayList<Entry> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString("top", "[]"));
            for (int i = 0; i < arr.length() && i < MAX; i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new Entry(o.optInt("s"), o.optInt("c"), o.optLong("t")));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public void add(int score, int combo) {
        List<Entry> list = load();
        list.add(new Entry(score, combo, System.currentTimeMillis()));
        Collections.sort(list, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                if (a.score != b.score) return b.score - a.score;
                return Long.compare(b.time, a.time);
            }
        });
        while (list.size() > MAX) list.remove(list.size() - 1);

        JSONArray arr = new JSONArray();
        try {
            for (Entry e : list) {
                JSONObject o = new JSONObject();
                o.put("s", e.score);
                o.put("c", e.combo);
                o.put("t", e.time);
                arr.put(o);
            }
        } catch (Exception ignored) {
        }
        prefs.edit().putString("top", arr.toString()).apply();
    }
}
