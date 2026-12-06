package com.skystack.game;

import android.content.res.Resources;

/**
 * Visual theme for the tower. Every skin changes the block palette, the sky and
 * the surface pattern painted on each block.
 */
public final class Skin {
    public static final int PAT_NONE = 0;
    public static final int PAT_BRICK = 1;
    public static final int PAT_WOOD = 2;
    public static final int PAT_IVY = 3;
    public static final int PAT_SUN = 4;
    public static final int PAT_NEON = 5;
    public static final int PAT_WAVE = 6;
    public static final int PAT_DOTS = 7;
    public static final int PAT_METAL = 8;
    public static final int PAT_LAVA = 9;
    public static final int PAT_ICE = 10;
    public static final int PAT_STARS = 11;

    public final String id;
    public final int nameRes;
    public final int descRes;
    public final float baseHue;
    public final float hueStep;
    public final float lightSat;
    public final float lightVal;
    public final float darkSat;
    public final float darkVal;
    public final float skyTopSat;
    public final float skyTopVal;
    public final float skyBottomSat;
    public final float skyBottomVal;
    public final int accent;
    public final int pattern;
    public final int price;
    public final boolean adUnlock;

    private Skin(String id, int nameRes, int descRes,
                 float baseHue, float hueStep,
                 float lightSat, float lightVal, float darkSat, float darkVal,
                 float skyTopSat, float skyTopVal,
                 float skyBottomSat, float skyBottomVal,
                 int accent, int pattern, int price, boolean adUnlock) {
        this.id = id;
        this.nameRes = nameRes;
        this.descRes = descRes;
        this.baseHue = baseHue;
        this.hueStep = hueStep;
        this.lightSat = lightSat;
        this.lightVal = lightVal;
        this.darkSat = darkSat;
        this.darkVal = darkVal;
        this.skyTopSat = skyTopSat;
        this.skyTopVal = skyTopVal;
        this.skyBottomSat = skyBottomSat;
        this.skyBottomVal = skyBottomVal;
        this.accent = accent;
        this.pattern = pattern;
        this.price = price;
        this.adUnlock = adUnlock;
    }

    public static Skin[] create(Resources res) {
        return new Skin[]{
                new Skin("classic", R.string.skin_classic, R.string.skin_classic_desc,
                        200f, 6f, 0.30f, 1.00f, 0.56f, 0.95f,
                        0.62f, 0.15f, 0.52f, 0.42f, 0xFFFFD166, PAT_NONE, 0, true),
                new Skin("brick", R.string.skin_brick, R.string.skin_brick_desc,
                        16f, 1.5f, 0.56f, 0.82f, 0.70f, 0.62f,
                        0.55f, 0.15f, 0.48f, 0.32f, 0xFFE07A5F, PAT_BRICK, 350, true),
                new Skin("wood", R.string.skin_wood, R.string.skin_wood_desc,
                        28f, 2.5f, 0.50f, 0.78f, 0.68f, 0.54f,
                        0.50f, 0.12f, 0.46f, 0.29f, 0xFFD4A373, PAT_WOOD, 450, true),
                new Skin("ivy", R.string.skin_ivy, R.string.skin_ivy_desc,
                        118f, 5f, 0.38f, 0.88f, 0.64f, 0.62f,
                        0.56f, 0.10f, 0.46f, 0.27f, 0xFF7AE582, PAT_IVY, 600, true),
                new Skin("sunset", R.string.skin_sunset, R.string.skin_sunset_desc,
                        14f, 4f, 0.46f, 1.00f, 0.74f, 0.96f,
                        0.64f, 0.17f, 0.68f, 0.46f, 0xFFFF9E5C, PAT_SUN, 900, true),
                new Skin("neon", R.string.skin_neon, R.string.skin_neon_desc,
                        286f, 9f, 0.52f, 1.00f, 0.86f, 0.96f,
                        0.78f, 0.09f, 0.66f, 0.28f, 0xFF00E5FF, PAT_NEON, 1200, true),
                new Skin("ocean", R.string.skin_ocean, R.string.skin_ocean_desc,
                        190f, 5f, 0.34f, 0.98f, 0.66f, 0.91f,
                        0.66f, 0.11f, 0.58f, 0.38f, 0xFF4CC9F0, PAT_WAVE, 1500, true),
                new Skin("candy", R.string.skin_candy, R.string.skin_candy_desc,
                        330f, 8f, 0.24f, 1.00f, 0.44f, 0.98f,
                        0.46f, 0.21f, 0.34f, 0.54f, 0xFFFF8FAB, PAT_DOTS, 1800, true),
                new Skin("metal", R.string.skin_metal, R.string.skin_metal_desc,
                        210f, 2f, 0.10f, 0.80f, 0.19f, 0.55f,
                        0.30f, 0.09f, 0.24f, 0.24f, 0xFFA8DADC, PAT_METAL, 4000, false),
                new Skin("lava", R.string.skin_lava, R.string.skin_lava_desc,
                        8f, 2f, 0.95f, 0.95f, 0.90f, 0.66f,
                        0.86f, 0.10f, 0.76f, 0.25f, 0xFFFF5D00, PAT_LAVA, 6000, false),
                new Skin("ice", R.string.skin_ice, R.string.skin_ice_desc,
                        195f, 4f, 0.30f, 0.98f, 0.55f, 0.90f,
                        0.55f, 0.12f, 0.45f, 0.40f, 0xFFBDE0FE, PAT_ICE, 8000, false),
                new Skin("cosmic", R.string.skin_cosmic, R.string.skin_cosmic_desc,
                        260f, 12f, 0.50f, 1.00f, 0.85f, 0.90f,
                        0.85f, 0.06f, 0.70f, 0.22f, 0xFFC77DFF, PAT_STARS, 15000, false)
        };
    }
}
