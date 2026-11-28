package dev.spaceblack.sysui;

import android.animation.ValueAnimator;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.AssetFileDescriptor;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Region;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.WeakHashMap;

/**
 * Space Black styling for SystemUI's own navigation bar (DESIGN.md O-06). Called from two hooks added to
 * com.android.systemui.statusbar.phone.NavigationBarView (see ../patch.py): attach() at the end of onAttachedToWindow,
 * detach() at the start of onDetachedFromWindow. Everything else in SystemUI is unchanged: the buttons are still
 * SystemUI's KeyButtonViews, sending Back, Home and Recents exactly as before.
 *
 * What it adds:
 *  - Space Black's brushed texture behind the buttons in apps (bottom 60 px), nothing over Space Black itself.
 *  - Button position by context: centre y 426 over Space Black (its approved row), y 450 in apps (inside the 60 px
 *    apps give up). The bar window is 82 px (y 398 to 480, framework overlay).
 *  - Only the buttons take touches, so apps keep the top 22 px and Space Black's side buttons work beside the bar.
 *  - Space Black's press effect (alpha 0.72 for 80 ms) and tap tick instead of the ripple and system click.
 *  - Contextual highlight: the button for the screen Space Black is showing (Multitask on Recent Apps) gets
 *    Space Black's 56 px rounded highlight.
 *
 * Space Black reports its state with the dev.spaceblack.NAV_STATE broadcast. Every entry point catches Throwable:
 * a failure here leaves the stock bar working rather than crashing SystemUI.
 */
public final class SbNav {
    private static final String TAG = "SbNav";
    public static final String ACTION_STATE = "dev.spaceblack.NAV_STATE";
    public static final String ACTION_REQUEST = "dev.spaceblack.NAV_STATE_REQUEST";
    private static final String SB = "dev.spaceblack.launcher";

    // Space Black's design units are screen pixels on the 960 x 480 Echo Show 5.
    private static final int APP_BAND = 60;          // px apps give up (navigation_bar_height 49dp)
    private static final int SB_CENTRE_FROM_TOP = 28; // row 398..454 in a window that starts at y 398
    private static final int BUTTON = 56;
    private static final int RADIUS = 16;
    private static final int HIGHLIGHT = 0x1AFFFFFF;
    private static final float PRESSED_ALPHA = 0.72f;
    private static final long T_PRESS = 80;
    private static final long T_CONTEXT = 200;
    private static final int BG_TOP = 0xFF292A2E, BG_MID = 0xFF1C1D20, BG_BOTTOM = 0xFF101113;

    // Space Black's state outlives any one bar view (SystemUI recreates the bar on configuration changes).
    static volatile boolean front = false;
    static volatile int active = -1;   // 0 Back, 1 Home, 2 Multitask
    static volatile boolean sound = true;

    private static final WeakHashMap<View, SbNav> LIVE = new WeakHashMap<>();
    private final WeakHashMap<View, Boolean> styled = new WeakHashMap<>();

    public static void attach(View bar) {
        try {
            SbNav old = LIVE.remove(bar);
            if (old != null) old.release();
            LIVE.put(bar, new SbNav(bar));
        } catch (Throwable t) { Log.e(TAG, "attach", t); }
    }

    public static void detach(View bar) {
        try {
            SbNav s = LIVE.remove(bar);
            if (s != null) s.release();
        } catch (Throwable t) { Log.e(TAG, "detach", t); }
    }

