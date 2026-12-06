package com.skystack.game;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;

/**
 * AdMob: consent (UMP), banner on menu screens, interstitial every 6 runs,
 * rewarded ads for skins and coin doubling.
 */
public final class AdsManager {
    private static final String TAG = "SKYSTACK_ADS";
    private static final long INTERSTITIAL_INTERVAL_MS = 120_000L;
    private static final int INTERSTITIAL_EVERY_RUNS = 6;
    private static final long REWARD_TIMEOUT_MS = 15_000L;

    private final Activity activity;
    private final FrameLayout bannerHost;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private boolean adsAllowed = false;
    private boolean initializing;
    private boolean initialized;
    private boolean paused;

    private AdView bannerView;
    private boolean bannerLoaded;
    private boolean bannerWanted = true;

    private RewardedAd rewardedAd;
    private boolean loadingRewarded;
    private String pendingPlacement;
    private Runnable pendingReward;
    private Runnable pendingFail;
    private RewardSession currentReward;

    private InterstitialAd interstitialAd;
    private boolean loadingInterstitial;
    private Runnable interstitialDone;
    private int runsSinceInterstitial;
    private long lastInterstitialAt;

    private final Runnable rewardTimeout = new Runnable() {
        @Override
        public void run() {
            if (pendingPlacement != null) {
                Log.w(TAG, "Rewarded ad load timeout: " + pendingPlacement);
                failPendingReward();
            }
        }
    };

    public AdsManager(Activity activity, FrameLayout bannerHost) {
        this.activity = activity;
        this.bannerHost = bannerHost;
    }

