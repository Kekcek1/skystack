package com.skystack.game;

import android.app.Activity;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;

public class MainActivity extends Activity implements GameHost {

    private GameView game;
    private FrameLayout bannerHost;
    private AdsManager ads;
    private GlobalLeaderboard leaderboard;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        }
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0B1020);

        game = new GameView(this, this);
        root.addView(game, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        bannerHost = new FrameLayout(this);
        bannerHost.setVisibility(View.GONE);
        FrameLayout.LayoutParams bannerParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        root.addView(bannerHost, bannerParams);

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                bottom = insets.getInsets(WindowInsets.Type.systemBars()).bottom;
            } else {
                bottom = insets.getSystemWindowInsetBottom();
            }
            bannerHost.setPadding(0, 0, 0, bottom + dp(4));
            return insets;
        });

        setContentView(root);

        ads = new AdsManager(this, bannerHost);
        ads.init();
        leaderboard = new GlobalLeaderboard(this);
        leaderboard.flushPending();

        hideSystemUi();
        root.requestApplyInsets();
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void hideSystemUi() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.systemBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUi();
    }

    @Override
    public void onBackPressed() {
        if (game != null && game.handleBack()) {
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (game != null) game.onPauseGame();
        if (ads != null) ads.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (game != null) game.onResumeGame();
        if (ads != null) ads.onResume();
    }

    @Override
    protected void onDestroy() {
        if (ads != null) ads.destroy();
        if (leaderboard != null) leaderboard.shutdown();
        super.onDestroy();
    }

    // ------------------------------------------------------------------ GameHost

    @Override
    public void requestRewarded(String placement) {
        ads.showRewarded(placement,
                () -> runOnUiThread(() -> game.onAdReward(placement)),
                () -> runOnUiThread(() -> game.onAdFailed(placement)));
    }

    @Override
    public void requestInterstitial(Runnable onDone) {
        ads.showInterstitial(() -> runOnUiThread(onDone));
    }

    @Override
    public void onScreenChanged(boolean menuLike) {
        if (ads != null) ads.setBannerVisible(menuLike);
    }

    @Override
    public void submitScore(int score) {
        if (leaderboard != null) leaderboard.submit(score);
    }

    @Override
    public void noteRunFinished() {
        if (ads != null) ads.noteRunFinished();
    }

    @Override
    public boolean isGlobalLeaderboardConfigured() {
        return leaderboard != null && leaderboard.isConfigured();
    }

    @Override
    public void requestGlobalLeaderboard() {
        if (leaderboard == null) return;
        leaderboard.fetchTop(new GlobalLeaderboard.FetchCallback() {
            @Override
            public void onLoaded(java.util.List<GlobalLeaderboard.Entry> top, int total) {
                runOnUiThread(() -> {
                    if (game != null) game.onGlobalLeaderboard(top, total);
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    if (game != null) game.onGlobalLeaderboardFailed();
                });
            }
        });
    }

    @Override
    public String getGlobalPlayerName() {
        return leaderboard != null ? leaderboard.getPlayerName() : "";
    }

    @Override
    public void showPrivacyOptions() {
        if (ads != null) ads.showPrivacyOptions();
    }

    @Override
    public void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