    private final View bar;
    private final Context ctx;
    private final BarBackground background = new BarBackground();
    private final int[] ids = new int[3];
    private Object insetsListener;
    private Method setTouchableInsets;
    private Field touchableRegion;
    private SoundPool pool;
    private int tick;
    private boolean tickLoaded;
    private float appAmount;   // 0 over Space Black, 1 in apps
    private ValueAnimator contextAnim;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            try {
                front = i.getBooleanExtra("front", front);
                active = i.getIntExtra("active", active);
                sound = i.getBooleanExtra("sound", sound);
                applyContext(true);
            } catch (Throwable t) { Log.e(TAG, "state", t); }
        }
    };

    private final ViewTreeObserver.OnGlobalLayoutListener layoutListener = new ViewTreeObserver.OnGlobalLayoutListener() {
        @Override public void onGlobalLayout() {
            try { styleButtons(); applyPosition(); } catch (Throwable t) { Log.e(TAG, "layout", t); }
        }
    };

    private SbNav(View bar) throws Exception {
        this.bar = bar;
        this.ctx = bar.getContext();
        Resources r = ctx.getResources();
        String[] names = { "back", "home", "recent_apps" };
        for (int i = 0; i < 3; i++) ids[i] = r.getIdentifier(names[i], "id", ctx.getPackageName());

        appAmount = front ? 0f : 1f;
        bar.setBackground(background);
        bar.getViewTreeObserver().addOnGlobalLayoutListener(layoutListener);
        installTouchRegion();
        loadTick();
        ctx.registerReceiver(receiver, new IntentFilter(ACTION_STATE));
        ctx.sendBroadcast(new Intent(ACTION_REQUEST).setPackage(SB));   // Space Black answers with its current state
        styleButtons();
        applyPosition();
    }

    private void release() {
        try { ctx.unregisterReceiver(receiver); } catch (Throwable ignored) { }
        try { bar.getViewTreeObserver().removeOnGlobalLayoutListener(layoutListener); } catch (Throwable ignored) { }
        try {
            if (insetsListener != null) {
                Class<?> li = Class.forName("android.view.ViewTreeObserver$OnComputeInternalInsetsListener");
                ViewTreeObserver.class.getMethod("removeOnComputeInternalInsetsListener", li).invoke(bar.getViewTreeObserver(), insetsListener);
            }
        } catch (Throwable ignored) { }
        if (contextAnim != null) contextAnim.cancel();
        if (pool != null) pool.release();
    }

    // ------------------------------------------------------------------ context: Space Black or an app

    private void applyContext(boolean animate) {
        final float target = front ? 0f : 1f;
        if (contextAnim != null) contextAnim.cancel();
        if (!animate || !bar.isShown()) { appAmount = target; refresh(); return; }
        contextAnim = ValueAnimator.ofFloat(appAmount, target).setDuration(T_CONTEXT);
        contextAnim.addUpdateListener(a -> { appAmount = (float) a.getAnimatedValue(); refresh(); });
        contextAnim.start();
    }

    private void refresh() {
        applyPosition();
        background.invalidateSelf();
        for (View b : buttons()) b.invalidate();
    }

    /** Moves SystemUI's button row so the icons' centre is at y 426 over Space Black and y 450 in apps. */
    private void applyPosition() {
        View row = findByClass(bar, "NavigationBarInflaterView");
        int h = bar.getHeight();
        if (row == null || h == 0) return;
        float sb = SB_CENTRE_FROM_TOP - h / 2f;
        float app = (h - APP_BAND / 2f) - h / 2f;
        float y = sb + (app - sb) * appAmount;
        if (row.getTranslationY() != y) row.setTranslationY(y);
    }

    // ------------------------------------------------------------------ buttons: press effect, tick, highlight

    private void styleButtons() {
        for (View b : buttons()) {
            if (styled.put(b, Boolean.TRUE) != null) continue;
            b.setBackground(new Highlight(indexOf(b)));   // replaces KeyButtonRipple
            disableSystemClick(b);
            b.setOnTouchListener((v, e) -> {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        v.animate().alpha(PRESSED_ALPHA).setDuration(T_PRESS).start();
                        playTick();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.animate().alpha(1f).setDuration(T_PRESS).start();
                        break;
                }
                return false;   // KeyButtonView still handles the key
            });
        }
    }

    private int indexOf(View b) {
        for (int i = 0; i < 3; i++) if (ids[i] != 0 && b.getId() == ids[i]) return i;
        return -1;
    }

    private static void disableSystemClick(View b) {
        try {
            Field f = b.getClass().getDeclaredField("mPlaySounds");
            f.setAccessible(true);
            f.setBoolean(b, false);
        } catch (Throwable ignored) { }
    }

    private ArrayList<View> buttons() {
        ArrayList<View> out = new ArrayList<>();
        collect(bar, out);
        return out;
    }

    private static void collect(View v, ArrayList<View> out) {
        if (v.getClass().getName().endsWith(".KeyButtonView")) { out.add(v); return; }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static View findByClass(View v, String simpleName) {
        if (v.getClass().getSimpleName().equals(simpleName)) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) { View f = findByClass(g.getChildAt(i), simpleName); if (f != null) return f; }
        }
        return null;
    }

    // ------------------------------------------------------------------ touches: buttons only

    private void installTouchRegion() throws Exception {
        final Class<?> li = Class.forName("android.view.ViewTreeObserver$OnComputeInternalInsetsListener");
        Class<?> info = Class.forName("android.view.ViewTreeObserver$InternalInsetsInfo");
        setTouchableInsets = info.getMethod("setTouchableInsets", int.class);
        touchableRegion = info.getField("touchableRegion");
        insetsListener = Proxy.newProxyInstance(li.getClassLoader(), new Class<?>[] { li }, (proxy, m, args) -> {
            switch (m.getName()) {
                case "onComputeInternalInsets": computeTouchRegion(args[0]); return null;
                case "equals": return proxy == args[0];
                case "hashCode": return System.identityHashCode(proxy);
                case "toString": return "SbNavTouchRegion";
                default: return null;
            }
        });
        // Registered after NavigationBarView's own listener (the hook runs after it), so this one decides.
        ViewTreeObserver.class.getMethod("addOnComputeInternalInsetsListener", li).invoke(bar.getViewTreeObserver(), insetsListener);
    }

    private void computeTouchRegion(Object info) {
        try {
            Region region = (Region) touchableRegion.get(info);
            region.setEmpty();
            int[] loc = new int[2];
            for (View b : buttons()) {
                if (!b.isShown() || b.getAlpha() == 0f || b.getWidth() == 0) continue;
                b.getLocationInWindow(loc);
                int cy = loc[1] + b.getHeight() / 2;
                region.op(loc[0], cy - BUTTON / 2, loc[0] + b.getWidth(), cy + BUTTON / 2, Region.Op.UNION);
            }
            setTouchableInsets.invoke(info, 3);   // InternalInsetsInfo.TOUCHABLE_INSETS_REGION
        } catch (Throwable t) { Log.e(TAG, "touch region", t); }
    }

    // ------------------------------------------------------------------ tap tick (Space Black's res/raw/sb_tap)

    private void loadTick() {
        try {
            Context sb = ctx.createPackageContext(SB, 0);
            int id = sb.getResources().getIdentifier("sb_tap", "raw", SB);
            if (id == 0) return;
            AudioAttributes attrs = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
            pool = new SoundPool.Builder().setMaxStreams(3).setAudioAttributes(attrs).build();
            pool.setOnLoadCompleteListener((p, s, status) -> tickLoaded = status == 0);
            AssetFileDescriptor fd = sb.getResources().openRawResourceFd(id);
            tick = pool.load(fd, 1);
            fd.close();
        } catch (Throwable t) { Log.w(TAG, "tick", t); }
    }

    private void playTick() {
        try {
            if (!sound || pool == null || !tickLoaded) return;
            AudioManager am = ctx.getSystemService(AudioManager.class);
            if (am != null && am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return;
            pool.play(tick, 0.45f, 0.45f, 0, 0, 1f);
        } catch (Throwable t) { Log.w(TAG, "tick", t); }
    }

    // ------------------------------------------------------------------ drawables

    /** Space Black's 56 px rounded highlight behind the button for Space Black's current screen. */
    private final class Highlight extends Drawable {
        private final int index;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        Highlight(int index) { this.index = index; paint.setColor(HIGHLIGHT); }
        @Override public void draw(Canvas c) {
            if (index < 0 || index != active) return;
            float alpha = 1f - appAmount;
            if (alpha <= 0f) return;
            Rect b = getBounds();
            float cx = b.exactCenterX(), cy = b.exactCenterY();
            rect.set(cx - BUTTON / 2f, cy - BUTTON / 2f, cx + BUTTON / 2f, cy + BUTTON / 2f);
            paint.setAlpha(Math.round(0x1A * alpha));
            c.drawRoundRect(rect, RADIUS, RADIUS, paint);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Space Black's brushed texture (BackgroundView: 165 degree gradient, grain, vignette), bottom 60 px, apps only. */
    private final class BarBackground extends Drawable {
        private Bitmap texture;
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Rect src = new Rect(), dst = new Rect();

        @Override public void draw(Canvas c) {
            if (appAmount <= 0f) return;
            Bitmap t = texture();
            if (t == null) return;
            Rect b = getBounds();
            src.set(0, t.getHeight() - APP_BAND, t.getWidth(), t.getHeight());
            dst.set(b.left, b.bottom - APP_BAND, b.right, b.bottom);
            paint.setAlpha(Math.round(255 * appAmount));
            c.drawBitmap(t, src, dst, paint);
        }

        private Bitmap texture() {
            if (texture != null) return texture;
            try {
                DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
                int w = Math.max(dm.widthPixels, dm.heightPixels), h = Math.min(dm.widthPixels, dm.heightPixels);
                Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(bmp);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setShader(new LinearGradient(w * 0.37f, 0f, w * 0.63f, h, new int[] { BG_TOP, BG_MID, BG_BOTTOM }, new float[] { 0f, 0.55f, 1f }, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
                try {
                    Resources sb = ctx.createPackageContext(SB, 0).getResources();
                    int id = sb.getIdentifier("sb_grain", "drawable", SB);
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inScaled = false;
                    Bitmap grain = id != 0 ? BitmapFactory.decodeResource(sb, id, o) : null;
                    if (grain != null) { c.drawBitmap(Bitmap.createScaledBitmap(grain, w, h, true), 0, 0, null); }
                } catch (Throwable t) { Log.w(TAG, "grain", t); }
                p.setShader(new RadialGradient(w / 2f, h * 0.35f, w * 0.75f, new int[] { 0, 0, 0x61000000 }, new float[] { 0f, 0.55f, 1f }, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
                texture = bmp;
            } catch (Throwable t) { Log.e(TAG, "texture", t); }
            return texture;
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