    public void init() {
        try {
            final ConsentInformation consent = UserMessagingPlatform.getConsentInformation(activity);
            ConsentRequestParameters params = new ConsentRequestParameters.Builder()
                    .setTagForUnderAgeOfConsent(false)
                    .build();
            consent.requestConsentInfoUpdate(activity, params,
                    () -> {
                        if (activity.isFinishing()) return;
                        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity, error -> {
                            if (error != null) {
                                Log.w(TAG, "Consent form: " + error.getMessage());
                            }
                            if (consent.canRequestAds()) {
                                adsAllowed = true;
                                startAds();
                            } else {
                                adsAllowed = false;
                                Log.i(TAG, "Ads disabled: consent not granted");
                            }
                        });
                    },
                    error -> {
                        Log.w(TAG, "Consent update failed: " + error.getMessage());
                        adsAllowed = true;
                        startAds();
                    });
        } catch (Throwable t) {
            Log.w(TAG, "UMP unavailable, starting ads", t);
            adsAllowed = true;
            startAds();
        }
    }

    private void startAds() {
        if (!adsAllowed || initializing || initialized) return;
        initializing = true;
        try {
            MobileAds.initialize(activity, status -> {
                initializing = false;
                initialized = true;
                Log.i(TAG, "MobileAds initialized: " + status.getAdapterStatusMap().keySet());
                activity.runOnUiThread(() -> {
                    createBanner();
                    loadRewarded();
                    loadInterstitial();
                });
            });
        } catch (Throwable t) {
            initializing = false;
            Log.e(TAG, "MobileAds init failed", t);
        }
    }

    // ------------------------------------------------------------------ banner

    private void createBanner() {
        if (bannerView != null || !adsAllowed || activity.isFinishing()) return;
        try {
            bannerView = new AdView(activity);
            bannerView.setAdUnitId(activity.getString(R.string.admob_banner_id));
            bannerView.setAdSize(AdSize.BANNER);
            bannerView.setAdListener(new AdListener() {
                @Override
                public void onAdLoaded() {
                    bannerLoaded = true;
                    updateBannerVisibility();
                    Log.i(TAG, "Banner loaded");
                }

                @Override
                public void onAdFailedToLoad(LoadAdError error) {
                    bannerLoaded = false;
                    updateBannerVisibility();
                    Log.w(TAG, "Banner failed: " + error.getMessage());
                }
            });
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            bannerHost.addView(bannerView, lp);
            bannerView.loadAd(new AdRequest.Builder().build());
        } catch (Throwable t) {
            Log.e(TAG, "Banner creation failed", t);
        }
        updateBannerVisibility();
    }

    private void updateBannerVisibility() {
        if (bannerHost == null) return;
        boolean show = adsAllowed && bannerWanted && bannerLoaded && !paused;
        bannerHost.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    public void setBannerVisible(boolean visible) {
        bannerWanted = visible;
        updateBannerVisibility();
        if (visible && bannerView != null && !bannerLoaded) {
            bannerView.loadAd(new AdRequest.Builder().build());
        }
    }

    // ------------------------------------------------------------------ rewarded

    public void showRewarded(String placement, Runnable onReward, Runnable onFail) {
        if (!adsAllowed) {
            if (onFail != null) onFail.run();
            return;
        }
        if (currentReward != null || pendingPlacement != null) {
            Log.w(TAG, "Rewarded already busy: " + placement);
            if (onFail != null) onFail.run();
            return;
        }
        if (rewardedAd != null) {
            presentRewarded(placement, onReward, onFail);
            return;
        }
        pendingPlacement = placement;
        pendingReward = onReward;
        pendingFail = onFail;
        handler.removeCallbacks(rewardTimeout);
        handler.postDelayed(rewardTimeout, REWARD_TIMEOUT_MS);
        loadRewarded();
    }

    private void loadRewarded() {
        if (loadingRewarded || !adsAllowed || activity.isFinishing()) return;
        loadingRewarded = true;
        try {
            RewardedAd.load(activity,
                    activity.getString(R.string.admob_rewarded_id),
                    new AdRequest.Builder().build(),
                    new RewardedAdLoadCallback() {
                        @Override
                        public void onAdLoaded(RewardedAd ad) {
                            loadingRewarded = false;
                            rewardedAd = ad;
                            Log.i(TAG, "Rewarded loaded");
                            if (pendingPlacement != null) {
                                String p = pendingPlacement;
                                Runnable r = pendingReward;
                                Runnable f = pendingFail;
                                clearPendingReward();
                                presentRewarded(p, r, f);
                            }
                        }

                        @Override
                        public void onAdFailedToLoad(LoadAdError error) {
                            loadingRewarded = false;
                            rewardedAd = null;
                            Log.w(TAG, "Rewarded failed: " + error.getMessage());
                            if (pendingPlacement != null) failPendingReward();
                        }
                    });
        } catch (Throwable t) {
            loadingRewarded = false;
            Log.e(TAG, "Rewarded load exception", t);
            if (pendingPlacement != null) failPendingReward();
        }
    }

    private void presentRewarded(String placement, final Runnable onReward, final Runnable onFail) {
        if (rewardedAd == null) {
            if (onFail != null) onFail.run();
            return;
        }
        final RewardSession session = new RewardSession(placement, onReward, onFail);
        currentReward = session;
        final RewardedAd ad = rewardedAd;
        rewardedAd = null;
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdShowedFullScreenContent() {
                Log.i(TAG, "Rewarded shown: " + placement);
            }

            @Override
            public void onAdDismissedFullScreenContent() {
                RewardSession done = currentReward;
                currentReward = null;
                loadRewarded();
                if (done != null && !done.earned && done.onFail != null) {
                    done.onFail.run();
                }
            }

            @Override
            public void onAdFailedToShowFullScreenContent(AdError error) {
                Log.w(TAG, "Rewarded show failed: " + error.getMessage());
                RewardSession done = currentReward;
                currentReward = null;
                loadRewarded();
                if (done != null && done.onFail != null) done.onFail.run();
            }
        });
        try {
            ad.show(activity, rewardItem -> {
                if (currentReward != null) {
                    currentReward.earned = true;
                    if (currentReward.onReward != null) currentReward.onReward.run();
                }
            });
        } catch (Throwable t) {
            Log.e(TAG, "Rewarded show exception", t);
            currentReward = null;
            loadRewarded();
            if (onFail != null) onFail.run();
        }
    }

    private void clearPendingReward() {
        pendingPlacement = null;
        pendingReward = null;
        pendingFail = null;
        handler.removeCallbacks(rewardTimeout);
    }

    private void failPendingReward() {
        Runnable f = pendingFail;
        clearPendingReward();
        if (f != null) f.run();
    }

    // ------------------------------------------------------------------ interstitial

    public void noteRunFinished() {
        runsSinceInterstitial++;
    }

    public void showInterstitial(final Runnable onDone) {
        if (!adsAllowed || interstitialAd == null
                || runsSinceInterstitial < INTERSTITIAL_EVERY_RUNS
                || System.currentTimeMillis() - lastInterstitialAt < INTERSTITIAL_INTERVAL_MS) {
            if (onDone != null) onDone.run();
            return;
        }
        final InterstitialAd ad = interstitialAd;
        interstitialAd = null;
        interstitialDone = onDone;
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                lastInterstitialAt = System.currentTimeMillis();
                runsSinceInterstitial = 0;
                loadInterstitial();
                Runnable r = interstitialDone;
                interstitialDone = null;
                if (r != null) r.run();
            }

            @Override
            public void onAdFailedToShowFullScreenContent(AdError error) {
                Log.w(TAG, "Interstitial show failed: " + error.getMessage());
                loadInterstitial();
                Runnable r = interstitialDone;
                interstitialDone = null;
                if (r != null) r.run();
            }
        });
        try {
            ad.show(activity);
        } catch (Throwable t) {
            Log.e(TAG, "Interstitial show exception", t);
            Runnable r = interstitialDone;
            interstitialDone = null;
            loadInterstitial();
            if (r != null) r.run();
        }
    }

    private void loadInterstitial() {
        if (loadingInterstitial || !adsAllowed || activity.isFinishing()) return;
        loadingInterstitial = true;
        try {
            InterstitialAd.load(activity,
                    activity.getString(R.string.admob_interstitial_id),
                    new AdRequest.Builder().build(),
                    new InterstitialAdLoadCallback() {
                        @Override
                        public void onAdLoaded(InterstitialAd ad) {
                            loadingInterstitial = false;
                            interstitialAd = ad;
                            Log.i(TAG, "Interstitial loaded");
                        }

                        @Override
                        public void onAdFailedToLoad(LoadAdError error) {
                            loadingInterstitial = false;
                            interstitialAd = null;
                            Log.w(TAG, "Interstitial failed: " + error.getMessage());
                        }
                    });
        } catch (Throwable t) {
            loadingInterstitial = false;
            Log.e(TAG, "Interstitial load exception", t);
        }
    }

    // ------------------------------------------------------------------ consent & lifecycle

    public void showPrivacyOptions() {
        try {
            UserMessagingPlatform.showPrivacyOptionsForm(activity, error -> {
                if (error != null) {
                    Log.w(TAG, "Privacy form: " + error.getMessage());
                    Toast.makeText(activity, R.string.privacy_unavailable, Toast.LENGTH_SHORT).show();
                } else if (UserMessagingPlatform.getConsentInformation(activity).canRequestAds()) {
                    adsAllowed = true;
                    startAds();
                    updateBannerVisibility();
                } else {
                    adsAllowed = false;
                    updateBannerVisibility();
                }
            });
        } catch (Throwable t) {
            Toast.makeText(activity, R.string.privacy_unavailable, Toast.LENGTH_SHORT).show();
        }
    }

    public void onPause() {
        paused = true;
        if (bannerView != null) bannerView.pause();
        updateBannerVisibility();
    }

    public void onResume() {
        paused = false;
        if (bannerView != null) bannerView.resume();
        updateBannerVisibility();
    }

    public void destroy() {
        handler.removeCallbacksAndMessages(null);
        currentReward = null;
        pendingPlacement = null;
        pendingReward = null;
        pendingFail = null;
        rewardedAd = null;
        interstitialAd = null;
        if (bannerView != null) {
            try {
                bannerView.destroy();
            } catch (Throwable ignored) {
            }
            bannerView = null;
        }
    }

    private static final class RewardSession {
        final String placement;
        final Runnable onReward;
        final Runnable onFail;
        boolean earned;

        RewardSession(String placement, Runnable onReward, Runnable onFail) {
            this.placement = placement;
            this.onReward = onReward;
            this.onFail = onFail;
        }
    }
}
