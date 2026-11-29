package com.mihir.tvhome;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.Calendar;
import java.util.Random;
import java.util.TimeZone;

/**
 * The screensaver's painted landscape: sky, sun or moon, mountain ridges and forest in muted warm
 * colours. The palette follows the season, the sun's real height over the TV's location and the
 * weather. Painted once into a bitmap; the screensaver draws falling snow and rain on top.
 */
final class Scene {
    static final int CLEAR = 0, CLOUDS = 1, OVERCAST = 2, FOG = 3, RAIN = 4, SNOW = 5, STORM = 6;
    static final int WINTER = 0, SPRING = 1, SUMMER = 2, AUTUMN = 3;
    // Landscapes, taking turns every VIEW_MINUTES.
    static final int MOUNTAINS = 0, LAKE = 1, COAST = 2, FIELDS = 3, FOREST = 4, VIEWS = 5;
    static final int VIEW_MINUTES = 20;

    final int kind, season, view;
    final boolean snowy;
    final double elev, hourAngle, noonElev, moonPhase; // degrees; phase 0 new .. 0.5 full .. 1
    final long seed;

    /** WMO weather code to the kind of sky painted for it. */
    static int kind(int code) {
        if (code <= 0) return CLEAR; // also "no reading yet"
        if (code <= 2) return CLOUDS;
        if (code == 3) return OVERCAST;
        if (code == 45 || code == 48) return FOG;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return SNOW;
        if (code >= 95) return STORM;
        return RAIN; // drizzle, rain, sleet, showers
    }

    Scene(int view, int kind, int season, boolean snowy, double elev, double hourAngle, double noonElev, double moonPhase,
            long seed) {
        this.view = view;
        this.kind = kind;
        this.season = season;
        this.snowy = snowy;
        this.elev = elev;
        this.hourAngle = hourAngle;
        this.noonElev = noonElev;
        this.moonPhase = moonPhase;
        this.seed = seed;
    }

    /** The scene for the last weather reading (or none) at this moment. */
    static Scene of(Weather w, long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        boolean located = w != null && (w.lat != 0 || w.lon != 0);
        double lat = located ? w.lat : 50;
        double lon = located ? w.lon : TimeZone.getDefault().getOffset(now) / 3600000.0 * 15;
        int kind = kind(w == null ? -1 : w.code);
        int m = c.get(Calendar.MONTH);
        if (lat < 0) m = (m + 6) % 12;
        int season = m == 11 || m <= 1 ? WINTER : m <= 4 ? SPRING : m <= 7 ? SUMMER : AUTUMN;
        // Snow on the ground in winter, while it snows, or once it's properly cold (Irkutsk in November).
        boolean snowy = (season == WINTER && (w == null || w.temp < 8)) || kind == SNOW || (w != null && w.temp <= -3);
        double[] sun = sun(lat, lon, now);
        double moon = (((now - 947182440000L) / 86400000.0 / 29.530588853) % 1 + 1) % 1; // from the new moon of 6 Jan 2000
        long seed = c.get(Calendar.YEAR) * 1000L + c.get(Calendar.DAY_OF_YEAR); // a new landscape every day
        int view = (int) ((now / (VIEW_MINUTES * 60000L) + seed) % VIEWS);
        return new Scene(view, kind, season, snowy, sun[0], sun[1], sun[2], moon, seed);
    }

    /** Changes when the picture would visibly change: the sun moves a few degrees, the weather turns. */
    String key() {
        return view + "," + season + "," + snowy + "," + kind + "," + Math.round(elev / 2) + "," + Math.round(hourAngle / 8) + "," + seed;
    }

    /** {elevation, hour angle (negative before noon), elevation at noon}, degrees. Low-precision solar position. */
    static double[] sun(double lat, double lon, long ms) {
        double d = ms / 86400000.0 - 10957.5; // days since J2000
        double g = Math.toRadians(357.529 + 0.98560028 * d);
        double q = 280.459 + 0.98564736 * d;
        double l = Math.toRadians(q + 1.915 * Math.sin(g) + 0.020 * Math.sin(2 * g));
        double e = Math.toRadians(23.439 - 0.00000036 * d);
        double ra = Math.atan2(Math.cos(e) * Math.sin(l), Math.cos(l));
        double dec = Math.asin(Math.sin(e) * Math.sin(l));
        double gmst = 18.697374558 + 24.06570982441908 * d; // hours
        double ha = Math.toRadians(gmst * 15 + lon) - ra;
        ha = Math.atan2(Math.sin(ha), Math.cos(ha));
        double phi = Math.toRadians(lat);
        double el = Math.asin(Math.sin(phi) * Math.sin(dec) + Math.cos(phi) * Math.cos(dec) * Math.cos(ha));
        return new double[]{Math.toDegrees(el), Math.toDegrees(ha), 90 - Math.abs(lat - Math.toDegrees(dec))};
    }

