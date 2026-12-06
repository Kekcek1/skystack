package com.skystack.game;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * SKYSTACK — one-tap endless tower.
 * Pure Canvas renderer, no external dependencies.
 */
public class GameView extends View implements Choreographer.FrameCallback {

    private static final int MENU = 0;
    private static final int PLAY = 1;
    private static final int OVER = 2;
    private static final int SKINS = 3;
    private static final int LEADERS = 4;

    private static final int GOLD = 0xFFFFD166;
    private static final int GOLD_HI = 0xFFFFE7A6;
    private static final int INK = 0xFF221A05;
    private static final int WHITE = 0xFFFFFFFF;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint.FontMetrics fm = new Paint.FontMetrics();
    private final Path iconPath = new Path();
    private final RectF r = new RectF();
    private final RectF iconRect = new RectF();
    private final Random rnd = new Random();

    private final ArrayList<Block> blocks = new ArrayList<>();
    private final ArrayList<Particle> dust = new ArrayList<>();
    private final ArrayList<Debris> falling = new ArrayList<>();
    private final ArrayList<FloatText> floats = new ArrayList<>();
    private final ArrayList<Deco> decos = new ArrayList<>();

    private Typeface tfBlack;
    private Typeface tfBold;
    private Typeface tfMed;

    private float w, h, u, d;
    private float bh, groundY, baseW;

    private int state = MENU;
    private float time;

    private float cam, camTarget;
    private float shakeTime, shakeDur, shakeMag;
    private float flash;
    private float ringT = 99f, ringX, ringY;

    private int score, combo, runBestCombo, perfects;
    private int best, games, streakBest;
    private boolean soundOn, vibOn;
    private boolean newRecord;
    private float overT, overScore;

    private float scorePulse, comboTimer;
    private int comboShown;
    private boolean showHint;
    private float tapLock;

    private boolean moving;
    private float mx, mw, mvx;
    private int mdir;
    private float speed;

    private float skyHue = 200f, skyTarget = 200f;
    private Shader skyShader;
    private Shader sunShader;
    private float[] stars;

    private final RectF btnRect = new RectF();
    private final RectF soundRect = new RectF();
    private final RectF retryRect = new RectF();
    private final RectF menuRect = new RectF();
    private final RectF skinsRect = new RectF();
    private final RectF leadersRect = new RectF();
    private final RectF privacyRect = new RectF();
    private final RectF backRect = new RectF();
    private final RectF globalRect = new RectF();
    private final RectF doubleRect = new RectF();
    private final RectF dialogAdRect = new RectF();
    private final RectF dialogCoinRect = new RectF();
    private final RectF dialogCancelRect = new RectF();
    private final RectF[] cardRects = new RectF[6];
    private final RectF pagePrevRect = new RectF();
    private final RectF pageNextRect = new RectF();
    private final RectF retryGlobalRect = new RectF();
    private final Path clipPath = new Path();

    private final GameHost host;
    private final Skin[] skins;
    private final boolean[] unlocked;
    private final ScoreStore scoreStore;
    private List<ScoreStore.Entry> board;
    private final List<GlobalLeaderboard.Entry> globalTop = new ArrayList<>();
    private int skinIndex;
    private int skinPage;
    private int coins;
    private int runCoins;
    private boolean coinsDoubled;
    private int dialogSkin = -1;
    private boolean adPending;
    private boolean transitioning;
    private boolean globalMode;
    private boolean globalLoading;
    private boolean globalLoaded;
    private int globalTotal;
    private String globalError;
    private String playerName = "";
    private String message;
    private float messageT;

    private SharedPreferences prefs;
    private SoundPool sounds;
    private int sTap, sPerfect, sOver, sMilestone, sUi;
    private Vibrator vibrator;

    private boolean paused;
    private long lastNanos;
    private boolean framePosted;

    private String txtTagline, txtPlay, txtBest, txtScoreLabel, txtGameOver, txtNewRecord,
            txtStreak, txtRetry, txtMenu, txtHint, txtPerfect, txtTapHint, txtFirstRun,
            txtSkins, txtLeaders, txtCoins, txtWatchAd, txtCancel, txtSelected, txtSelect,
            txtLocked, txtSkinStoreHint, txtAdBadge, txtAdLoading, txtAdFailed,
            txtSkinUnlocked, txtSkinSelected, txtNotEnoughCoins,
            txtDoubleCoins, txtDoubleHint, txtLocalBoard, txtGlobalBoard, txtLeaderboardEmpty,
            txtYou, txtPrivacy, txtBack, txtTitleSkins, txtTitleLeaders, txtAdsFooter,
            txtCoinsDoubled, txtCoinsBadge, txtCoinsOnly, txtWider, txtMaxWidth,
            txtGlobalTab, txtLocalTab, txtGlobalLoading, txtGlobalError, txtGlobalEmpty,
            txtGlobalTotal, txtGlobalRetry;

    private final float[] hsv = new float[3];

    // ------------------------------------------------------------------ lifecycle

    public GameView(Context context, GameHost host) {
        super(context);
        this.host = host;
        setFocusable(true);
        setKeepScreenOn(true);

        d = getResources().getDisplayMetrics().density;
        if (d <= 0f) d = 2f;

        tfBlack = Typeface.create("sans-serif-black", Typeface.BOLD);
        tfBold = Typeface.create("sans-serif", Typeface.BOLD);
        tfMed = Typeface.create("sans-serif-medium", Typeface.NORMAL);

        prefs = context.getSharedPreferences("skystack", Context.MODE_PRIVATE);
        best = prefs.getInt("best", 0);
        games = prefs.getInt("games", 0);
        streakBest = prefs.getInt("streak", 0);
        soundOn = prefs.getBoolean("sound", true);
        vibOn = prefs.getBoolean("vib", true);
        coins = Math.max(0, prefs.getInt("coins", 0));

        skins = Skin.create(getResources());
        unlocked = new boolean[skins.length];
        unlocked[0] = true;
        for (int i = 1; i < skins.length; i++) {
            unlocked[i] = prefs.getBoolean("skin_" + skins[i].id, false);
        }
        skinIndex = prefs.getInt("skin", 0);
        if (skinIndex < 0 || skinIndex >= skins.length || !unlocked[skinIndex]) skinIndex = 0;
        skinPage = skinIndex / 6;

        scoreStore = new ScoreStore(context);
        board = scoreStore.load();
        for (int i = 0; i < cardRects.length; i++) cardRects[i] = new RectF();

        txtTagline = getResources().getString(R.string.tagline);
        txtPlay = getResources().getString(R.string.play);
        txtBest = getResources().getString(R.string.best);
        txtScoreLabel = getResources().getString(R.string.score_label);
        txtGameOver = getResources().getString(R.string.game_over);
        txtNewRecord = getResources().getString(R.string.new_record);
        txtStreak = getResources().getString(R.string.streak);
        txtRetry = getResources().getString(R.string.retry);
        txtMenu = getResources().getString(R.string.menu);
        txtHint = getResources().getString(R.string.hint);
        txtPerfect = getResources().getString(R.string.perfect);
        txtTapHint = getResources().getString(R.string.tap_hint);
        txtFirstRun = getResources().getString(R.string.first_run);
        txtSkins = getResources().getString(R.string.skins);
        txtLeaders = getResources().getString(R.string.leaders);
        txtCoins = getResources().getString(R.string.coins);
        txtWatchAd = getResources().getString(R.string.watch_ad);
        txtCancel = getResources().getString(R.string.cancel);
        txtSelected = getResources().getString(R.string.selected);
        txtSelect = getResources().getString(R.string.select);
        txtLocked = getResources().getString(R.string.locked);
        txtSkinStoreHint = getResources().getString(R.string.skin_store_hint);
        txtAdBadge = getResources().getString(R.string.ad_badge);
        txtAdLoading = getResources().getString(R.string.ad_loading);
        txtAdFailed = getResources().getString(R.string.ad_failed);
        txtSkinUnlocked = getResources().getString(R.string.skin_unlocked);
        txtSkinSelected = getResources().getString(R.string.skin_selected);
        txtNotEnoughCoins = getResources().getString(R.string.not_enough_coins);
        txtDoubleCoins = getResources().getString(R.string.double_coins);
        txtDoubleHint = getResources().getString(R.string.double_coins_hint);
        txtLocalBoard = getResources().getString(R.string.local_leaderboard);
        txtGlobalBoard = getResources().getString(R.string.global_leaderboard);
        txtLeaderboardEmpty = getResources().getString(R.string.leaderboard_empty);
        txtYou = getResources().getString(R.string.you);
        txtPrivacy = getResources().getString(R.string.privacy_options);
        txtBack = getResources().getString(R.string.back);
        txtTitleSkins = getResources().getString(R.string.title_skins);
        txtTitleLeaders = getResources().getString(R.string.title_leaders);
        txtAdsFooter = getResources().getString(R.string.ads_footer);
        txtCoinsDoubled = getResources().getString(R.string.coins_doubled);
        txtCoinsBadge = getResources().getString(R.string.coins_badge);
        txtCoinsOnly = getResources().getString(R.string.coins_only);
        txtWider = getResources().getString(R.string.wider);
        txtMaxWidth = getResources().getString(R.string.max_width);
        txtGlobalTab = getResources().getString(R.string.global_tab);
        txtLocalTab = getResources().getString(R.string.local_tab);
        txtGlobalLoading = getResources().getString(R.string.global_loading);
        txtGlobalError = getResources().getString(R.string.global_error);
        txtGlobalEmpty = getResources().getString(R.string.global_empty);
        txtGlobalTotal = getResources().getString(R.string.global_total);
        txtGlobalRetry = getResources().getString(R.string.global_retry);

        initAudio(context);
        if (host != null) host.onScreenChanged(true);
    }

