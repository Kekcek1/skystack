package com.skystack.game;

/** Bridge between the Canvas UI and the Android services (ads, leaderboard). */
public interface GameHost {
    void requestRewarded(String placement);

    void requestInterstitial(Runnable onDone);

    void onScreenChanged(boolean menuLike);

    void submitScore(int score);

    void noteRunFinished();

    boolean isGlobalLeaderboardConfigured();

    void requestGlobalLeaderboard();

    String getGlobalPlayerName();

    void showPrivacyOptions();

    void toast(String message);
}