    // ---------------------------------------------------------------- palette

    // Sky {top, middle, horizon} by sun elevation: night, twilight, sunrise/sunset, low sun, day.
    private static final double[] SKY_AT = {-12, -5, 0, 8, 25};
    private static final int[][] SKY = {
            {0xFF1A1720, 0xFF26212B, 0xFF3A3036},
            {0xFF221F31, 0xFF4E3746, 0xFF8E5B4C},
            {0xFF35344C, 0xFF9A5E55, 0xFFE09A6E},
            {0xFF55607A, 0xFFB98C76, 0xFFEDC394},
            {0xFF7D8E9E, 0xFFBFB6A6, 0xFFEAD7B8},
    };
    // Light falling on the land, {r, g, b} multipliers, same elevations.
    private static final float[][] LIGHT = {
            {0.40f, 0.37f, 0.42f}, {0.48f, 0.41f, 0.44f}, {0.70f, 0.52f, 0.46f}, {0.95f, 0.80f, 0.68f}, {1f, 0.95f, 0.88f},
    };
    // Ridges far to near, then pines, snow on branches, leafy trees.
    private static final int[][] LAND = {
            {0xFFD6CDCB, 0xFFC3B9B9, 0xFFAEA4A6, 0xFF9A9093, 0xFF8C8285}, // snow
            {0xFF8C8794, 0xFF8A8F84, 0xFF8C9A72, 0xFF65744A, 0xFF3E4A2E}, // spring
            {0xFF8A8494, 0xFF7E8470, 0xFF7A8754, 0xFF55633A, 0xFF353F24}, // summer
            {0xFF8E8088, 0xFF9C8370, 0xFFAE7E4E, 0xFF87532F, 0xFF4A3022}, // autumn
    };
    private static final int[] PINE = {0xFF2A2729, 0xFF263024, 0xFF20291A, 0xFF2C2A20};
    private static final int[][] LEAVES = {
            {},
            {0xFF7D9450, 0xFF93A564, 0xFFC9AE9C},
            {0xFF5E6E36, 0xFF6F7A3C, 0xFF4E5E30},
            {0xFFA35A2E, 0xFFB98A3E, 0xFF8C4A2A, 0xFFC0703A},
    };
    private static final float[] BASE = {0.50f, 0.565f, 0.645f, 0.735f, 0.86f};
    private static final float[] AMP = {0.16f, 0.11f, 0.055f, 0.04f, 0.03f};

    private int[] sky;
    private float[] light;
    private float[] haze;
    private boolean heavy;
    private float glow;
    private int ground;      // LAND/PINE/LEAVES row: snow or the season
    private Path lastBand;   // outline of the band band() drew last

    // ---------------------------------------------------------------- painting