    private void initAudio(Context context) {
        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            sounds = new SoundPool.Builder().setMaxStreams(8).setAudioAttributes(attrs).build();
            sTap = sounds.load(context, R.raw.tap, 1);
            sPerfect = sounds.load(context, R.raw.perfect, 1);
            sOver = sounds.load(context, R.raw.over, 1);
            sMilestone = sounds.load(context, R.raw.milestone, 1);
            sUi = sounds.load(context, R.raw.ui, 1);
        } catch (Exception ignored) {
            sounds = null;
        }
        try {
            vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && !vibrator.hasVibrator()) vibrator = null;
        } catch (Exception ignored) {
            vibrator = null;
        }
    }

    private void sfx(int id, float rate, float volume) {
        if (!soundOn || sounds == null || id == 0) return;
        try {
            if (rate < 0.5f) rate = 0.5f;
            if (rate > 2f) rate = 2f;
            sounds.play(id, volume, volume, 0, 0, rate);
        } catch (Exception ignored) {
        }
    }

    private void buzz(int ms) {
        if (!vibOn || vibrator == null) return;
        try {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        paused = false;
        postFrame();
    }

    @Override
    protected void onDetachedFromWindow() {
        Choreographer.getInstance().removeFrameCallback(this);
        framePosted = false;
        if (sounds != null) {
            try {
                sounds.release();
            } catch (Exception ignored) {
            }
            sounds = null;
        }
        super.onDetachedFromWindow();
    }

    public void onPauseGame() {
        paused = true;
        saveProgress();
    }

    public void onResumeGame() {
        paused = false;
        lastNanos = 0;
        postFrame();
    }

    private void postFrame() {
        if (!framePosted && !paused && isAttachedToWindow()) {
            framePosted = true;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        framePosted = false;
        if (paused || !isAttachedToWindow()) return;

        if (lastNanos == 0) {
            lastNanos = frameTimeNanos;
        }
        float dt = (frameTimeNanos - lastNanos) / 1_000_000_000f;
        lastNanos = frameTimeNanos;
        if (dt < 0f) dt = 0f;
        if (dt > 0.05f) dt = 0.05f;

        update(dt);
        invalidate();
        postFrame();
    }

    private void saveProgress() {
        if (prefs == null) return;
        SharedPreferences.Editor e = prefs.edit()
                .putInt("best", best)
                .putInt("games", games)
                .putInt("streak", streakBest)
                .putBoolean("sound", soundOn)
                .putBoolean("vib", vibOn)
                .putInt("coins", coins)
                .putInt("skin", skinIndex);
        for (int i = 0; i < skins.length; i++) {
            e.putBoolean("skin_" + skins[i].id, unlocked[i]);
        }
        e.apply();
    }

    private void setState(int next) {
        state = next;
        if (host != null) {
            host.onScreenChanged(next == MENU || next == SKINS || next == LEADERS);
        }
    }

    private Skin skin() {
        return skins[skinIndex];
    }

    private int accentColor() {
        return skins[skinIndex].accent;
    }

    private void showMessage(String text) {
        message = text;
        messageT = 2.2f;
    }

    public boolean handleBack() {
        if (adPending || transitioning) return true;
        if (state == SKINS && dialogSkin >= 0) {
            dialogSkin = -1;
            return true;
        }
        if (state != MENU) {
            toMenu();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void onSizeChanged(int nw, int nh, int ow, int oh) {
        super.onSizeChanged(nw, nh, ow, oh);
        w = nw;
        h = nh;
        u = Math.min(w, h);
        if (w <= 0 || h <= 0) return;

        bh = Math.min(h * 0.052f, w * 0.088f);
        bh = Math.max(bh, 24f * d);
        groundY = h * 0.86f;
        baseW = w * 0.66f;

        buildBackground();
    }

    private void buildBackground() {
        buildSky();
        sunShader = new RadialGradient(w * 0.84f, h * 0.13f, w * 0.55f,
                new int[]{0x26FFFFFF, 0x0BFFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
        stars = new float[40 * 4];
        for (int i = 0; i < 40; i++) {
            stars[i * 4] = rnd.nextFloat() * w;
            stars[i * 4 + 1] = rnd.nextFloat() * h * 1.3f;
            stars[i * 4 + 2] = (0.9f + rnd.nextFloat() * 1.7f) * d;
            stars[i * 4 + 3] = 0.10f + rnd.nextFloat() * 0.32f;
        }

        buildDecos();
    }

    private void buildSky() {
        if (w <= 0 || h <= 0) return;
        skyShader = new LinearGradient(0, 0, 0, h,
                skyTop(skyHue), skyBottom(skyHue), Shader.TileMode.CLAMP);
    }

    private int skyTop(float hue) {
        Skin s = skin();
        hsv[0] = (hue + 360f) % 360f;
        hsv[1] = s.skyTopSat;
        hsv[2] = s.skyTopVal;
        return Color.HSVToColor(hsv);
    }

    private int skyBottom(float hue) {
        Skin s = skin();
        hsv[0] = (hue + 18f) % 360f;
        hsv[1] = s.skyBottomSat;
        hsv[2] = s.skyBottomVal;
        return Color.HSVToColor(hsv);
    }

    private int blockColor(int level) {
        return blockColor(skin(), level);
    }

    private int blockColor(Skin s, int level) {
        float hue = (s.baseHue + level * s.hueStep) % 360f;
        boolean bright = (level % 2 == 0);
        hsv[0] = (hue + (bright ? 0f : 12f)) % 360f;
        hsv[1] = bright ? s.lightSat : s.darkSat;
        hsv[2] = bright ? s.lightVal : s.darkVal;
        return Color.HSVToColor(hsv);
    }

    private static int withAlpha(int color, float k) {
        int a = (int) (Color.alpha(color) * clamp01(k));
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private static float easeOut(float x) {
        float inv = 1f - clamp01(x);
        return 1f - inv * inv * inv;
    }

    // ------------------------------------------------------------------ game flow

    private void startGame() {
        if (w <= 0 || h <= 0) return;

        setState(PLAY);
        score = 0;
        combo = 0;
        runBestCombo = 0;
        perfects = 0;
        newRecord = false;
        overT = 0f;
        overScore = 0f;
        comboShown = 0;
        comboTimer = 0f;
        scorePulse = 0f;
        tapLock = 0.06f;
        flash = 0f;
        shakeTime = 0f;
        shakeMag = 0f;
        ringT = 99f;
        runCoins = 0;
        coinsDoubled = false;
        dialogSkin = -1;
        adPending = false;
        transitioning = false;
        message = null;
        messageT = 0f;

        blocks.clear();
        dust.clear();
        falling.clear();
        floats.clear();

        cam = 0f;
        camTarget = 0f;
        skyHue = skin().baseHue;
        skyTarget = skin().baseHue;
        buildSky();

        baseW = w * 0.66f;
        blocks.add(new Block((w - baseW) * 0.5f, baseW, 0, blockColor(0), false));

        games++;
        prefs.edit().putInt("games", games).apply();

        showHint = games <= 3;
        spawnNext(rnd.nextBoolean() ? 1 : -1);
        sfx(sUi, 1.05f, 0.55f);
    }

    private void spawnNext(int side) {
        if (blocks.isEmpty()) return;
        Block top = blocks.get(blocks.size() - 1);
        mw = top.width;
        mdir = side >= 0 ? 1 : -1;
        speed = speedFor(top.level + 1);
        mvx = mdir * speed;
        mx = mdir > 0 ? minX() : maxX();
        moving = true;
    }

    private float minX() {
        return -mw * 0.25f;
    }

    private float maxX() {
        return w - mw * 0.75f;
    }

    private float speedFor(int level) {
        float v = w * (0.32f + Math.min(level, 70) * 0.0065f);
        return Math.min(v, w * 0.72f);
    }

    private float perfectTol() {
        return Math.max(6f * d, w * 0.015f);
    }

    private float minOverlap() {
        return Math.max(12f * d, w * 0.055f);
    }

    private float camTargetFor(int level) {
        float desiredTop = h * 0.46f;
        return Math.max(0f, level * bh - (groundY - desiredTop - bh));
    }

    private float contactY(int level) {
        return groundY - level * bh + cam;
    }

    private float movingTopY() {
        int lvl = blocks.get(blocks.size() - 1).level + 1;
        return groundY - lvl * bh + cam - bh;
    }

    private void place() {
        if (!moving || state != PLAY || blocks.isEmpty()) return;

        Block top = blocks.get(blocks.size() - 1);
        float left = Math.max(mx, top.x);
        float right = Math.min(mx + mw, top.x + top.width);
        float overlap = right - left;

        boolean perfect = Math.abs(mx - top.x) <= perfectTol();
        if (!perfect && overlap < minOverlap()) {
            fail();
            return;
        }
        float nx, nw;
        int gain;

        if (perfect) {
            nx = top.x;
            nw = top.width;
            combo++;
            if (combo > runBestCombo) runBestCombo = combo;
            perfects++;
            gain = 1 + Math.min(combo, 10);
            comboShown = combo;
            comboTimer = 0.95f;

            // Every 4th perfect in a row restores one unit of width.
            // The block never grows beyond the initial platform width.
            if (combo == 4 || combo == 8) {
                float grow = Math.max(12f * d, w * 0.022f);
                if (nw < baseW - 0.5f) {
                    float oldWidth = nw;
                    nw = Math.min(baseW, nw + grow);
                    nx -= (nw - oldWidth) * 0.5f;
                    if (nx < 0f) nx = 0f;
                    if (nx + nw > w) nx = Math.max(0f, w - nw);
                    int ly = top.level + 1;
                    floats.add(new FloatText(txtWider, nx + nw * 0.5f,
                            contactY(ly) - bh * 1.45f, accentColor()));
                    flash = Math.max(flash, 0.10f);
                    sfx(sMilestone, 1.15f, 0.65f);
                } else {
                    floats.add(new FloatText(txtMaxWidth, nx + nw * 0.5f,
                            contactY(top.level + 1) - bh * 1.45f, 0xAFFFFFFF));
                }
            }
            effectsPerfect(nx, nw, top.level + 1);
        } else {
            nx = left;
            nw = overlap;
            combo = 0;
            gain = 1;
            addTrimDebris(top, nx, nw, top.level + 1);
            effectsNormal(nx, nw, top.level + 1);
        }

        score += gain;
        scorePulse = 1f;

        Block nb = new Block(nx, nw, top.level + 1, blockColor(top.level + 1), perfect);
        blocks.add(nb);

        camTarget = camTargetFor(nb.level);
        skyTarget = (skin().baseHue + nb.level * skin().hueStep) % 360f;
        if (nb.level % 6 == 0) sfx(sMilestone, 1f, 0.5f);

        floats.add(new FloatText("+" + gain, nx + nw * 0.5f,
                contactY(nb.level) - bh * 0.75f, perfect ? accentColor() : 0xE6FFFFFF));

        moving = false;
        spawnNext(-mdir);
    }

    private void addTrimDebris(Block top, float nx, float nw, int level) {
        float bw = mw;
        float x, wd;
        if (mx < top.x) {
            x = mx;
            wd = top.x - mx;
        } else {
            x = nx + nw;
            wd = (mx + bw) - (nx + nw);
        }
        if (wd < 1f) return;
        float vy = -h * 0.045f;
        float vx = (mx < top.x ? -1f : 1f) * w * 0.10f;
        addDebris(x, contactY(level) - bh, wd, bh, vx, vy, blockColor(level));
    }

    private void addDebris(float x, float y, float wd, float hh, float vx, float vy, int color) {
        Debris q = new Debris();
        q.x = x;
        q.y = y;
        q.w = wd;
        q.h = hh;
        q.vx = vx;
        q.vy = vy;
        q.color = color;
        q.rot = 0f;
        q.vr = (rnd.nextFloat() * 2f - 1f) * 4.5f;
        q.life = q.maxLife = 2.6f;
        falling.add(q);
    }

    private void shake(float mag, float dur) {
        shakeMag = Math.max(shakeMag, mag);
        shakeDur = dur;
        shakeTime = dur;
    }

    private void effectsNormal(float nx, float nw, int level) {
        float cy = contactY(level);
        int col = blockColor(level);
        spawnDust(nx, cy, 0xCCFFFFFF, 7, w * 0.10f, 1.2f);
        spawnDust(nx + nw, cy, 0xCCFFFFFF, 7, w * 0.10f, 1.2f);
        spawnDust(nx + nw * 0.5f, cy, col, 4, w * 0.06f, 1f);
        shake(w * 0.0045f, 0.14f);
        flash = Math.max(flash, 0.06f);
        sfx(sTap, 1f + (level % 10) * 0.035f, 0.75f);
        buzz(7);
    }

    private void effectsPerfect(float nx, float nw, int level) {
        float cy = contactY(level);
        for (int i = 0; i < 22; i++) {
            Particle q = new Particle();
            q.x = nx + rnd.nextFloat() * nw;
            q.y = cy + (rnd.nextFloat() * 2f - 1f) * bh * 0.25f;
            float ang = rnd.nextFloat() * (float) Math.PI * 2f;
            float sp = w * (0.05f + rnd.nextFloat() * 0.22f);
            q.vx = (float) Math.cos(ang) * sp;
            q.vy = (float) Math.sin(ang) * sp - w * 0.05f;
            q.g = w * 0.30f;
            q.life = q.maxLife = 0.35f + rnd.nextFloat() * 0.55f;
            q.size = (1.5f + rnd.nextFloat() * 3.5f) * d;
            q.color = rnd.nextBoolean() ? accentColor() : WHITE;
            dust.add(q);
        }
        ringX = nx + nw * 0.5f;
        ringY = cy;
        ringT = 0f;

        shake(w * 0.008f, 0.22f);
        flash = Math.max(flash, 0.16f);
        sfx(sPerfect, 1f + Math.min(combo, 9) * 0.07f, 0.9f);
        buzz(16);
    }

    private void spawnDust(float x, float y, int color, int count, float power, float up) {
        for (int i = 0; i < count; i++) {
            Particle q = new Particle();
            q.x = x + (rnd.nextFloat() * 2f - 1f) * w * 0.006f;
            q.y = y + (rnd.nextFloat() * 2f - 1f) * bh * 0.12f;
            q.vx = (rnd.nextFloat() * 2f - 1f) * power;
            q.vy = -(0.2f + rnd.nextFloat()) * power * 0.9f * up;
            q.g = power * 2.6f;
            q.life = q.maxLife = 0.22f + rnd.nextFloat() * 0.38f;
            q.size = (1.2f + rnd.nextFloat() * 3f) * d;
            q.color = color;
            dust.add(q);
        }
        if (dust.size() > 160) {
            for (int i = dust.size() - 1; i >= 160; i--) dust.remove(i);
        }
    }

    private void fail() {
        if (state != PLAY) return;

        if (moving) {
            addDebris(mx, movingTopY(), mw, bh, mvx * 0.35f, -h * 0.03f,
                    blockColor(blocks.get(blocks.size() - 1).level + 1));
        }
        moving = false;
        setState(OVER);
        overT = 0f;
        overScore = 0f;
        comboTimer = 0f;
        tapLock = 0f;
        transitioning = false;

        newRecord = score > best;
        if (newRecord) best = score;
        if (runBestCombo > streakBest) streakBest = runBestCombo;

        runCoins = 2 + score / 3 + perfects + runBestCombo / 2;
        if (newRecord) runCoins += 5;
        coinsDoubled = false;
        coins += runCoins;

        if (score > 0) {
            scoreStore.add(score, runBestCombo);
            board = scoreStore.load();
            if (host != null) host.submitScore(score);
        }
        if (host != null) host.noteRunFinished();

        saveProgress();

        shake(w * 0.012f, 0.42f);
        flash = Math.max(flash, 0.10f);
        sfx(sOver, 1f, 0.95f);
        buzz(80);
    }

    private void toMenu() {
        setState(MENU);
        moving = false;
        blocks.clear();
        dust.clear();
        falling.clear();
        floats.clear();
        combo = 0;
        comboTimer = 0f;
        overT = 0f;
        cam = 0f;
        camTarget = 0f;
        skyTarget = skin().baseHue;
        dialogSkin = -1;
        adPending = false;
        transitioning = false;
        message = null;
        messageT = 0f;
        if (score > best) best = score;
        if (runBestCombo > streakBest) streakBest = runBestCombo;
        saveProgress();
    }

    private void toggleSound() {
        soundOn = !soundOn;
        prefs.edit().putBoolean("sound", soundOn).apply();
        if (soundOn) sfx(sUi, 1.25f, 0.6f);
    }

    // ------------------------------------------------------------------ update

    private void update(float dt) {
        time += dt;
        tapLock = Math.max(0f, tapLock - dt);
        scorePulse = Math.max(0f, scorePulse - dt * 3.6f);
        comboTimer = Math.max(0f, comboTimer - dt);
        messageT = Math.max(0f, messageT - dt);
        flash = Math.max(0f, flash - dt * 2.7f);
        ringT += dt;
        shakeTime = Math.max(0f, shakeTime - dt);
        if (shakeTime <= 0f) shakeMag = 0f;

        float da = ((skyTarget - skyHue + 540f) % 360f) - 180f;
        if (Math.abs(da) > 0.05f) {
            skyHue = (skyHue + da * Math.min(1f, dt * 2.2f) + 360f) % 360f;
            if (Math.abs(da) > 1.2f) buildSky();
        }

        if (state == MENU || state == SKINS || state == LEADERS) {
            updateDecos(dt);
        } else if (state == PLAY) {
            if (moving) {
                mx += mvx * dt;
                if (mx < minX()) {
                    mx = minX();
                    mvx = Math.abs(mvx);
                } else if (mx > maxX()) {
                    mx = maxX();
                    mvx = -Math.abs(mvx);
                }
                mdir = mvx >= 0f ? 1 : -1;
            }
            cam += (camTarget - cam) * Math.min(1f, dt * 9f);
            if (Math.abs(camTarget - cam) < 0.3f) cam = camTarget;
        } else if (state == OVER) {
            overT += dt;
            overScore = score * easeOut(Math.min(1f, overT / 0.6f));
            cam += (camTarget - cam) * Math.min(1f, dt * 5f);
        }

        updateEffects(dt);
    }

    private void updateEffects(float dt) {
        for (int i = dust.size() - 1; i >= 0; i--) {
            Particle q = dust.get(i);
            q.life -= dt;
            if (q.life <= 0f) {
                dust.remove(i);
                continue;
            }
            q.vy += q.g * dt;
            q.x += q.vx * dt;
            q.y += q.vy * dt;
        }

        for (int i = falling.size() - 1; i >= 0; i--) {
            Debris q = falling.get(i);
            q.life -= dt;
            if (q.life <= 0f || q.y > h + 400f) {
                falling.remove(i);
                continue;
            }
            q.vy += h * 1.15f * dt;
            q.x += q.vx * dt;
            q.y += q.vy * dt;
            q.rot += q.vr * dt;
        }

        for (int i = floats.size() - 1; i >= 0; i--) {
            FloatText q = floats.get(i);
            q.life -= dt;
            if (q.life <= 0f) {
                floats.remove(i);
                continue;
            }
            q.y -= h * 0.035f * dt;
        }
    }

    private void updateDecos(float dt) {
        for (int i = 0; i < decos.size(); i++) {
            Deco q = decos.get(i);
            q.y -= q.speed * dt;
            if (q.y < -q.w * 0.4f) {
                q.y = h + q.w * (0.3f + rnd.nextFloat() * 0.9f);
                placeDeco(q);
            }
        }
    }

    private void buildDecos() {
        decos.clear();
        int n = 9;
        for (int i = 0; i < n; i++) {
            Deco q = new Deco();
            q.y = rnd.nextFloat() * h;
            placeDeco(q);
            decos.add(q);
        }
    }

    private void placeDeco(Deco q) {
        q.w = u * (0.08f + rnd.nextFloat() * 0.10f);
        boolean left = rnd.nextBoolean();
        if (left) {
            q.x = rnd.nextFloat() * w * 0.20f;
        } else {
            q.x = w - q.w - rnd.nextFloat() * w * 0.20f;
        }
        q.color = blockColor(rnd.nextInt(18));
        q.speed = u * (0.015f + rnd.nextFloat() * 0.025f);
        q.alpha = 0.030f + rnd.nextFloat() * 0.040f;
        q.phase = rnd.nextFloat() * 6.28f;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        if (w <= 0f || h <= 0f) return;

        drawSky(cv);

        if (state == MENU) {
            drawDecos(cv);
            drawMenu(cv);
        } else if (state == SKINS) {
            drawDecos(cv);
            drawSkins(cv);
        } else if (state == LEADERS) {
            drawDecos(cv);
            drawLeaders(cv);
        } else {
            float sx = 0f, sy = 0f;
            if (shakeTime > 0f && shakeDur > 0f) {
                float k = shakeTime / shakeDur;
                float m = shakeMag * k * k;
                sx = (rnd.nextFloat() * 2f - 1f) * m;
                sy = (rnd.nextFloat() * 2f - 1f) * m;
            }
            cv.save();
            cv.translate(sx, sy);
            drawWorld(cv);
            cv.restore();

            if (state == PLAY) {
                drawHud(cv);
            } else {
                drawOver(cv);
            }
        }

        if (flash > 0.001f) {
            p.setColor(WHITE);
            p.setAlpha((int) (Math.min(1f, flash * 1.5f) * 255f));
            cv.drawRect(0, 0, w, h, p);
            p.setAlpha(255);
        }

        drawMessage(cv);
        if (adPending) drawAdOverlay(cv);
    }

    private void drawSky(Canvas cv) {
        p.setAlpha(255);
        p.setStyle(Paint.Style.FILL);
        if (skyShader != null) {
            p.setShader(skyShader);
            cv.drawRect(0, 0, w, h, p);
            p.setShader(null);
        } else {
            p.setColor(0xFF0B1020);
            cv.drawRect(0, 0, w, h, p);
        }

        float period = h * 1.3f;
        for (int i = 0; i < 40; i++) {
            float yy = stars[i * 4 + 1] - cam * 0.08f;
            yy = yy % period;
            if (yy < 0f) yy += period;
            yy -= h * 0.08f;
            if (yy < -8f || yy > h + 8f) continue;
            float tw = 0.65f + 0.35f * (float) Math.sin(time * 1.1f + i * 0.7f);
            p.setColor(WHITE);
            p.setAlpha((int) (clamp01(stars[i * 4 + 3] * tw) * 255f));
            cv.drawCircle(stars[i * 4], yy, stars[i * 4 + 2], p);
        }
        p.setAlpha(255);

        if (sunShader != null) {
            p.setShader(sunShader);
            cv.drawCircle(w * 0.84f, h * 0.13f, w * 0.55f, p);
            p.setShader(null);
        }

        p.setColor(0x08FFFFFF);
        p.setAlpha(8);
        cv.drawCircle(w * 0.14f + (float) Math.sin(time * 0.15f) * w * 0.02f, h * 0.72f, w * 0.32f, p);
        p.setColor(0x05FFFFFF);
        p.setAlpha(5);
        cv.drawCircle(w * 0.95f, h * 0.30f + (float) Math.cos(time * 0.12f) * h * 0.02f, w * 0.26f, p);
        p.setAlpha(255);
        drawSkinAmbient(cv);
    }

    private void drawDecos(Canvas cv) {
        for (int i = 0; i < decos.size(); i++) {
            Deco q = decos.get(i);
            float x = q.x + (float) Math.sin(time * 0.35f + q.phase) * w * 0.018f;
            float hh = q.w * 0.22f;
            r.set(x, q.y, x + q.w, q.y + hh);
            p.setColor(q.color);
            p.setAlpha((int) (q.alpha * 255f));
            cv.drawRoundRect(r, hh * 0.22f, hh * 0.22f, p);

            p.setColor(WHITE);
            p.setAlpha((int) (q.alpha * 0.5f * 255f));
            cv.drawRoundRect(x + hh * 0.2f, q.y + hh * 0.15f, x + q.w - hh * 0.2f,
                    q.y + hh * 0.42f, hh * 0.12f, hh * 0.12f, p);
        }
        p.setAlpha(255);
    }

    private void drawWorld(Canvas cv) {
        p.setAlpha(255);
        p.setStyle(Paint.Style.FILL);
        float baseBottom = groundY + cam;
        if (baseBottom < h + bh * 2f) {
            p.setColor(0x2A000000);
            p.setAlpha(42);
            r.set(w * 0.5f - baseW * 0.88f, baseBottom - bh * 0.12f,
                    w * 0.5f + baseW * 0.88f, baseBottom + bh * 0.44f);
            cv.drawOval(r, p);

            float pw = baseW * 1.16f;
            float ph = bh * 0.15f;
            r.set(w * 0.5f - pw * 0.5f, baseBottom - ph * 0.25f, w * 0.5f + pw * 0.5f,
                    baseBottom + ph * 0.85f);
            p.setColor(0xFF0A1326);
            p.setAlpha(255);
            cv.drawRoundRect(r, ph * 0.30f, ph * 0.30f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f * d);
            p.setColor(0x1AFFFFFF);
            cv.drawRoundRect(r, ph * 0.30f, ph * 0.30f, p);
            p.setStyle(Paint.Style.FILL);
        }
        p.setAlpha(255);

        for (int i = 0; i < blocks.size(); i++) {
            Block b = blocks.get(i);
            float bottom = groundY - b.level * bh + cam;
            float top = bottom - bh;
            if (top > h + bh || bottom < -bh) continue;
            drawBlock(cv, b.x, top, b.width, b.color, b.perfect, 1f);
        }

        for (int i = 0; i < falling.size(); i++) {
            Debris q = falling.get(i);
            float a = Math.min(1f, q.life / 0.4f);
            cv.save();
            cv.translate(q.x + q.w * 0.5f, q.y + q.h * 0.5f);
            cv.rotate(q.rot);
            p.setColor(q.color);
            p.setAlpha((int) (a * 255f));
            r.set(-q.w * 0.5f, -q.h * 0.5f, q.w * 0.5f, q.h * 0.5f);
            cv.drawRoundRect(r, bh * 0.08f, bh * 0.08f, p);
            p.setColor(WHITE);
            p.setAlpha((int) (a * 0.22f * 255f));
            cv.drawRect(-q.w * 0.42f, -q.h * 0.5f + bh * 0.08f, q.w * 0.42f,
                    -q.h * 0.5f + bh * 0.22f, p);
            cv.restore();
        }
        p.setAlpha(255);

        if (state == PLAY && moving) {
            int lvl = blocks.get(blocks.size() - 1).level + 1;
            float top = movingTopY();
            int col = blockColor(lvl);
            for (int k = 3; k >= 1; k--) {
                drawBlock(cv, mx - mvx * 0.016f * k, top, mw, col, false, 0.05f * (4 - k));
            }
            drawBlock(cv, mx, top, mw, col, false, 1f);
        }

        for (int i = 0; i < dust.size(); i++) {
            Particle q = dust.get(i);
            float a = Math.max(0f, q.life / q.maxLife);
            p.setColor(q.color);
            p.setAlpha((int) (a * 255f));
            cv.drawCircle(q.x, q.y, q.size, p);
        }
        p.setAlpha(255);

        for (int i = 0; i < floats.size(); i++) {
            FloatText q = floats.get(i);
            float a = Math.min(1f, q.life / 0.5f);
            text(cv, q.text, q.x, q.y, u * 0.045f, withAlpha(q.color, a), tfBlack);
        }

        if (ringT < 0.55f) {
            float k = ringT / 0.55f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth((1f - k) * 5f * d + 1f);
            p.setColor(withAlpha(accentColor(), (1f - k) * 0.8f));
            cv.drawCircle(ringX, ringY, w * 0.02f + k * w * 0.20f, p);
            p.setStyle(Paint.Style.FILL);
            p.setAlpha(255);
        }

        if (state == PLAY && moving && showHint && score < 2) {
            float a = 0.55f + 0.35f * (float) Math.sin(time * 4.2f);
            float hy = movingTopY() - u * 0.055f;
            if (hy > u * 0.16f) {
                text(cv, txtHint, w * 0.5f, hy, u * 0.025f, withAlpha(accentColor(), a), tfBold);
            }
        }
    }

    private void drawBlock(Canvas cv, float x, float yTop, float bw, int color,
                           boolean perfect, float alpha) {
        if (bw < 0.5f) return;
        float rad = Math.min(bh * 0.10f, 7f * d);
        r.set(x, yTop, x + bw, yTop + bh);

        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setAlpha((int) (clamp01(alpha) * 255f));
        cv.drawRoundRect(r, rad, rad, p);

        p.setColor(WHITE);
        p.setAlpha((int) (0x2E * clamp01(alpha)));
        cv.drawRoundRect(x + rad * 0.5f, yTop + rad * 0.35f, x + bw - rad * 0.5f,
                yTop + bh * 0.19f, rad * 0.6f, rad * 0.6f, p);

        p.setColor(0xFF000000);
        p.setAlpha((int) (0x24 * clamp01(alpha)));
        cv.drawRect(x, yTop + bh * 0.87f, x + bw, yTop + bh, p);

        drawBlockPattern(cv, x, yTop, bw, bh, rad, skin(), alpha);

        if (perfect) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.2f * d);
            p.setColor(accentColor());
            p.setAlpha((int) (195f * clamp01(alpha)));
            cv.drawRoundRect(r, rad, rad, p);
            p.setStyle(Paint.Style.FILL);
        }
        p.setAlpha(255);
    }

    private void drawBlockPattern(Canvas cv, float x, float yTop, float bw, float bh,
                                  float rad, Skin s, float alpha) {
        if (s.pattern == Skin.PAT_NONE || bw < 8f || bh < 6f) return;
        float a = clamp01(alpha);
        r.set(x, yTop, x + bw, yTop + bh);
        clipPath.reset();
        clipPath.addRoundRect(r, rad, rad, Path.Direction.CW);
        cv.save();
        cv.clipPath(clipPath);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStrokeWidth(Math.max(1f, 1.2f * d));
        switch (s.pattern) {
            case Skin.PAT_BRICK: {
                p.setColor(withAlpha(0x66000000, a));
                float row = bh * 0.42f;
                for (float yy = yTop + row; yy < yTop + bh; yy += row) {
                    cv.drawLine(x, yy, x + bw, yy, p);
                }
                p.setColor(withAlpha(0x44000000, a));
                int rowIndex = 0;
                for (float yy = yTop; yy < yTop + bh; yy += row) {
                    float offset = (rowIndex % 2 == 0) ? 0f : bw * 0.25f;
                    for (float xx = x + offset; xx < x + bw; xx += bw * 0.50f) {
                        cv.drawLine(xx, yy, xx, Math.min(yTop + bh, yy + row), p);
                    }
                    rowIndex++;
                }
                p.setColor(withAlpha(0x33FFFFFF, a));
                cv.drawLine(x, yTop + bh * 0.12f, x + bw, yTop + bh * 0.12f, p);
                break;
            }
            case Skin.PAT_WOOD: {
                p.setColor(withAlpha(0x55000000, a));
                for (int k = 0; k < 3; k++) {
                    float yy = yTop + bh * (0.25f + k * 0.24f);
                    iconPath.reset();
                    iconPath.moveTo(x, yy);
                    iconPath.quadTo(x + bw * 0.28f, yy - bh * 0.10f,
                            x + bw * 0.52f, yy + bh * 0.02f);
                    iconPath.quadTo(x + bw * 0.78f, yy + bh * 0.12f, x + bw, yy - bh * 0.04f);
                    cv.drawPath(iconPath, p);
                }
                p.setColor(withAlpha(0x66000000, a));
                cv.drawCircle(x + bw * 0.24f, yTop + bh * 0.48f, bh * 0.055f, p);
                cv.drawCircle(x + bw * 0.74f, yTop + bh * 0.62f, bh * 0.045f, p);
                break;
            }
            case Skin.PAT_IVY: {
                p.setColor(withAlpha(0xFF3C9A4A, a * 0.75f));
                p.setStrokeWidth(Math.max(1.5f, 2.0f * d));
                iconPath.reset();
                iconPath.moveTo(x + bw * 0.08f, yTop + bh * 0.05f);
                iconPath.cubicTo(x + bw * 0.20f, yTop + bh * 0.30f,
                        x + bw * 0.02f, yTop + bh * 0.62f,
                        x + bw * 0.16f, yTop + bh * 0.98f);
                cv.drawPath(iconPath, p);
                p.setStyle(Paint.Style.FILL);
                for (int k = 0; k < 5; k++) {
                    float lx = x + bw * (0.10f + (k % 2) * 0.07f);
                    float ly = yTop + bh * (0.14f + k * 0.17f);
                    p.setColor(withAlpha(k % 2 == 0 ? 0xFF74C69D : 0xFF2D6A4F, a * 0.80f));
                    cv.drawOval(lx - bh * 0.07f, ly - bh * 0.035f,
                            lx + bh * 0.07f, ly + bh * 0.035f, p);
                }
                break;
            }
            case Skin.PAT_SUN: {
                float sx = x + bw * 0.82f;
                float sy = yTop + bh * 0.28f;
                p.setColor(withAlpha(0xFFFFD166, a * 0.70f));
                p.setStyle(Paint.Style.FILL);
                cv.drawCircle(sx, sy, bh * 0.14f, p);
                p.setStyle(Paint.Style.STROKE);
                p.setColor(withAlpha(0xFFFFB703, a * 0.55f));
                for (int k = 0; k < 5; k++) {
                    double ang = Math.PI * (0.15 + k * 0.17);
                    float r1 = bh * 0.20f;
                    float r2 = bh * 0.34f;
                    cv.drawLine(sx + (float) Math.cos(ang) * r1,
                            sy + (float) Math.sin(ang) * r1,
                            sx + (float) Math.cos(ang) * r2,
                            sy + (float) Math.sin(ang) * r2, p);
                }
                break;
            }
            case Skin.PAT_NEON: {
                p.setColor(withAlpha(0xFF00E5FF, a * 0.42f));
                p.setStrokeWidth(Math.max(1f, 1.0f * d));
                for (float xx = x + bw * 0.18f; xx < x + bw; xx += bw * 0.18f) {
                    cv.drawLine(xx, yTop + bh * 0.09f, xx, yTop + bh * 0.91f, p);
                }
                cv.drawLine(x, yTop + bh * 0.50f, x + bw, yTop + bh * 0.50f, p);
                p.setColor(withAlpha(0xFFFFFFFF, a * 0.55f));
                cv.drawLine(x + bw * 0.08f, yTop + bh * 0.18f,
                        x + bw * 0.38f, yTop + bh * 0.18f, p);
                break;
            }
            case Skin.PAT_WAVE: {
                p.setColor(withAlpha(0xCCBDE0FE, a * 0.50f));
                p.setStrokeWidth(Math.max(1.2f, 1.8f * d));
                for (int k = 0; k < 2; k++) {
                    float yy = yTop + bh * (0.35f + k * 0.28f);
                    iconPath.reset();
                    iconPath.moveTo(x, yy);
                    iconPath.cubicTo(x + bw * 0.22f, yy - bh * 0.18f,
                            x + bw * 0.38f, yy + bh * 0.18f,
                            x + bw * 0.58f, yy);
                    iconPath.cubicTo(x + bw * 0.76f, yy - bh * 0.15f,
                            x + bw * 0.90f, yy + bh * 0.10f, x + bw, yy);
                    cv.drawPath(iconPath, p);
                }
                break;
            }
            case Skin.PAT_DOTS: {
                p.setStyle(Paint.Style.FILL);
                p.setColor(withAlpha(0xFFFFF0F3, a * 0.55f));
                for (int row = 0; row < 2; row++) {
                    for (int col = 0; col < 5; col++) {
                        float xx = x + bw * (0.12f + col * 0.19f + (row % 2) * 0.06f);
                        float yy = yTop + bh * (0.34f + row * 0.34f);
                        cv.drawCircle(xx, yy, bh * 0.055f, p);
                    }
                }
                break;
            }
            case Skin.PAT_METAL: {
                p.setColor(withAlpha(0x66000000, a * 0.70f));
                p.setStrokeWidth(Math.max(1f, 1.0f * d));
                for (float xx = x + bw * 0.20f; xx < x + bw; xx += bw * 0.20f) {
                    cv.drawLine(xx, yTop + bh * 0.10f, xx - bw * 0.10f,
                            yTop + bh * 0.90f, p);
                }
                p.setStyle(Paint.Style.FILL);
                p.setColor(withAlpha(0xAAFFFFFF, a * 0.55f));
                float rr = bh * 0.055f;
                cv.drawCircle(x + bw * 0.08f, yTop + bh * 0.18f, rr, p);
                cv.drawCircle(x + bw * 0.92f, yTop + bh * 0.18f, rr, p);
                cv.drawCircle(x + bw * 0.08f, yTop + bh * 0.82f, rr, p);
                cv.drawCircle(x + bw * 0.92f, yTop + bh * 0.82f, rr, p);
                break;
            }
            case Skin.PAT_LAVA: {
                p.setColor(withAlpha(0xFFFFB703, a * 0.85f));
                p.setStrokeWidth(Math.max(1.5f, 2.0f * d));
                iconPath.reset();
                iconPath.moveTo(x + bw * 0.05f, yTop + bh * 0.25f);
                iconPath.lineTo(x + bw * 0.24f, yTop + bh * 0.48f);
                iconPath.lineTo(x + bw * 0.12f, yTop + bh * 0.72f);
                iconPath.lineTo(x + bw * 0.34f, yTop + bh * 0.90f);
                cv.drawPath(iconPath, p);
                iconPath.reset();
                iconPath.moveTo(x + bw * 0.58f, yTop + bh * 0.10f);
                iconPath.lineTo(x + bw * 0.48f, yTop + bh * 0.42f);
                iconPath.lineTo(x + bw * 0.72f, yTop + bh * 0.58f);
                iconPath.lineTo(x + bw * 0.62f, yTop + bh * 0.92f);
                cv.drawPath(iconPath, p);
                p.setColor(withAlpha(0xFFFF5D00, a * 0.55f));
                p.setStrokeWidth(Math.max(1f, 1.0f * d));
                cv.drawLine(x + bw * 0.72f, yTop + bh * 0.18f,
                        x + bw * 0.90f, yTop + bh * 0.36f, p);
                break;
            }
            case Skin.PAT_ICE: {
                p.setColor(withAlpha(0xCCFFFFFF, a * 0.45f));
                p.setStrokeWidth(Math.max(1f, 1.1f * d));
                cv.drawLine(x + bw * 0.18f, yTop + bh * 0.10f,
                        x + bw * 0.42f, yTop + bh * 0.55f, p);
                cv.drawLine(x + bw * 0.42f, yTop + bh * 0.55f,
                        x + bw * 0.20f, yTop + bh * 0.92f, p);
                cv.drawLine(x + bw * 0.42f, yTop + bh * 0.55f,
                        x + bw * 0.78f, yTop + bh * 0.25f, p);
                cv.drawLine(x + bw * 0.42f, yTop + bh * 0.55f,
                        x + bw * 0.82f, yTop + bh * 0.80f, p);
                break;
            }
            case Skin.PAT_STARS: {
                p.setStyle(Paint.Style.FILL);
                p.setColor(withAlpha(0xFFFFFFFF, a * 0.72f));
                for (int k = 0; k < 6; k++) {
                    float xx = x + bw * (0.12f + ((k * 37) % 76) * 0.01f);
                    float yy = yTop + bh * (0.22f + ((k * 53) % 56) * 0.01f);
                    float rr = bh * (0.025f + (k % 3) * 0.015f);
                    cv.drawCircle(xx, yy, rr, p);
                }
                p.setColor(withAlpha(0xFFC77DFF, a * 0.55f));
                cv.drawCircle(x + bw * 0.70f, yTop + bh * 0.42f, bh * 0.035f, p);
                break;
            }
            default:
                break;
        }
        cv.restore();
        p.setStyle(Paint.Style.FILL);
        p.setStrokeWidth(1f);
        p.setAlpha(255);
    }

    private void drawSkinAmbient(Canvas cv) {
        Skin s = skin();
        float a = 1f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, 1.2f * d));
        switch (s.pattern) {
            case Skin.PAT_BRICK: {
                p.setColor(0x0DFFFFFF);
                float step = u * 0.055f;
                for (float yy = (h * 0.30f + cam * 0.05f) % step; yy < h; yy += step) {
                    cv.drawLine(0, yy, w, yy, p);
                }
                p.setColor(0x08FFFFFF);
                for (float yy = 0; yy < h; yy += step * 2f) {
                    for (float xx = -(step * 2f) + ((int) (yy / step) % 2) * step;
                         xx < w; xx += step * 2f) {
                        cv.drawLine(xx, yy, xx, yy + step, p);
                    }
                }
                break;
            }
            case Skin.PAT_WOOD: {
                p.setColor(0x0FFFFFFF);
                for (int k = 0; k < 8; k++) {
                    float yy = (k * h * 0.13f + cam * 0.03f) % h;
                    cv.drawLine(0, yy, w, yy + u * 0.012f, p);
                }
                break;
            }
            case Skin.PAT_IVY: {
                p.setColor(0x332D6A4F);
                p.setStrokeWidth(Math.max(2f, 3f * d));
                iconPath.reset();
                iconPath.moveTo(u * 0.04f, -h * 0.05f);
                iconPath.cubicTo(u * 0.20f, h * 0.25f, -u * 0.02f, h * 0.55f,
                        u * 0.14f, h * 1.05f);
                cv.drawPath(iconPath, p);
                iconPath.reset();
                iconPath.moveTo(w - u * 0.04f, -h * 0.05f);
                iconPath.cubicTo(w - u * 0.22f, h * 0.20f, w + u * 0.02f, h * 0.60f,
                        w - u * 0.12f, h * 1.05f);
                cv.drawPath(iconPath, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0x2674C69D);
                for (int k = 0; k < 7; k++) {
                    float yy = h * (0.10f + k * 0.13f);
                    cv.drawOval(u * 0.02f, yy - u * 0.020f,
                            u * 0.10f, yy + u * 0.020f, p);
                    cv.drawOval(w - u * 0.10f, yy + h * 0.035f,
                            w - u * 0.02f, yy + h * 0.035f + u * 0.040f, p);
                }
                break;
            }
            case Skin.PAT_NEON: {
                p.setColor(0x0900E5FF);
                for (float xx = 0; xx < w; xx += u * 0.15f) {
                    cv.drawLine(xx, 0, xx, h, p);
                }
                for (float yy = (cam * 0.05f) % (u * 0.15f); yy < h; yy += u * 0.15f) {
                    cv.drawLine(0, yy, w, yy, p);
                }
                break;
            }
            case Skin.PAT_WAVE: {
                p.setColor(0x184CC9F0);
                p.setStrokeWidth(Math.max(1.5f, 2f * d));
                for (int k = 0; k < 3; k++) {
                    float yy = h * (0.72f + k * 0.08f);
                    iconPath.reset();
                    iconPath.moveTo(0, yy);
                    for (float xx = 0; xx < w; xx += u * 0.15f) {
                        iconPath.quadTo(xx + u * 0.075f, yy - u * 0.025f,
                                xx + u * 0.15f, yy);
                    }
                    cv.drawPath(iconPath, p);
                }
                break;
            }
            case Skin.PAT_DOTS: {
                p.setStyle(Paint.Style.FILL);
                p.setColor(0x12FFFFFF);
                for (int row = 0; row < 8; row++) {
                    for (int col = 0; col < 5; col++) {
                        float xx = (col + 0.5f) * w / 5f;
                        float yy = (row + 0.5f) * h / 8f + cam * 0.02f;
                        cv.drawCircle(xx, yy, u * 0.008f, p);
                    }
                }
                break;
            }
            case Skin.PAT_METAL: {
                p.setColor(0x0CFFFFFF);
                for (float xx = 0; xx < w; xx += u * 0.22f) {
                    cv.drawLine(xx, 0, xx, h, p);
                }
                break;
            }
            case Skin.PAT_LAVA: {
                p.setStyle(Paint.Style.FILL);
                p.setColor(0x18FF5D00);
                cv.drawCircle(w * 0.5f, h * 1.02f, w * 0.45f, p);
                p.setStyle(Paint.Style.STROKE);
                p.setColor(0x33FFB703);
                for (int k = 0; k < 4; k++) {
                    float xx = w * (0.18f + k * 0.22f);
                    iconPath.reset();
                    iconPath.moveTo(xx, h * 0.88f);
                    iconPath.lineTo(xx + u * 0.03f, h * 0.95f);
                    iconPath.lineTo(xx - u * 0.02f, h * 1.02f);
                    cv.drawPath(iconPath, p);
                }
                break;
            }
            case Skin.PAT_ICE: {
                p.setColor(0x1ABDE0FE);
                for (int k = 0; k < 5; k++) {
                    float xx = w * (0.10f + k * 0.20f);
                    cv.drawLine(xx, 0, xx + u * 0.10f, h, p);
                }
                break;
            }
            case Skin.PAT_STARS: {
                p.setStyle(Paint.Style.FILL);
                p.setColor(0x22FFFFFF);
                for (int k = 0; k < 9; k++) {
                    float xx = w * (0.08f + ((k * 41) % 88) * 0.01f);
                    float yy = h * (0.05f + ((k * 67) % 88) * 0.01f) + cam * 0.05f;
                    cv.drawCircle(xx, yy, u * (0.004f + (k % 3) * 0.003f), p);
                }
                break;
            }
            case Skin.PAT_SUN: {
                p.setColor(0x14FFD166);
                for (int k = 0; k < 4; k++) {
                    float yy = h * (0.18f + k * 0.09f) + cam * 0.02f;
                    cv.drawLine(w * 0.55f, yy, w, yy + h * 0.03f, p);
                }
                break;
            }
            default:
                break;
        }
        p.setStyle(Paint.Style.FILL);
        p.setStrokeWidth(1f);
        p.setAlpha(255);
    }

    private void drawHud(Canvas cv) {
        float sx = w * 0.5f;
        float sy = h * 0.105f;
        float sc = 1f + 0.16f * scorePulse;
        cv.save();
        cv.scale(sc, sc, sx, sy);
        textShadow(cv, Integer.toString(score), sx, sy, u * 0.115f, WHITE, tfBlack);
        cv.restore();

        text(cv, txtBest + "  " + Math.max(best, score), sx, h * 0.152f, u * 0.026f, 0x99FFFFFF, tfBold);

        if (comboTimer > 0f) {
            float k = comboTimer / 0.95f;
            float a = Math.min(1f, comboTimer / 0.28f);
            float sc2 = 1f + 0.16f * k;
            String s = txtPerfect + (comboShown > 1 ? "  ×" + comboShown : "");
            cv.save();
            cv.scale(sc2, sc2, sx, h * 0.285f);
            text(cv, s, sx, h * 0.285f, u * 0.036f, withAlpha(accentColor(), a), tfBlack);
            cv.restore();
        }
    }

    private void drawMenu(Canvas cv) {
        float cx = w * 0.5f;

        textShadow(cv, "SKY", cx, h * 0.215f, u * 0.145f, WHITE, tfBlack);
        textShadow(cv, "STACK", cx, h * 0.315f, u * 0.190f, GOLD, tfBlack);
        text(cv, txtTagline, cx, h * 0.377f, u * 0.021f, 0xCCFFFFFF, tfMed);

        float sCx = w - u * 0.085f;
        float sCy = Math.max(u * 0.11f, h * 0.075f);
        drawCoinPill(cv, u * 0.15f, sCy, coins);

        String bs = txtBest + "   " + best;
        t.setTypeface(tfBold);
        t.setTextSize(u * 0.034f);
        float tw = t.measureText(bs);
        float pw = tw + u * 0.12f;
        float ph = u * 0.082f;
        float py = h * 0.452f;
        r.set(cx - pw * 0.5f, py - ph * 0.5f, cx + pw * 0.5f, py + ph * 0.5f);
        p.setColor(0x18FFFFFF);
        cv.drawRoundRect(r, ph * 0.5f, ph * 0.5f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f * d);
        p.setColor(0x2AFFFFFF);
        cv.drawRoundRect(r, ph * 0.5f, ph * 0.5f, p);
        p.setStyle(Paint.Style.FILL);
        text(cv, bs, cx, py, u * 0.034f, WHITE, tfBold);

        float bw = w * 0.64f;
        float bhh = u * 0.118f;
        float bx = cx - bw * 0.5f;
        float by = h * 0.60f - bhh * 0.5f;
        btnRect.set(bx, by, bx + bw, by + bhh);

        float pulse = 1f + 0.014f * (float) Math.sin(time * 2.6f);
        cv.save();
        cv.scale(pulse, pulse, cx, by + bhh * 0.5f);

        p.setColor(withAlpha(GOLD, 0.22f));
        r.set(bx - 9f * d, by - 7f * d, bx + bw + 9f * d, by + bhh + 9f * d);
        cv.drawRoundRect(r, (bhh + 16f * d) * 0.5f, (bhh + 16f * d) * 0.5f, p);

        p.setColor(0xFFF2C14E);
        r.set(bx, by + 4f * d, bx + bw, by + bhh + 4f * d);
        cv.drawRoundRect(r, bhh * 0.5f, bhh * 0.5f, p);

        p.setColor(GOLD_HI);
        r.set(bx, by, bx + bw, by + bhh);
        cv.drawRoundRect(r, bhh * 0.5f, bhh * 0.5f, p);

        p.setColor(0x55FFFFFF);
        r.set(bx + bhh * 0.28f, by + bhh * 0.14f, bx + bw - bhh * 0.28f, by + bhh * 0.48f);
        cv.drawRoundRect(r, bhh * 0.22f, bhh * 0.22f, p);

        text(cv, txtPlay, cx, by + bhh * 0.5f, u * 0.048f, INK, tfBlack);
        cv.restore();

        float gap = w * 0.035f;
        float sw = (w * 0.72f - gap) * 0.5f;
        float sh = u * 0.082f;
        float sy = h * 0.695f;
        skinsRect.set(cx - gap * 0.5f - sw, sy, cx - gap * 0.5f, sy + sh);
        leadersRect.set(cx + gap * 0.5f, sy, cx + gap * 0.5f + sw, sy + sh);
        drawMenuPill(cv, skinsRect, txtSkins, accentColor());
        drawMenuPill(cv, leadersRect, txtLeaders, GOLD);

        float hintA = 0.45f + 0.25f * (float) Math.sin(time * 3.2f);
        String hint = (games == 0) ? txtFirstRun : txtTapHint;
        text(cv, hint, cx, h * 0.782f, u * 0.022f, withAlpha(WHITE, hintA), tfMed);

        privacyRect.set(cx - w * 0.22f, h * 0.815f, cx + w * 0.22f, h * 0.865f);
        text(cv, txtPrivacy, cx, h * 0.84f, u * 0.018f, 0x66FFFFFF, tfBold);
        text(cv, txtAdsFooter, cx, h * 0.892f, u * 0.016f, 0x3DFFFFFF, tfMed);

        float sRad = u * 0.043f;
        soundRect.set(sCx - sRad * 1.6f, sCy - sRad * 1.6f, sCx + sRad * 1.6f, sCy + sRad * 1.6f);

        p.setColor(0x14FFFFFF);
        cv.drawCircle(sCx, sCy, sRad, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.3f * d);
        p.setColor(0x22FFFFFF);
        cv.drawCircle(sCx, sCy, sRad, p);
        p.setStyle(Paint.Style.FILL);
        drawSpeaker(cv, sCx, sCy, sRad * 0.62f, soundOn);
    }

    private void drawCoinPill(Canvas cv, float cx, float cy, int value) {
        String num = formatCoins(value);
        t.setTypeface(tfBold);
        t.setTextSize(u * 0.028f);
        t.setTextAlign(Paint.Align.LEFT);
        t.setColor(WHITE);
        t.setShadowLayer(0f, 0f, 0f, 0);
        t.getFontMetrics(fm);
        float tw = t.measureText(num);
        float hgt = u * 0.060f;
        float rad = hgt * 0.26f;
        float pw = tw + hgt * 1.05f;
        r.set(cx - pw * 0.5f, cy - hgt * 0.5f, cx + pw * 0.5f, cy + hgt * 0.5f);
        p.setColor(0x18FFFFFF);
        cv.drawRoundRect(r, hgt * 0.5f, hgt * 0.5f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.3f * d);
        p.setColor(0x26FFFFFF);
        cv.drawRoundRect(r, hgt * 0.5f, hgt * 0.5f, p);
        p.setStyle(Paint.Style.FILL);

        float coinX = cx - pw * 0.5f + hgt * 0.34f;
        p.setColor(GOLD);
        cv.drawCircle(coinX, cy, rad, p);
        p.setColor(0x44000000);
        cv.drawCircle(coinX, cy, rad * 0.53f, p);
        cv.drawText(num, coinX + rad * 1.7f,
                cy - (fm.ascent + fm.descent) * 0.5f, t);
        t.setTextAlign(Paint.Align.CENTER);
    }

    private String formatCoins(int value) {
        String raw = Integer.toString(value);
        StringBuilder out = new StringBuilder();
        int digits = 0;
        for (int i = raw.length() - 1; i >= 0; i--) {
            if (digits > 0 && digits % 3 == 0) out.append(' ');
            out.append(raw.charAt(i));
            digits++;
        }
        return out.reverse().toString();
    }

    private void drawMenuPill(Canvas cv, RectF box, String label, int accent) {        p.setColor(0x14FFFFFF);
        cv.drawRoundRect(box, box.height() * 0.5f, box.height() * 0.5f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.3f * d);
        p.setColor(withAlpha(accent, 0.42f));
        cv.drawRoundRect(box, box.height() * 0.5f, box.height() * 0.5f, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(withAlpha(accent, 0.95f));
        cv.drawCircle(box.left + box.height() * 0.42f, box.centerY(), box.height() * 0.075f, p);
        text(cv, label, box.centerX() + box.height() * 0.10f, box.centerY(),
                u * 0.026f, 0xE6FFFFFF, tfBold);
    }

    private void drawSkins(Canvas cv) {
        float cx = w * 0.5f;
        drawBackButton(cv);
        drawCoinPill(cv, w - u * 0.16f, h * 0.10f, coins);
        text(cv, txtTitleSkins, cx, h * 0.10f, u * 0.052f, WHITE, tfBlack);
        text(cv, txtSkinStoreHint, cx, h * 0.143f, u * 0.019f, 0x88FFFFFF, tfMed);

        float cardW = w * 0.42f;
        float cardH = h * 0.200f;
        float gapX = w * 0.04f;
        float gapY = h * 0.018f;
        float startX = (w - cardW * 2f - gapX) * 0.5f;
        float startY = h * 0.168f;
        int start = skinPage * 6;
        for (int i = 0; i < cardRects.length; i++) {
            int index = start + i;
            if (index >= skins.length) {
                cardRects[i].setEmpty();
                continue;
            }
            int col = i % 2;
            int row = i / 2;
            float x = startX + col * (cardW + gapX);
            float y = startY + row * (cardH + gapY);
            cardRects[i].set(x, y, x + cardW, y + cardH);
            drawSkinCard(cv, index, cardRects[i]);
        }

        int pages = (skins.length + 5) / 6;
        float pcy = h * 0.835f;
        float prad = u * 0.038f;
        pagePrevRect.set(cx - u * 0.22f - prad, pcy - prad,
                cx - u * 0.22f + prad, pcy + prad);
        pageNextRect.set(cx + u * 0.22f - prad, pcy - prad,
                cx + u * 0.22f + prad, pcy + prad);
        drawPageArrow(cv, pagePrevRect, true, skinPage > 0);
        drawPageArrow(cv, pageNextRect, false, skinPage < pages - 1);
        text(cv, (skinPage + 1) + " / " + pages, cx, pcy, u * 0.021f, 0xAAFFFFFF, tfBold);

        text(cv, txtAdsFooter, cx, h * 0.895f, u * 0.016f, 0x3DFFFFFF, tfMed);
        if (dialogSkin >= 0) drawSkinDialog(cv);
    }

    private void drawPageArrow(Canvas cv, RectF box, boolean left, boolean enabled) {
        float rad = box.width() * 0.5f;
        p.setColor(0x14FFFFFF);
        cv.drawCircle(box.centerX(), box.centerY(), rad, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f * d);
        p.setColor(0x22FFFFFF);
        cv.drawCircle(box.centerX(), box.centerY(), rad, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.2f * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(enabled ? 0xE6FFFFFF : 0x33FFFFFF);
        iconPath.reset();
        float s = rad * 0.38f;
        if (left) {
            iconPath.moveTo(box.centerX() + s, box.centerY() - s * 1.2f);
            iconPath.lineTo(box.centerX() - s, box.centerY());
            iconPath.lineTo(box.centerX() + s, box.centerY() + s * 1.2f);
        } else {
            iconPath.moveTo(box.centerX() - s, box.centerY() - s * 1.2f);
            iconPath.lineTo(box.centerX() + s, box.centerY());
            iconPath.lineTo(box.centerX() - s, box.centerY() + s * 1.2f);
        }
        cv.drawPath(iconPath, p);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawSkinCard(Canvas cv, int index, RectF box) {
        Skin s = skins[index];
        boolean selected = index == skinIndex;
        float rad = u * 0.030f;

        p.setColor(0x16FFFFFF);
        cv.drawRoundRect(box, rad, rad, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth((selected ? 2.2f : 1.2f) * d);
        p.setColor(selected ? withAlpha(accentColor(), 0.95f) : 0x22FFFFFF);
        cv.drawRoundRect(box, rad, rad, p);
        p.setStyle(Paint.Style.FILL);

        float previewCx = box.centerX();
        float previewBase = box.top + box.height() * 0.61f;
        drawSkinPreview(cv, s, previewCx, previewBase, box.width() * 0.60f,
                box.height() * 0.058f, 4);

        text(cv, getResources().getString(s.nameRes), box.centerX(),
                box.top + box.height() * 0.145f, u * 0.025f, WHITE, tfBlack);
        text(cv, getResources().getString(s.descRes), box.centerX(),
                box.top + box.height() * 0.255f, u * 0.0145f, 0x77FFFFFF, tfMed);

        if (!unlocked[index]) {
            float bw = s.adUnlock ? u * 0.075f : u * 0.120f;
            float bh = u * 0.040f;
            r.set(box.right - bw - u * 0.025f, box.top + u * 0.020f,
                    box.right - u * 0.025f, box.top + u * 0.020f + bh);
            p.setColor(withAlpha(accentColor(), 0.92f));
            cv.drawRoundRect(r, bh * 0.5f, bh * 0.5f, p);
            text(cv, s.adUnlock ? txtAdBadge : txtCoinsBadge, r.centerX(), r.centerY(),
                    s.adUnlock ? u * 0.017f : u * 0.014f, INK, tfBlack);
            text(cv, txtLocked + " · " + formatCoins(s.price), box.centerX(),
                    box.bottom - box.height() * 0.095f, u * 0.017f, 0x88FFFFFF, tfBold);
        } else if (selected) {
            text(cv, txtSelected, box.centerX(), box.bottom - box.height() * 0.095f,
                    u * 0.017f, accentColor(), tfBlack);
        } else {
            text(cv, txtSelect, box.centerX(), box.bottom - box.height() * 0.095f,
                    u * 0.017f, 0xAAFFFFFF, tfBold);
        }
    }

    private void drawSkinPreview(Canvas cv, Skin s, float cx, float baseY,
                                 float maxW, float barH, int bars) {
        for (int k = 0; k < bars; k++) {
            float bw = maxW * (1f - k * 0.12f);
            float y = baseY - k * barH * 1.34f;
            r.set(cx - bw * 0.5f, y - barH, cx + bw * 0.5f, y);
            p.setColor(blockColor(s, k * 2));
            cv.drawRoundRect(r, barH * 0.24f, barH * 0.24f, p);
            p.setColor(0x30FFFFFF);
            r.set(cx - bw * 0.5f + barH * 0.25f, y - barH + barH * 0.18f,
                    cx + bw * 0.5f - barH * 0.25f, y - barH * 0.55f);
            cv.drawRoundRect(r, barH * 0.12f, barH * 0.12f, p);
            drawBlockPattern(cv, cx - bw * 0.5f, y - barH, bw, barH,
                    barH * 0.24f, s, 0.9f);
        }
    }

    private void drawSkinDialog(Canvas cv) {
        Skin s = skins[dialogSkin];
        p.setColor(0xB3000000);
        cv.drawRect(0, 0, w, h, p);

        float pw = w * 0.84f;
        float ph = h * 0.420f;
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float l = cx - pw * 0.5f;
        float top = cy - ph * 0.5f;
        r.set(l, top, l + pw, top + ph);
        p.setColor(0xF2141A2E);
        cv.drawRoundRect(r, u * 0.040f, u * 0.040f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f * d);
        p.setColor(0x2AFFFFFF);
        cv.drawRoundRect(r, u * 0.040f, u * 0.040f, p);
        p.setStyle(Paint.Style.FILL);

        String title = getResources().getString(R.string.skin_confirm_title,
                getResources().getString(s.nameRes));
        text(cv, title, cx, top + ph * 0.105f, u * 0.028f, WHITE, tfBlack);
        text(cv, getResources().getString(s.descRes), cx, top + ph * 0.175f,
                u * 0.019f, 0x88FFFFFF, tfMed);

        drawSkinPreview(cv, s, cx, top + ph * 0.465f, w * 0.30f, u * 0.036f, 4);

        float bw = pw * 0.82f;
        float bh = u * 0.100f;
        float bx = cx - bw * 0.5f;
        float by = top + ph * 0.545f;
        float by2;
        if (s.adUnlock) {
            dialogAdRect.set(bx, by, bx + bw, by + bh);
            p.setColor(GOLD);
            r.set(dialogAdRect);
            cv.drawRoundRect(r, bh * 0.5f, bh * 0.5f, p);
            p.setColor(GOLD_HI);
            r.set(bx, by, bx + bw, by + bh * 0.55f);
            cv.drawRoundRect(r, bh * 0.5f, bh * 0.5f, p);
            text(cv, txtWatchAd, cx, by + bh * 0.5f, u * 0.032f, INK, tfBlack);
            by2 = by + bh + u * 0.018f;
        } else {
            dialogAdRect.setEmpty();
            by2 = by;
            text(cv, txtCoinsOnly, cx, by, u * 0.022f, 0x88FFFFFF, tfBold);
            by2 = by + u * 0.030f;
        }

        dialogCoinRect.set(bx, by2, bx + bw, by2 + bh * 0.82f);
        boolean enough = coins >= s.price;
        p.setColor(0x16FFFFFF);
        cv.drawRoundRect(dialogCoinRect, bh * 0.41f, bh * 0.41f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f * d);
        p.setColor(withAlpha(GOLD, enough ? 0.65f : 0.22f));
        cv.drawRoundRect(dialogCoinRect, bh * 0.41f, bh * 0.41f, p);
        p.setStyle(Paint.Style.FILL);
        String coinLabel = getResources().getString(R.string.or_for_coins, formatCoins(s.price));
        text(cv, coinLabel, cx, by2 + bh * 0.41f, u * 0.024f,
                enough ? 0xE6FFFFFF : 0x55FFFFFF, tfBold);

        dialogCancelRect.set(cx - w * 0.22f, top + ph * 0.900f,
                cx + w * 0.22f, top + ph * 0.985f);
        text(cv, txtCancel, cx, top + ph * 0.945f, u * 0.021f, 0x88FFFFFF, tfBold);
    }

    private void drawLeaders(Canvas cv) {
        float cx = w * 0.5f;
        drawBackButton(cv);
        text(cv, txtTitleLeaders, cx, h * 0.10f, u * 0.048f, WHITE, tfBlack);

        float margin = w * 0.075f;
        float rowH = h * 0.051f;
        float gap = h * 0.006f;
        float top = h * 0.190f;
        int[] medal = {0xFFFFD166, 0xFFC0C6D4, 0xFFD08B5B};

        boolean configured = host != null && host.isGlobalLeaderboardConfigured();
        if (!configured) globalMode = false;

        String subtitle;
        if (globalMode) {
            subtitle = txtGlobalTab;
            if (globalLoaded) subtitle += "  ·  " + getResources().getString(R.string.global_total, globalTotal);
        } else {
            subtitle = txtLocalBoard;
        }
        text(cv, subtitle, cx, h * 0.155f, u * 0.021f, accentColor(), tfBold);

        if (globalMode) {
            if (globalLoading) {
                drawLeaderboardSpinner(cv, txtGlobalLoading);
            } else if (globalError != null) {
                text(cv, txtGlobalError, cx, h * 0.36f, u * 0.024f, 0xCCFFFFFF, tfMed);
                retryGlobalRect.set(cx - w * 0.25f, h * 0.44f, cx + w * 0.25f,
                        h * 0.44f + u * 0.10f);
                drawOutlineButton(cv, retryGlobalRect, txtGlobalRetry, accentColor());
            } else if (globalTop.isEmpty()) {
                text(cv, txtGlobalEmpty, cx, h * 0.42f, u * 0.024f, 0x99FFFFFF, tfMed);
            } else {
                drawGlobalRows(cv, margin, top, rowH, gap, medal);
            }
        } else {
            drawLocalRows(cv, margin, top, rowH, gap, medal);
        }

        if (configured) {
            globalRect.set(cx - w * 0.27f, h * 0.825f,
                    cx + w * 0.27f, h * 0.825f + u * 0.090f);
            drawOutlineButton(cv, globalRect, globalMode ? txtLocalTab : txtGlobalTab,
                    accentColor());
        } else {
            globalRect.setEmpty();
        }
        retryGlobalRect.setEmpty();
        if (globalMode && globalError != null && !globalLoading) {
            retryGlobalRect.set(cx - w * 0.25f, h * 0.44f, cx + w * 0.25f,
                    h * 0.44f + u * 0.10f);
        }

        text(cv, txtAdsFooter, cx, h * 0.915f, u * 0.016f, 0x3DFFFFFF, tfMed);
    }

    private void drawLocalRows(Canvas cv, float margin, float top, float rowH,
                               float gap, int[] medal) {
        int n = board == null ? 0 : board.size();
        if (n == 0) {
            text(cv, txtLeaderboardEmpty, w * 0.5f, h * 0.42f, u * 0.026f, 0x99FFFFFF, tfMed);
            return;
        }
        SimpleDateFormat df = new SimpleDateFormat("dd.MM", Locale.getDefault());
        for (int i = 0; i < n && i < 10; i++) {
            ScoreStore.Entry e = board.get(i);
            float y = top + i * (rowH + gap);
            drawRowBackground(cv, margin, y, rowH, i, medal);
            int rankColor = i < 3 ? medal[i] : 0x66FFFFFF;
            textLeft(cv, "#" + (i + 1), margin + rowH * 0.35f, y + rowH * 0.5f,
                    u * 0.023f, rankColor, tfBlack);
            String sub = txtYou;
            if (e.time > 0) sub += "  ·  " + df.format(new Date(e.time));
            textLeft(cv, sub, margin + rowH * 1.55f, y + rowH * 0.5f,
                    u * 0.017f, 0x77FFFFFF, tfMed);
            textRight(cv, Integer.toString(e.score), w - margin - rowH * 0.35f,
                    y + rowH * 0.5f, u * 0.029f, WHITE, tfBlack);
        }
    }

    private void drawGlobalRows(Canvas cv, float margin, float top, float rowH,
                                float gap, int[] medal) {
        for (int i = 0; i < globalTop.size() && i < 10; i++) {
            GlobalLeaderboard.Entry e = globalTop.get(i);
            float y = top + i * (rowH + gap);
            boolean mine = e.name != null && e.name.equals(playerName);
            drawRowBackground(cv, margin, y, rowH, i, medal);
            int rankColor = mine ? accentColor() : (i < 3 ? medal[i] : 0x66FFFFFF);
            textLeft(cv, "#" + e.rank, margin + rowH * 0.35f, y + rowH * 0.5f,
                    u * 0.023f, rankColor, tfBlack);
            String sub = e.name + (mine ? "  ·  " + txtYou : "");
            textLeft(cv, sub, margin + rowH * 1.55f, y + rowH * 0.5f,
                    u * 0.020f, mine ? 0xFFFFFFFF : 0xBBFFFFFF, mine ? tfBold : tfMed);
            textRight(cv, Integer.toString(e.score), w - margin - rowH * 0.35f,
                    y + rowH * 0.5f, u * 0.029f, WHITE, tfBlack);
        }
    }

    private void drawRowBackground(Canvas cv, float margin, float y, float rowH,
                                   int index, int[] medal) {
        r.set(margin, y, w - margin, y + rowH);
        p.setColor(index < 3 ? withAlpha(medal[index], 0.10f) : 0x0EFFFFFF);
        cv.drawRoundRect(r, rowH * 0.28f, rowH * 0.28f, p);
        if (index < 3) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1f * d);
            p.setColor(withAlpha(medal[index], 0.35f));
            cv.drawRoundRect(r, rowH * 0.28f, rowH * 0.28f, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    private void drawLeaderboardSpinner(Canvas cv, String label) {
        float cx = w * 0.5f;
        float cy = h * 0.40f;
        float rad = u * 0.045f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3.5f * d);
        p.setColor(accentColor());
        r.set(cx - rad, cy - rad, cx + rad, cy + rad);
        cv.drawArc(r, (time * 300f) % 360f, 285f, false, p);
        p.setStyle(Paint.Style.FILL);
        text(cv, label, cx, cy + u * 0.095f, u * 0.021f, 0xCCFFFFFF, tfBold);
    }

    private void drawOutlineButton(Canvas cv, RectF box, String label, int accent) {
        p.setColor(0x18FFFFFF);
        cv.drawRoundRect(box, box.height() * 0.5f, box.height() * 0.5f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f * d);
        p.setColor(withAlpha(accent, 0.75f));
        cv.drawRoundRect(box, box.height() * 0.5f, box.height() * 0.5f, p);
        p.setStyle(Paint.Style.FILL);
        text(cv, label, box.centerX(), box.centerY(), u * 0.024f, WHITE, tfBold);
    }

    private void drawBackButton(Canvas cv) {
        float bx = u * 0.095f;
        float by = h * 0.100f;
        float rad = u * 0.038f;
        backRect.set(bx - rad * 1.8f, by - rad * 1.8f, bx + rad * 1.8f, by + rad * 1.8f);
        p.setColor(0x14FFFFFF);
        cv.drawCircle(bx, by, rad, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f * d);
        p.setColor(0x22FFFFFF);
        cv.drawCircle(bx, by, rad, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xE6FFFFFF);
        iconPath.reset();
        iconPath.moveTo(bx + rad * 0.32f, by - rad * 0.42f);
        iconPath.lineTo(bx - rad * 0.28f, by);
        iconPath.lineTo(bx + rad * 0.32f, by + rad * 0.42f);
        cv.drawPath(iconPath, p);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawMessage(Canvas cv) {
        if (message == null || messageT <= 0f) return;
        float a = Math.min(1f, messageT / 0.35f);
        t.setTypeface(tfBold);
        t.setTextSize(u * 0.022f);
        t.setTextAlign(Paint.Align.CENTER);
        t.getFontMetrics(fm);
        float tw = t.measureText(message);
        float pw = Math.min(w * 0.90f, tw + u * 0.10f);
        float ph = u * 0.066f;
        float cy = h * 0.145f;
        r.set(w * 0.5f - pw * 0.5f, cy - ph * 0.5f,
                w * 0.5f + pw * 0.5f, cy + ph * 0.5f);
        p.setColor(withAlpha(0xF2101828, a * 0.96f));
        cv.drawRoundRect(r, ph * 0.5f, ph * 0.5f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f * d);
        p.setColor(withAlpha(accentColor(), a * 0.65f));
        cv.drawRoundRect(r, ph * 0.5f, ph * 0.5f, p);
        p.setStyle(Paint.Style.FILL);
        text(cv, message, w * 0.5f, cy, u * 0.022f, withAlpha(WHITE, a), tfBold);
    }

    private void drawAdOverlay(Canvas cv) {
        p.setColor(0xC7000000);
        cv.drawRect(0, 0, w, h, p);
        float cx = w * 0.5f;
        float cy = h * 0.40f;
        float rad = u * 0.055f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4f * d);
        p.setColor(accentColor());
        r.set(cx - rad, cy - rad, cx + rad, cy + rad);
        cv.drawArc(r, (time * 300f) % 360f, 285f, false, p);
        p.setStyle(Paint.Style.FILL);
        text(cv, txtAdLoading, cx, cy + u * 0.105f, u * 0.026f, WHITE, tfBold);
    }

    private void textLeft(Canvas cv, String s, float x, float cy, float size,
                          int color, Typeface tf) {
        t.setTypeface(tf);
        t.setTextSize(size);
        t.setTextAlign(Paint.Align.LEFT);
        t.setColor(color);
        t.setShadowLayer(0f, 0f, 0f, 0);
        t.getFontMetrics(fm);
        cv.drawText(s, x, cy - (fm.ascent + fm.descent) * 0.5f, t);
        t.setTextAlign(Paint.Align.CENTER);
    }

    private void textRight(Canvas cv, String s, float x, float cy, float size,
                           int color, Typeface tf) {
        t.setTypeface(tf);
        t.setTextSize(size);
        t.setTextAlign(Paint.Align.RIGHT);
        t.setColor(color);
        t.setShadowLayer(0f, 0f, 0f, 0);
        t.getFontMetrics(fm);
        cv.drawText(s, x, cy - (fm.ascent + fm.descent) * 0.5f, t);
        t.setTextAlign(Paint.Align.CENTER);
    }

    private void drawSpeaker(Canvas cv, float cx, float cy, float s, boolean on) {
        iconPath.reset();
        iconPath.moveTo(cx - s * 0.52f, cy - s * 0.17f);
        iconPath.lineTo(cx - s * 0.18f, cy - s * 0.17f);
        iconPath.lineTo(cx + s * 0.12f, cy - s * 0.44f);
        iconPath.lineTo(cx + s * 0.12f, cy + s * 0.44f);
        iconPath.lineTo(cx - s * 0.18f, cy + s * 0.17f);
        iconPath.lineTo(cx - s * 0.52f, cy + s * 0.17f);
        iconPath.close();

        p.setStyle(Paint.Style.FILL);
        p.setColor(WHITE);
        p.setAlpha(235);
        cv.drawPath(iconPath, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.0f * d);
        p.setStrokeCap(Paint.Cap.ROUND);

        if (on) {
            p.setColor(WHITE);
            iconRect.set(cx + s * 0.06f - s * 0.32f, cy - s * 0.32f,
                    cx + s * 0.06f + s * 0.32f, cy + s * 0.32f);
            cv.drawArc(iconRect, -55f, 110f, false, p);
            iconRect.set(cx + s * 0.06f - s * 0.54f, cy - s * 0.54f,
                    cx + s * 0.06f + s * 0.54f, cy + s * 0.54f);
            cv.drawArc(iconRect, -55f, 110f, false, p);
        } else {
            p.setColor(0xFFEF476F);
            cv.drawLine(cx - s * 0.55f, cy - s * 0.55f, cx + s * 0.60f, cy + s * 0.55f, p);
        }

        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setAlpha(255);
    }

    private void drawOver(Canvas cv) {
        float a = Math.min(1f, overT / 0.30f);
        p.setColor(0xFF000000);
        p.setAlpha((int) (a * 150f));
        cv.drawRect(0, 0, w, h, p);
        p.setAlpha(255);

        float scale = 0.90f + 0.10f * easeOut(Math.min(1f, overT / 0.38f));
        float cw = w * 0.84f;
        float ch = h * 0.550f;
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float l = cx - cw * 0.5f;
        float top = cy - ch * 0.5f;

        cv.save();
        cv.translate(cx, cy);
        cv.scale(scale, scale);
        cv.translate(-cx, -cy);

        p.setStyle(Paint.Style.FILL);
        for (int i = 3; i >= 1; i--) {
            float off = i * 5f * d;
            r.set(l - off, top - off + 3f * d, l + cw + off, top + ch + off);
            p.setColor(0xFF000000);
            p.setAlpha(20 + (4 - i) * 12);
            cv.drawRoundRect(r, u * 0.045f, u * 0.045f, p);
        }

        p.setColor(0xF2141A2E);
        p.setAlpha(245);
        r.set(l, top, l + cw, top + ch);
        cv.drawRoundRect(r, u * 0.045f, u * 0.045f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f * d);
        p.setColor(0x22FFFFFF);
        cv.drawRoundRect(r, u * 0.045f, u * 0.045f, p);
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(255);

        text(cv, txtGameOver, cx, top + ch * 0.075f, u * 0.027f, 0xAAFFFFFF, tfBold);

        if (newRecord) {
            t.setTypeface(tfBold);
            t.setTextSize(u * 0.024f);
            float tw = t.measureText(txtNewRecord);
            float pw = tw + u * 0.07f;
            float ph = u * 0.058f;
            float by = top + ch * 0.145f;
            float pulse = 0.72f + 0.28f * (float) Math.sin(time * 4.5f);
            r.set(cx - pw * 0.5f, by - ph * 0.5f, cx + pw * 0.5f, by + ph * 0.5f);
            p.setColor(withAlpha(accentColor(), 0.14f * pulse + 0.04f));
            cv.drawRoundRect(r, ph * 0.5f, ph * 0.5f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.4f * d);
            p.setColor(withAlpha(accentColor(), 0.55f * pulse));
            cv.drawRoundRect(r, ph * 0.5f, ph * 0.5f, p);
            p.setStyle(Paint.Style.FILL);
            text(cv, txtNewRecord, cx, by, u * 0.024f,
                    withAlpha(accentColor(), 0.75f + 0.25f * pulse), tfBold);
        }

        text(cv, txtScoreLabel, cx, top + ch * 0.235f, u * 0.023f, 0x88FFFFFF, tfBold);
        textShadow(cv, Integer.toString((int) overScore), cx, top + ch * 0.355f,
                u * 0.160f, WHITE, tfBlack);
        text(cv, txtBest + "   " + best, cx, top + ch * 0.445f,
                u * 0.030f, 0xCCFFFFFF, tfBold);
        if (runBestCombo > 1) {
            text(cv, txtStreak + "   ×" + runBestCombo, cx, top + ch * 0.503f,
                    u * 0.026f, 0x99FFFFFF, tfMed);
        }

        text(cv, getResources().getString(R.string.coins_earned, runCoins), cx,
                top + ch * 0.563f, u * 0.026f, accentColor(), tfBlack);

        float dbh = u * 0.082f;
        float dby = top + ch * 0.607f;
        doubleRect.set(cx - cw * 0.34f, dby, cx + cw * 0.34f, dby + dbh);
        if (coinsDoubled) {
            p.setColor(withAlpha(accentColor(), 0.20f));
            cv.drawRoundRect(doubleRect, dbh * 0.5f, dbh * 0.5f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.4f * d);
            p.setColor(withAlpha(accentColor(), 0.65f));
            cv.drawRoundRect(doubleRect, dbh * 0.5f, dbh * 0.5f, p);
            p.setStyle(Paint.Style.FILL);
            text(cv, getResources().getString(R.string.coins_doubled, runCoins),
                    cx, doubleRect.centerY(), u * 0.022f, accentColor(), tfBlack);
        } else {
            p.setColor(0x18FFFFFF);
            cv.drawRoundRect(doubleRect, dbh * 0.5f, dbh * 0.5f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.4f * d);
            p.setColor(withAlpha(accentColor(), 0.72f));
            cv.drawRoundRect(doubleRect, dbh * 0.5f, dbh * 0.5f, p);
            p.setStyle(Paint.Style.FILL);
            text(cv, txtDoubleCoins, cx, dby + dbh * 0.38f, u * 0.023f,
                    WHITE, tfBlack);
            text(cv, txtDoubleHint, cx, dby + dbh * 0.76f, u * 0.0145f,
                    withAlpha(accentColor(), 0.9f), tfMed);
        }

        float rbw = cw * 0.72f;
        float rbh = u * 0.105f;
        float rby = top + ch * 0.755f;
        retryRect.set(cx - rbw * 0.5f, rby, cx + rbw * 0.5f, rby + rbh);

        p.setColor(0xFFF2C14E);
        r.set(cx - rbw * 0.5f, rby + 4f * d, cx + rbw * 0.5f, rby + rbh + 4f * d);
        cv.drawRoundRect(r, rbh * 0.5f, rbh * 0.5f, p);
        p.setColor(GOLD_HI);
        r.set(cx - rbw * 0.5f, rby, cx + rbw * 0.5f, rby + rbh);
        cv.drawRoundRect(r, rbh * 0.5f, rbh * 0.5f, p);
        p.setColor(0x55FFFFFF);
        r.set(cx - rbw * 0.5f + rbh * 0.28f, rby + rbh * 0.14f,
                cx + rbw * 0.5f - rbh * 0.28f, rby + rbh * 0.48f);
        cv.drawRoundRect(r, rbh * 0.22f, rbh * 0.22f, p);

        text(cv, txtRetry, cx, rby + rbh * 0.5f, u * 0.042f, INK, tfBlack);

        float mcy = top + ch * 0.925f;
        menuRect.set(cx - w * 0.20f, mcy - h * 0.035f,
                cx + w * 0.20f, mcy + h * 0.035f);
        text(cv, txtMenu, cx, mcy, u * 0.026f, 0x99FFFFFF, tfBold);

        cv.restore();
    }

    private void text(Canvas cv, String s, float cx, float cy, float size, int color, Typeface tf) {
        t.setTypeface(tf);
        t.setTextSize(size);
        t.setTextAlign(Paint.Align.CENTER);
        t.setColor(color);
        t.setShadowLayer(0f, 0f, 0f, 0);
        t.getFontMetrics(fm);
        cv.drawText(s, cx, cy - (fm.ascent + fm.descent) * 0.5f, t);
    }

    private void textShadow(Canvas cv, String s, float cx, float cy, float size, int color, Typeface tf) {
        t.setTypeface(tf);
        t.setTextSize(size);
        t.setTextAlign(Paint.Align.CENTER);
        t.setColor(color);
        t.setShadowLayer(size * 0.09f, 0f, size * 0.035f, 0x99000000);
        t.getFontMetrics(fm);
        cv.drawText(s, cx, cy - (fm.ascent + fm.descent) * 0.5f, t);
        t.setShadowLayer(0f, 0f, 0f, 0);
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_DOWN) return true;
        float x = e.getX();
        float y = e.getY();

        if (adPending || transitioning) return true;

        if (state == MENU) {
            if (soundRect.contains(x, y)) {
                toggleSound();
            } else if (skinsRect.contains(x, y)) {
                openSkins();
            } else if (leadersRect.contains(x, y)) {
                openLeaders();
            } else if (privacyRect.contains(x, y)) {
                if (host != null) host.showPrivacyOptions();
            } else if (btnRect.contains(x, y)) {
                startGame();
            }
            return true;
        }

        if (state == SKINS) {
            if (dialogSkin >= 0) {
                if (backRect.contains(x, y)) {
                    dialogSkin = -1;
                    sfx(sUi, 0.95f, 0.45f);
                } else if (dialogAdRect.contains(x, y)) {
                    requestSkinAd(dialogSkin);
                } else if (dialogCoinRect.contains(x, y)) {
                    unlockWithCoins();
                } else if (dialogCancelRect.contains(x, y)) {
                    dialogSkin = -1;
                    sfx(sUi, 0.95f, 0.45f);
                }
                return true;
            }
            if (backRect.contains(x, y)) {
                toMenu();
                sfx(sUi, 0.95f, 0.45f);
                return true;
            }
            if (!pagePrevRect.isEmpty() && pagePrevRect.contains(x, y)) {
                if (skinPage > 0) {
                    skinPage--;
                    dialogSkin = -1;
                    sfx(sUi, 1.0f, 0.5f);
                }
                return true;
            }
            if (!pageNextRect.isEmpty() && pageNextRect.contains(x, y)) {
                int pages = (skins.length + 5) / 6;
                if (skinPage < pages - 1) {
                    skinPage++;
                    dialogSkin = -1;
                    sfx(sUi, 1.0f, 0.5f);
                }
                return true;
            }
            int start = skinPage * 6;
            for (int i = 0; i < cardRects.length; i++) {
                int index = start + i;
                if (index >= skins.length) break;
                if (cardRects[i].contains(x, y)) {
                    if (unlocked[index]) {
                        selectSkin(index);
                    } else {
                        dialogSkin = index;
                        sfx(sUi, 1.05f, 0.5f);
                    }
                    return true;
                }
            }
            return true;
        }

        if (state == LEADERS) {
            if (backRect.contains(x, y)) {
                toMenu();
                sfx(sUi, 0.95f, 0.45f);
            } else if (!globalRect.isEmpty() && globalRect.contains(x, y)) {
                sfx(sUi, 1.05f, 0.5f);
                if (globalMode) {
                    globalMode = false;
                    globalError = null;
                } else {
                    requestGlobalScores();
                }
            } else if (globalMode && globalError != null
                    && !retryGlobalRect.isEmpty() && retryGlobalRect.contains(x, y)) {
                sfx(sUi, 1.0f, 0.5f);
                requestGlobalScores();
            }
            return true;
        }

        if (state == PLAY) {
            if (tapLock > 0f) return true;
            tapLock = 0.07f;
            place();
            return true;
        }

        // OVER
        if (overT < 0.32f) return true;
        if (doubleRect.contains(x, y)) {
            if (coinsDoubled) {
                showMessage(getResources().getString(R.string.coins_doubled, runCoins));
            } else if (overT >= 0.40f) {
                requestDoubleCoins();
            }
            return true;
        }
        if (retryRect.contains(x, y) && overT >= 0.45f) {
            retryFromOver();
        } else if (menuRect.contains(x, y)) {
            menuFromOver();
        }
        return true;
    }

    private void openSkins() {
        setState(SKINS);
        dialogSkin = -1;
        adPending = false;
        transitioning = false;
        skinPage = skinIndex / 6;
        sfx(sUi, 1.05f, 0.55f);
    }

    private void openLeaders() {
        board = scoreStore.load();
        playerName = host != null ? host.getGlobalPlayerName() : "";
        setState(LEADERS);
        dialogSkin = -1;
        adPending = false;
        transitioning = false;
        globalError = null;
        globalLoading = false;
        globalLoaded = false;
        globalTop.clear();
        globalTotal = 0;
        globalMode = host != null && host.isGlobalLeaderboardConfigured();
        if (globalMode) requestGlobalScores();
        sfx(sUi, 1.05f, 0.55f);
    }

    private void requestGlobalScores() {
        if (host == null || !host.isGlobalLeaderboardConfigured()) {
            globalMode = false;
            globalLoading = false;
            return;
        }
        globalMode = true;
        globalLoading = true;
        globalLoaded = false;
        globalError = null;
        host.requestGlobalLeaderboard();
    }

    /** Called by MainActivity when the anonymous global top has loaded. */
    public void onGlobalLeaderboard(List<GlobalLeaderboard.Entry> top, int total) {
        globalLoading = false;
        globalLoaded = true;
        globalError = null;
        globalTotal = total;
        globalTop.clear();
        if (top != null) globalTop.addAll(top);
    }

    /** Called by MainActivity when the global top could not be loaded. */
    public void onGlobalLeaderboardFailed() {
        globalLoading = false;
        globalLoaded = false;
        globalError = "offline";
    }

    private void selectSkin(int index) {
        if (index < 0 || index >= skins.length || !unlocked[index]) return;
        skinIndex = index;
        skyHue = skins[index].baseHue;
        skyTarget = skins[index].baseHue;
        buildSky();
        saveProgress();
        showMessage(txtSkinSelected);
        sfx(sUi, 1.2f, 0.6f);
    }

    private void requestSkinAd(int index) {
        if (host == null || adPending) return;
        if (index < 0 || index >= skins.length || unlocked[index] || !skins[index].adUnlock) return;
        adPending = true;
        host.requestRewarded("skin:" + skins[index].id);
    }

    private void requestDoubleCoins() {
        if (host == null || adPending || coinsDoubled) return;
        adPending = true;
        host.requestRewarded("coins");
    }

    private void unlockWithCoins() {
        if (dialogSkin < 0 || dialogSkin >= skins.length) return;
        Skin s = skins[dialogSkin];
        if (coins < s.price) {
            showMessage(txtNotEnoughCoins);
            sfx(sOver, 1.4f, 0.35f);
            return;
        }
        coins -= s.price;
        unlocked[dialogSkin] = true;
        skinIndex = dialogSkin;
        skinPage = skinIndex / 6;
        skyHue = s.baseHue;
        skyTarget = s.baseHue;
        buildSky();
        saveProgress();
        dialogSkin = -1;
        showMessage(txtSkinUnlocked);
        sfx(sPerfect, 1f, 0.7f);
    }

    private void retryFromOver() {
        if (transitioning) return;
        transitioning = true;
        sfx(sUi, 1.05f, 0.55f);
        if (host == null) {
            transitioning = false;
            startGame();
            return;
        }
        host.requestInterstitial(() -> {
            transitioning = false;
            startGame();
        });
    }

    private void menuFromOver() {
        if (transitioning) return;
        transitioning = true;
        sfx(sUi, 0.95f, 0.5f);
        if (host == null) {
            transitioning = false;
            toMenu();
            return;
        }
        host.requestInterstitial(() -> {
            transitioning = false;
            toMenu();
        });
    }

    /** Called by MainActivity when a rewarded ad was completed. */
    public void onAdReward(String placement) {
        adPending = false;
        if (placement == null) return;
        if (placement.startsWith("skin:")) {
            String id = placement.substring(5);
            int index = -1;
            for (int i = 0; i < skins.length; i++) {
                if (skins[i].id.equals(id)) {
                    index = i;
                    break;
                }
            }
            if (index >= 0) {
                unlocked[index] = true;
                skinIndex = index;
                skinPage = index / 6;
                skyHue = skins[index].baseHue;
                skyTarget = skins[index].baseHue;
                buildSky();
                saveProgress();
                dialogSkin = -1;
                showMessage(txtSkinUnlocked);
                sfx(sPerfect, 1f, 0.8f);
            }
        } else if ("coins".equals(placement)) {
            if (!coinsDoubled) {
                coins += runCoins;
                coinsDoubled = true;
                saveProgress();
                showMessage(getResources().getString(R.string.coins_doubled, runCoins));
                sfx(sMilestone, 1.05f, 0.75f);
            }
        }
    }

    /** Called by MainActivity when a rewarded ad could not be shown. */
    public void onAdFailed(String placement) {
        adPending = false;
        showMessage(txtAdFailed);
    }

    public int getBest() {
        return best;
    }

    // ------------------------------------------------------------------ model

    private static class Block {
        float x;
        float width;
        int level;
        int color;
        boolean perfect;

        Block(float x, float width, int level, int color, boolean perfect) {
            this.x = x;
            this.width = width;
            this.level = level;
            this.color = color;
            this.perfect = perfect;
        }
    }

    private static class Particle {
        float x, y, vx, vy, g, life, maxLife, size;
        int color;
    }

    private static class Debris {
        float x, y, w, h, vx, vy, rot, vr, life, maxLife;
        int color;
    }

    private static class FloatText {
        String text;
        float x, y, life;
        int color;

        FloatText(String text, float x, float y, int color) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.color = color;
            this.life = 0.9f;
        }
    }

    private static class Deco {
        float x, y, w, speed, alpha, phase;
        int color;
    }
}