    Bitmap paint(int w, int h) {
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        Random r = new Random(seed * 31 + 1);
        heavy = kind == OVERCAST || kind == RAIN || kind == SNOW || kind == STORM;
        float dull = kind == CLEAR ? 0 : kind == CLOUDS ? 0.2f : kind == FOG ? 0.6f : 0.5f;
        float dim = kind == STORM ? 0.7f : heavy || kind == FOG ? 0.85f : 1f;
        float t = stop(elev);
        int i0 = (int) t, i1 = Math.min(i0 + 1, SKY.length - 1);
        float f = t - i0;
        sky = new int[3];
        for (int k = 0; k < 3; k++) sky[k] = scale(dull(mix(SKY[i0][k], SKY[i1][k], f), dull), dim);
        // Under low cloud at night the sky isn't black but faintly warm with the town's light.
        glow = heavy || kind == FOG ? clamp((float) ((-elev - 2) / 8), 0, 1) : 0;
        int[] town = {0xFF2C2427, 0xFF3A2F2D, 0xFF4C3D36};
        for (int k = 0; k < 3; k++) sky[k] = mix(sky[k], town[k], glow * 0.75f);
        light = new float[3];
        for (int k = 0; k < 3; k++) light[k] = (LIGHT[i0][k] + (LIGHT[i1][k] - LIGHT[i0][k]) * f) * dim;
        haze = kind == FOG ? new float[]{0.88f, 0.76f, 0.6f, 0.42f, 0.18f}
                : heavy ? new float[]{0.7f, 0.55f, 0.38f, 0.22f, 0.06f}
                : new float[]{0.6f, 0.44f, 0.28f, 0.14f, 0.03f};
        // ...and that light picks the land out of the dark instead of hiding it in haze.
        for (int k = 0; k < 3; k++) light[k] += glow * 0.12f;
        for (int k = 0; k < haze.length; k++) haze[k] *= 1 - glow * 0.35f;

        // Sky.
        float horizon = h * 0.55f;
        p.setShader(new LinearGradient(0, 0, 0, horizon, sky, new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        float low = clamp((float) (1 - elev / 15), 0, 1);
        float sunX = w * (0.5f + 0.4f * clamp((float) (hourAngle / 100), -1, 1));
        float sunY = horizon - (float) (elev / Math.max(noonElev, 10)) * (horizon - h * 0.10f);
        // Warm glow along the horizon around sunrise and sunset.
        if (elev > -10 && elev < 10) {
            float a = (float) (1 - Math.abs(elev) / 10) * (heavy ? 0.18f : 0.45f);
            p.setShader(new RadialGradient(sunX, horizon, w * 0.55f, alpha(0xFFF0B07A, a), 0, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
        }
        p.setShader(null);

        float night = clamp((float) ((-elev - 6) / 6), 0, 1);
        if (night > 0 && (kind == CLEAR || kind == CLOUDS)) {
            p.setColor(0xFFF6EBDA);
            float s = w / 1920f;
            for (int i = 0; i < 160; i++) {
                float x = r.nextFloat() * w, y = r.nextFloat() * r.nextFloat() * h * 0.55f;
                p.setAlpha((int) (night * (40 + r.nextInt(150))));
                c.drawCircle(x, y, (0.6f + r.nextFloat() * 1.4f) * s, p);
            }
            p.setAlpha(255);
        }
        if (elev < -3 && !heavy && kind != FOG) moon(c, w * 0.78f, h * 0.19f, h * 0.034f, clamp((float) (-elev - 3) / 4, 0, 1));
        if (elev > -4) {
            boolean seen = !heavy && kind != FOG;
            int disc = mix(0xFFFBF0DA, 0xFFF3A968, low);
            p.setShader(new RadialGradient(sunX, sunY, h * (seen ? 0.5f : 0.7f),
                    alpha(mix(0xFFFFF0D6, 0xFFF2A46A, low), seen ? 0.32f : 0.12f), 0, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);
            if (seen) {
                p.setColor(disc);
                c.drawCircle(sunX, sunY, h * 0.042f, p);
            }
        }
        if (kind != CLEAR) clouds(c, w, h, low, r);

        // Land, far to near.
        ground = snowy ? 0 : season;
        Random rr = new Random(seed), tr = new Random(seed + 7);
        if (view == LAKE) lake(c, bm, w, h, rr, tr);
        else if (view == COAST) coast(c, w, h, rr, tr, sunX, low);
        else if (view == FIELDS) fields(c, w, h, rr, tr);
        else if (view == FOREST) forest(c, w, h, rr, tr);
        else mountains(c, w, h, rr, tr);
        if (kind == FOG) {
            p.setShader(new LinearGradient(0, h * 0.35f, 0, h, new int[]{alpha(sky[2], 0), alpha(sky[2], 0.35f), alpha(sky[2], 0.1f)},
                    null, Shader.TileMode.CLAMP));
            c.drawRect(0, h * 0.35f, w, h, p);
        }

        // Scrim for the clock, weather and calendar along the bottom; a touch at the top.
        p.setShader(new LinearGradient(0, h * 0.42f, 0, h, new int[]{0, 0x99120C08, 0xD9120C08},
                new float[]{0, 0.65f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, h * 0.42f, w, h, p);
        p.setShader(new LinearGradient(0, 0, 0, h * 0.25f, 0x40120C08, 0, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h * 0.25f, p);
        return bm;
    }

    /** One ridge line around base (fraction of h), a y per 4 px: sharp peaks or rolling hills. */
    private static float[] ridge(int w, int h, float base, float amp, boolean peaks, Random r) {
        int n = w / 4 + 2;
        float[] y = new float[n];
        double f1 = peaks ? 1.3 + r.nextDouble() * 1.0 : 0.8 + r.nextDouble() * 0.8;
        double f2 = peaks ? f1 * (2.3 + r.nextDouble() * 0.6) : 2 + r.nextDouble() * 2;
        double f3 = 11 + r.nextDouble() * 8, f4 = 27 + r.nextDouble() * 20, f5 = 0.5 + r.nextDouble() * 0.5;
        double p1 = r.nextDouble() * 9, p2 = r.nextDouble() * 9, p3 = r.nextDouble() * 9, p4 = r.nextDouble() * 9;
        double p5 = r.nextDouble() * 9;
        for (int k = 0; k < n; k++) {
            double t = k * 4.0 / w, v;
            if (peaks) {
                // A slow swell over the range so no two peaks stand equally tall.
                double swell = 0.55 + 0.45 * Math.sin(6.283 * f5 * t + p5);
                v = swell * (0.62 * ridged(f1 * t + p1) + 0.28 * ridged(f2 * t + p2)) + 0.1 * ridged(f2 * 1.7 * t + p4)
                        + 0.05 * Math.sin(6.283 * f3 * t + p3) + 0.02 * Math.sin(6.283 * f4 * t + p4);
            } else {
                v = 0.5 + 0.5 * (0.62 * Math.sin(6.283 * f1 * t + p1) + 0.3 * Math.sin(6.283 * f2 * t + p2)
                        + 0.08 * Math.sin(6.283 * f3 * t + p3));
            }
            y[k] = (float) (h * (base - amp * v));
        }
        return y;
    }

    private static double ridged(double x) {
        return 1 - Math.abs(Math.sin(Math.PI * x));
    }

    /** Snow above the snow line of a mountain ridge. */
    private void caps(Canvas c, Path ridge, int w, int h, int i, float base, float amp) {
        if (!snowy && season == SUMMER && i > 0) return;
        float line = h * (base - amp * (snowy ? 0.45f : season == SUMMER ? 0.85f : 0.68f));
        Path cap = new Path();
        cap.moveTo(0, 0);
        for (int x = 0; x <= w; x += 8) {
            cap.lineTo(x, line + (float) (Math.sin(x * 0.02 + i) * h * 0.008 + Math.sin(x * 0.071) * h * 0.004));
        }
        cap.lineTo(w, 0);
        cap.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(mix(lit(0xFFEDE5DE), sky[2], haze[i]));
        c.save();
        c.clipPath(ridge);
        c.drawPath(cap, p);
        c.restore();
    }

    /**
     * Forest along a ridge: tiny far away (i = 2), tall pines in front (4); leafy trees outside winter.
     * size scales the trees, spacing the gaps between them, leafyShare is the part that aren't pines.
     */
    private void trees(Canvas c, float[] y, int w, int h, int i, Random r, float size, float spacing, float leafyShare) {
        int s = ground;
        float minH = size * (i == 2 ? 0.010f : i == 3 ? 0.02f : 0.05f), maxH = size * (i == 2 ? 0.02f : i == 3 ? 0.042f : 0.12f);
        float gapMin = spacing * (i == 2 ? 0.002f : i == 3 ? 0.004f : 0.008f);
        float gapMax = spacing * (i == 2 ? 0.006f : i == 3 ? 0.009f : 0.025f);
        Path pines = new Path(), snow = new Path();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int[] leaves = LEAVES[s];
        for (float x = -r.nextFloat() * w * gapMax; x < w + h * maxH; x += w * (gapMin + r.nextFloat() * (gapMax - gapMin))) {
            float th = h * (minH + r.nextFloat() * (maxH - minH));
            boolean leafy = leaves.length > 0 && r.nextFloat() < leafyShare;
            int leaf = leafy ? leaves[r.nextInt(leaves.length)] : 0;
            if (i == 2 && Math.sin(x * 0.004 + seed) > 0.3) continue; // meadows between the far woods
            // Rooted a fixed step below the ridge: rooting tall trees lower left their flat bottoms stepped.
            float base = y[Math.max(0, Math.min(y.length - 1, (int) (x / 4)))] + h * maxH * 0.05f;
            if (base >= h * 0.98f) continue; // no land here
            if (leafy) {
                p.setColor(land(leaf, i));
                c.drawRect(x - th * 0.03f, base - th * 0.35f, x + th * 0.03f, base, p);
                c.drawOval(x - th * 0.26f, base - th * 0.85f, x + th * 0.26f, base - th * 0.25f, p);
                continue;
            }
            float half0 = th * 0.2f;
            for (int k = 0; k < 4; k++) {
                float tt = base - th + k * th * 0.2f, bot = tt + th * 0.4f, half = half0 * (0.5f + 0.25f * k);
                pines.moveTo(x, tt);
                pines.lineTo(x + half, bot);
                pines.lineTo(x - half, bot);
                pines.close();
                if (snowy && i >= 3) {
                    // Snow on the tip, and on the branch ends of each lower tier, below the one above.
                    float a = k == 0 ? tt : tt + th * 0.2f, b = k == 0 ? tt + th * 0.12f : a + th * 0.05f;
                    float ha = half * (a - tt) / (th * 0.4f), hb = half * (b - tt) / (th * 0.4f);
                    if (k == 0) {
                        snow.moveTo(x, a);
                        snow.lineTo(x + hb, b);
                        snow.lineTo(x - hb, b);
                        snow.close();
                    } else {
                        for (int sd = -1; sd <= 1; sd += 2) {
                            snow.moveTo(x + sd * ha * 0.45f, a);
                            snow.lineTo(x + sd * ha, a);
                            snow.lineTo(x + sd * hb, b);
                            snow.lineTo(x + sd * hb * 0.75f, b);
                            snow.close();
                        }
                    }
                }
            }
            pines.addRect(x - th * 0.025f, base - th * 0.2f, x + th * 0.025f, base, Path.Direction.CW);
        }
        if (spacing < 1 && i >= 3) { // a dense wood: the undergrowth joins the trunks into one dark floor
            float top = h * maxH * 0.15f, foot = h * maxH * 0.05f + 1;
            pines.moveTo(0, y[0] + foot);
            for (int k = 0; k < y.length; k++) pines.lineTo(k * 4, y[k] - top);
            for (int k = y.length - 1; k >= 0; k--) pines.lineTo(k * 4, y[k] + foot);
            pines.close();
        }
        p.setColor(land(mix(PINE[s], LAND[s][i], 0.15f), i));
        c.drawPath(pines, p);
        if (snowy && i >= 3) {
            p.setColor(alpha(land(0xFFEAE2DC, i), 0.8f));
            c.drawPath(snow, p);
        }
    }

    // ---------------------------------------------------------------- landscapes

    /** One band of land, far (depth 0) to near (4): the ridge filled to the bottom, shaded and hazed. */
    private float[] band(Canvas c, int w, int h, int depth, float base, float amp, boolean peaks, Random rr) {
        float[] y = ridge(w, h, base, amp, peaks, rr);
        Path path = new Path();
        path.moveTo(0, h);
        float top = h;
        for (int k = 0; k < y.length; k++) { path.lineTo(k * 4, y[k]); top = Math.min(top, y[k]); }
        path.lineTo(w, h);
        path.close();
        fillLand(c, path, land(LAND[ground][depth], depth), top, h * (base + 0.08f));
        lastBand = path;
        return y;
    }

    private void fillLand(Canvas c, Path path, int col, float top, float bottom) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        p.setShader(new LinearGradient(0, top, 0, bottom, col, mix(col, Color.BLACK, 0.18f), Shader.TileMode.CLAMP));
        c.drawPath(path, p);
    }

    /** Mist settling at the foot of a band, where the next one will stand. */
    private void mist(Canvas c, int w, int h, float base, float amp) {
        float a = kind == FOG ? 0.6f : heavy ? 0.35f : 0.2f;
        float y0 = h * (base - amp * 0.6f), y1 = h * (base + 0.02f), y2 = y1 + h * 0.06f;
        Paint p = new Paint(Paint.DITHER_FLAG);
        p.setShader(new LinearGradient(0, y0, 0, y2, new int[]{alpha(sky[2], 0), alpha(sky[2], a), alpha(sky[2], 0)},
                new float[]{0, (y1 - y0) / (y2 - y0), 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, y0, w, y2, p);
    }

    /** Ranges of peaks behind wooded hills. */
    private void mountains(Canvas c, int w, int h, Random rr, Random tr) {
        for (int i = 0; i < 5; i++) {
            float[] y = band(c, w, h, i, BASE[i], AMP[i], i < 2, rr);
            if (i < 2) caps(c, lastBand, w, h, i, BASE[i], AMP[i]);
            if (i >= 2) trees(c, y, w, h, i, tr, 1f, 1f, 0.3f);
            if (i < 4) mist(c, w, h, BASE[i], AMP[i]);
        }
    }

    /** Peaks over a still lake that mirrors them (frozen in winter), a wooded shore in front. */
    private void lake(Canvas c, Bitmap bm, int w, int h, Random rr, Random tr) {
        for (int i = 0; i < 2; i++) {
            band(c, w, h, i, BASE[i], AMP[i], true, rr);
            caps(c, lastBand, w, h, i, BASE[i], AMP[i]);
            mist(c, w, h, BASE[i], AMP[i]);
        }
        float[] y = band(c, w, h, 2, 0.63f, 0.04f, false, rr);
        trees(c, y, w, h, 2, tr, 1f, 0.8f, 0.3f);

        float water = h * 0.665f;
        int rh = (int) Math.ceil(h - water);
        Bitmap above = Bitmap.createBitmap(bm, 0, (int) water - rh, w, rh);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        c.save();
        c.translate(0, 2 * water); // mirror about the waterline
        c.scale(1, -1);
        c.drawBitmap(above, 0, water - rh, p);
        c.restore();
        above.recycle();
        // Water darkens and takes the sky's colour with depth; ice is pale and dull.
        p.setShader(new LinearGradient(0, water, 0, h,
                new int[]{alpha(sky[2], snowy ? 0.6f : 0.2f), alpha(mix(sky[0], Color.BLACK, 0.3f), snowy ? 0.55f : 0.5f)},
                null, Shader.TileMode.CLAMP));
        c.drawRect(0, water, w, h, p);
        p.setShader(null);
        Random r = new Random(seed + 11);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(Math.max(1, h / 700f));
        int streak = snowy ? lit(0xFFEDE5DE) : mix(sky[2], Color.WHITE, 0.25f);
        for (int k = 0; k < 160; k++) { // ripples, or wind-blown snow on the ice
            float yy = water + 3 + (h - water) * r.nextFloat() * r.nextFloat(), x = r.nextFloat() * w;
            float len = w * (0.01f + 0.05f * r.nextFloat()) * (1 + 2 * (yy - water) / (h - water));
            p.setColor(alpha(streak, 0.08f + 0.17f * r.nextFloat()));
            c.drawLine(x, yy, x + len, yy, p);
        }
        y = band(c, w, h, 4, 0.92f, 0.035f, false, rr);
        trees(c, y, w, h, 4, tr, 1f, 1.2f, 0.3f);
    }

    /** The sea to the horizon with a path of light under the sun or moon, a wooded headland, dunes. */
    private void coast(Canvas c, int w, int h, Random rr, Random tr, float sunX, float low) {
        float sea = h * 0.60f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        int near = mix(scale(sky[0], 0.55f), lit(0xFF2E3A42), 0.5f);
        p.setShader(new LinearGradient(0, sea, 0, h, mix(sky[2], sky[1], 0.35f), near, Shader.TileMode.CLAMP));
        c.drawRect(0, sea, w, h, p);
        p.setShader(null);
        Random r = new Random(seed + 13);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(Math.max(1, h / 600f));
        for (int k = 0; k < 220; k++) { // swell
            float d = r.nextFloat(), yy = sea + 2 + (h - sea) * d * d, x = r.nextFloat() * w;
            p.setColor(alpha(mix(sky[2], Color.WHITE, 0.2f), 0.06f + 0.1f * r.nextFloat()));
            c.drawLine(x, yy, x + w * (0.01f + 0.04f * d + 0.02f * r.nextFloat()), yy, p);
        }
        boolean sun = elev > -4 && !heavy && kind != FOG, moon = elev < -3 && !heavy && kind != FOG;
        if (sun || moon) {
            float cx = sun ? sunX : w * 0.78f;
            int glint = sun ? mix(0xFFFBEBD0, 0xFFF2B070, low) : 0xFFEBD3A8;
            float bright = sun ? 0.75f : 0.45f * clamp((float) (-elev - 3) / 4, 0, 1);
            for (int k = 0; k < 260; k++) { // the path of light, widening towards the shore
                float d = r.nextFloat(), yy = sea + 2 + (h - sea) * d * d * 0.9f;
                float spread = w * (0.008f + 0.07f * d), x = cx + (float) r.nextGaussian() * spread;
                p.setColor(alpha(glint, bright * (0.35f + 0.65f * r.nextFloat()) * (1 - d * 0.6f)));
                c.drawLine(x, yy, x + w * (0.004f + 0.012f * d), yy, p);
            }
        }
        // Haze on the horizon.
        p.setShader(new LinearGradient(0, sea - h * 0.03f, 0, sea + h * 0.03f,
                new int[]{alpha(sky[2], 0), alpha(sky[2], 0.5f), alpha(sky[2], 0)}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, sea - h * 0.03f, w, sea + h * 0.03f, p);
        p.setShader(null);

        // A headland standing in the sea away from the sun, so it never hides the path of light:
        // a rock face dropping to the water, a wooded top.
        float lightX = sun ? sunX : w * 0.78f;
        c.save();
        if (lightX > w * 0.5f) c.scale(-1, 1, w * 0.5f, 0); // drawn on the right, mirrored to the left
        float[] y = new float[w / 4 + 2];
        double ph = rr.nextDouble() * 9;
        float foot = w * 0.64f, top = w * 0.72f;
        float wl0 = sea + h * 0.035f, wl1 = sea + h * 0.07f; // its waterline, nearer to the right
        Path cliff = new Path(), face = new Path();
        cliff.moveTo(foot, wl0);
        cliff.cubicTo(w * 0.67f, sea - h * 0.02f, w * 0.69f, h * 0.49f, top, h * 0.477f);
        face.moveTo(foot, wl0);
        face.cubicTo(w * 0.67f, sea - h * 0.02f, w * 0.69f, h * 0.49f, top, h * 0.477f);
        for (int k = 0; k < y.length; k++) {
            float x = k * 4;
            if (x < top) { y[k] = h; continue; }
            y[k] = h * (0.47f - 0.012f * (float) Math.sin(x * 0.006 + ph) - 0.025f * (x - top) / (w - top));
            cliff.lineTo(x, y[k]);
        }
        cliff.lineTo(w, y[y.length - 1]);
        cliff.lineTo(w, wl1);
        cliff.lineTo(foot, wl0);
        cliff.close();
        fillLand(c, cliff, land(LAND[ground][2], 2), h * 0.44f, wl1);
        // The bare rock of the face, catching less light than the grass above it.
        face.lineTo(top + w * 0.05f, h * 0.5f);
        face.cubicTo(top + w * 0.03f, sea, top, wl0 + h * 0.01f, foot + w * 0.06f, wl0 + (wl1 - wl0) * 0.2f);
        face.close();
        p.setShader(null);
        p.setColor(alpha(land(mix(0xFF5A5250, LAND[ground][2], 0.25f), 2), 0.85f));
        c.drawPath(face, p);
        // Surf along its foot.
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.5f, h / 400f));
        p.setColor(alpha(mix(sky[2], Color.WHITE, 0.45f), 0.35f));
        c.drawLine(foot - w * 0.01f, wl0, w, wl1, p);
        p.setStyle(Paint.Style.FILL);
        trees(c, y, w, h, 3, tr, 1.1f, 1f, 0.3f);
        c.restore();
        y = band(c, w, h, 4, 0.9f, 0.03f, false, rr);
        trees(c, y, w, h, 4, tr, 0.8f, 4f, 0.25f);
    }

    /** Rolling farmland, furrowed (or snowed over), with lone trees. */
    private void fields(Canvas c, int w, int h, Random rr, Random tr) {
        float[] y = band(c, w, h, 1, 0.56f, 0.05f, false, rr);
        trees(c, y, w, h, 2, tr, 0.8f, 1.5f, 0.5f);
        mist(c, w, h, 0.56f, 0.05f);
        float[][] bands = {{2, 0.64f, 0.035f}, {3, 0.73f, 0.035f}, {4, 0.87f, 0.03f}};
        for (int b = 0; b < bands.length; b++) {
            int depth = (int) bands[b][0];
            y = band(c, w, h, depth, bands[b][1], bands[b][2], false, rr);
            furrows(c, lastBand, w, h, depth, b % 2 == 0 ? 1 : -1, bands[b][1]);
            trees(c, y, w, h, depth, tr, 1.1f, 7f, 0.75f);
            if (b < bands.length - 1) mist(c, w, h, bands[b][1], bands[b][2]);
        }
    }

    private void furrows(Canvas c, Path field, int w, int h, int depth, int dir, float base) {
        // Rows running away from us, narrowing towards a point beyond the field.
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(alpha(land(mix(LAND[ground][depth], Color.WHITE, 0.35f), depth), snowy ? 0.1f : 0.16f));
        c.save();
        c.clipPath(field);
        float vx = w * (0.5f + dir * 0.45f), vy = h * (base - 0.12f), step = w * 0.07f;
        Path rows = new Path();
        for (float x = -w * 1.5f; x < w * 2.5f; x += step) {
            rows.moveTo(vx, vy);
            rows.lineTo(x, h);
            rows.lineTo(x + step * 0.45f, h);
            rows.close();
        }
        c.drawPath(rows, p);
        c.restore();
    }

    /** Deep forest: far peaks, then ever taller pines closing in. */
    private void forest(Canvas c, int w, int h, Random rr, Random tr) {
        band(c, w, h, 0, 0.5f, 0.13f, true, rr);
        caps(c, lastBand, w, h, 0, 0.5f, 0.13f);
        mist(c, w, h, 0.5f, 0.13f);
        float[] y = band(c, w, h, 2, 0.6f, 0.04f, false, rr);
        trees(c, y, w, h, 2, tr, 1.3f, 0.6f, 0.2f);
        mist(c, w, h, 0.6f, 0.04f);
        y = band(c, w, h, 3, 0.7f, 0.04f, false, rr);
        trees(c, y, w, h, 3, tr, 1.6f, 0.7f, 0.2f);
        mist(c, w, h, 0.7f, 0.04f);
        y = band(c, w, h, 4, 0.88f, 0.03f, false, rr);
        trees(c, y, w, h, 4, tr, 1.7f, 0.55f, 0.15f);
    }

    /** Clouds: a few soft banks on a fair day, a low ceiling when it's grey, raining or snowing. */
    private void clouds(Canvas c, int w, int h, float low, Random r) {
        int base = kind == STORM ? 0xFF7A716C : heavy ? 0xFFA79E96 : 0xFFF1E6D8;
        float[] lift = {Math.min(1, light[0] + 0.12f), Math.min(1, light[1] + 0.12f), Math.min(1, light[2] + 0.12f)};
        int col = mix(mul(base, lift), sky[2], low * 0.35f);
        col = mix(col, 0xFF4E4039, glow * 0.6f); // grey nights: cloud lit from below by the town
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        if (heavy || kind == FOG) {
            p.setShader(new LinearGradient(0, 0, 0, h * 0.5f, new int[]{alpha(col, 0.95f), alpha(col, 0.6f), 0},
                    new float[]{0, 0.6f, 1}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h * 0.5f, p);
            p.setShader(null);
        }
        p.setMaskFilter(new BlurMaskFilter(w * 0.008f, BlurMaskFilter.Blur.NORMAL));
        int groups = heavy ? 9 : 5;
        for (int g = 0; g < groups; g++) {
            float gx = r.nextFloat() * w * 1.1f - w * 0.05f, gy = h * (0.06f + r.nextFloat() * 0.3f);
            float gw = w * (0.10f + r.nextFloat() * 0.16f);
            p.setColor(alpha(heavy ? scale(col, 0.85f + r.nextFloat() * 0.15f) : col, 0.55f + r.nextFloat() * 0.3f));
            // Rounded puffs on top, the bank's flat base along the bottom.
            int puffs = 10 + r.nextInt(7);
            for (int k = 0; k < puffs; k++) {
                float u = r.nextFloat() - 0.5f;
                float rx = gw * (0.08f + r.nextFloat() * 0.14f) * (1 - Math.abs(u)), ry = rx * (0.55f + r.nextFloat() * 0.3f);
                float ex = gx + u * gw, ey = gy - ry * 0.5f + r.nextFloat() * gw * 0.02f;
                c.drawOval(ex - rx, ey - ry, ex + rx, gy + gw * 0.012f, p);
            }
        }
    }

    /** The moon in its current phase, with a faint glow. */
    private void moon(Canvas c, float x, float y, float rad, float a) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        p.setShader(new RadialGradient(x, y, rad * 7, alpha(0xFFF0DDBA, 0.16f * a), 0, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, rad * 7, p);
        p.setShader(null);
        p.setColor(alpha(0xFFEBD3A8, 0.12f * a));
        c.drawCircle(x, y, rad, p);
        // Lit part: half the disc plus or minus half an ellipse whose width follows the phase.
        boolean waxing = moonPhase < 0.5;
        float k = (float) Math.cos(2 * Math.PI * moonPhase) * rad; // terminator half-width
        Path lit = new Path();
        lit.addArc(x - rad, y - rad, x + rad, y + rad, -90, waxing ? 180 : -180);
        lit.arcTo(x - Math.abs(k), y - rad, x + Math.abs(k), y + rad, 90, (waxing == (k > 0)) ? -180 : 180, false);
        lit.close();
        p.setColor(alpha(0xFFEBD3A8, a));
        c.drawPath(lit, p);
    }

    // ---------------------------------------------------------------- colour

    private int land(int c, int layer) {
        return mix(lit(c), sky[2], haze[layer]);
    }

    private int lit(int c) {
        return mul(c, light);
    }

    private static float stop(double e) {
        if (e <= SKY_AT[0]) return 0;
        for (int i = 1; i < SKY_AT.length; i++) {
            if (e <= SKY_AT[i]) return (float) (i - 1 + (e - SKY_AT[i - 1]) / (SKY_AT[i] - SKY_AT[i - 1]));
        }
        return SKY_AT.length - 1;
    }

    static int mix(int a, int b, float t) {
        return Color.argb(Math.round(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t),
                Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    private static int mul(int c, float[] m) {
        return Color.argb(Color.alpha(c), Math.min(255, Math.round(Color.red(c) * m[0])),
                Math.min(255, Math.round(Color.green(c) * m[1])), Math.min(255, Math.round(Color.blue(c) * m[2])));
    }

    private static int scale(int c, float f) {
        return mul(c, new float[]{f, f, f});
    }

    /** Towards a warm grey of the same brightness: what clouds do to the light. */
    private static int dull(int c, float t) {
        float l = 0.3f * Color.red(c) + 0.59f * Color.green(c) + 0.11f * Color.blue(c);
        int g = Color.rgb(Math.min(255, Math.round(l * 1.03f)), Math.round(l * 0.98f), Math.round(l * 0.93f));
        return mix(c, g, t);
    }

    static int alpha(int c, float a) {
        return Color.argb(Math.round(a * 255), Color.red(c), Color.green(c), Color.blue(c));
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
