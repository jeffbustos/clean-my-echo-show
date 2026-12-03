package dev.spaceblack.sysui;

import android.animation.ValueAnimator;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.AssetFileDescriptor;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Region;
import android.graphics.drawable.Drawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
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
 *  - In apps, SystemUI's own bar background in the bottom 72 px, so each app's bar colour shows; nothing over Space Black.
 *  - Button position: icons centred at y 444 everywhere (owner, 2026-11-29), centred under Space Black's panels, which
 *    end at y 408, and in the middle of the 72 px apps give up. The bar window is 82 px (y 398 to 480, framework overlay).
 *  - Only the buttons take touches, so apps keep the top 22 px and Space Black's side buttons work beside the bar.
 *  - Hidden on Space Black's clock and overlays at Space Black's request (NAV_STATE "bar"): the row fades out and takes
 *    no touches, while Android still counts the bar as shown, so edge swipes over Space Black bring nothing up.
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
    // Declared by Space Black with signature protection: only apps signed like Space Black can send ACTION_STATE, so no
    // other app can hide the bar. Install a Space Black that declares it before this SystemUI.
    private static final String STATE_PERMISSION = "dev.spaceblack.permission.NAV_STATE";

    // Space Black's design units are screen pixels on the 960 x 480 Echo Show 5.
    private static final int APP_BAND = 72;          // px apps give up (navigation_bar_height 59dp)
    private static final int SB_CENTRE_FROM_TOP = 46; // icons centred at y 444 in a window that starts at y 398
    private static final int APP_CENTRE_FROM_TOP = 46; // the same in apps, so the bar never jumps
    private static final int BUTTON = 56;
    private static final int RADIUS = 16;
    private static final int HIGHLIGHT = 0x1AFFFFFF;
    private static final float PRESSED_ALPHA = 0.72f;
    private static final long T_PRESS = 80;
    private static final long T_CONTEXT = 200;
    private static final long T_BAR_IN = 220, T_BAR_OUT = 180;   // Space Black's page fade in and out
    private static final int RISE = 60;                           // px the row rises as it fades in

    // Space Black's state outlives any one bar view (SystemUI recreates the bar on configuration changes).
    static volatile boolean front = false;
    static volatile int active = -1;   // 0 Back, 1 Home, 2 Multitask
    static volatile boolean sound = true;
    static volatile boolean sbBar = true;   // Space Black wants the bar on its current screen (extra "bar")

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
    private float barAmount = 1f;   // 0 when Space Black has hidden the bar (faded out, no touches), 1 shown
    private ValueAnimator barAnim;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            try {
                active = i.getIntExtra("active", active);
                sound = i.getBooleanExtra("sound", sound);
                boolean wasFront = front;
                front = i.getBooleanExtra("front", front);
                sbBar = i.getBooleanExtra("bar", sbBar);
                applyContext(true, wasFront == front);   // switching to or from an app: the bar shows at once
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
        barAmount = (!front || sbBar) ? 1f : 0f;
        Drawable nativeBackground = bar.getBackground();
        bar.setBackground(background);
        background.wrap(nativeBackground);
        bar.getViewTreeObserver().addOnGlobalLayoutListener(layoutListener);
        installTouchRegion();
        loadTick();
        ctx.registerReceiver(receiver, new IntentFilter(ACTION_STATE), STATE_PERMISSION, null);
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
        if (barAnim != null) barAnim.cancel();
        if (bar.getBackground() == background) bar.setBackground(background.original);
        for (View button : styled.keySet()) {
            try {
                View.OnTouchListener listener = touchListener(button);
                if (listener instanceof Press) {
                    Press press = (Press) listener;
                    if (press.owner() == this) button.setOnTouchListener(press.inner);
                }
            } catch (ReflectiveOperationException ignored) { }
        }
        styled.clear();
        row = null;
        frameButtons.clear();
        if (pool != null) pool.release();
    }

    // ------------------------------------------------------------------ context: Space Black or an app

    private void applyContext(boolean animate, boolean animateBar) {
        final float target = front ? 0f : 1f;
        if (contextAnim != null) contextAnim.cancel();
        if (appAmount == target || !animate || !bar.isShown()) { appAmount = target; refresh(); }
        else {
            contextAnim = ValueAnimator.ofFloat(appAmount, target).setDuration(T_CONTEXT);
            contextAnim.addUpdateListener(a -> { appAmount = (float) a.getAnimatedValue(); refresh(); });
            contextAnim.start();
        }
        applyBar(animateBar);
    }

    /** Space Black hides the bar on its clock and overlays by asking for it here rather than through Android, so Android
     *  always counts the bar as shown over Space Black and an edge swipe there brings nothing up. In apps Android hides
     *  and shows the bar itself (full-screen apps, swipe up to show it for a few seconds), so the row stays visible. */
    private void applyBar(boolean animate) {
        final float target = (!front || sbBar) ? 1f : 0f;
        if (barAnim != null) barAnim.cancel();
        if (barAmount == target) return;
        if (!animate || !bar.isShown()) { barAmount = target; refresh(); bar.requestLayout(); return; }
        barAnim = ValueAnimator.ofFloat(barAmount, target).setDuration(target > barAmount ? T_BAR_IN : T_BAR_OUT);
        barAnim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f));
        barAnim.addUpdateListener(a -> { barAmount = (float) a.getAnimatedValue(); refresh(); });
        barAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { bar.requestLayout(); }   // recompute the touch area
        });
        barAnim.start();
    }

    private View row;
    private final ArrayList<View> frameButtons = new ArrayList<>();

    private void refresh() {
        applyPosition();
        background.invalidateSelf();
        for (int i = 0; i < frameButtons.size(); i++) frameButtons.get(i).invalidate();
    }

    /** Moves SystemUI's button row so the icons' centre is at y 444, over Space Black and in apps. */
    private void applyPosition() {
        int h = bar.getHeight();
        if (row == null || h == 0) return;
        float sb = SB_CENTRE_FROM_TOP - h / 2f;
        float app = APP_CENTRE_FROM_TOP - h / 2f;
        float y = sb + (app - sb) * appAmount + (1f - barAmount) * RISE;
        if (row.getTranslationY() != y) row.setTranslationY(y);
        if (row.getAlpha() != barAmount) row.setAlpha(barAmount);
    }

    // ------------------------------------------------------------------ buttons: press effect, tick, highlight

    private void styleButtons() {
        row = findByClass(bar, "NavigationBarInflaterView");
        frameButtons.clear();
        collect(bar, frameButtons);
        for (View b : frameButtons) {
            boolean first = styled.put(b, Boolean.TRUE) == null;
            if (first) b.setBackground(new Highlight(indexOf(b)));   // replaces KeyButtonRipple
            hookPress(b);
        }
    }

    /** SystemUI sets its own touch listeners on Home and Multitask (NavigationBarFragment, through ButtonDispatcher),
     *  which would replace ours, so Space Black's press runs in front of whatever listener the button has. Checked on
     *  every layout, so a listener SystemUI sets later gets wrapped too. */
    private void hookPress(View b) {
        View.OnTouchListener cur;
        try { cur = touchListener(b); }
        catch (Throwable t) { return; }   // can't read it: never replace SystemUI's
        if (cur instanceof Press) return;
        b.setOnTouchListener(new Press(cur));
    }

    /** Space Black's press: fade to 72% and the tick. SystemUI's own click stays on, so the buttons sound like Space
     *  Black's (Android's click plus the tick). */
    private final class Press implements View.OnTouchListener {
        private final View.OnTouchListener inner;
        SbNav owner() { return SbNav.this; }
        Press(View.OnTouchListener inner) { this.inner = inner; }
        @Override public boolean onTouch(View v, MotionEvent e) {
            try {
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
            } catch (Throwable t) { Log.w(TAG, "press", t); }
            return inner != null && inner.onTouch(v, e);   // false lets KeyButtonView handle the key
        }
    }

    private static View.OnTouchListener touchListener(View b) throws ReflectiveOperationException {
        Field li = View.class.getDeclaredField("mListenerInfo");
        li.setAccessible(true);
        Object info = li.get(b);
        if (info == null) return null;
        Field tl = info.getClass().getDeclaredField("mOnTouchListener");
        tl.setAccessible(true);
        return (View.OnTouchListener) tl.get(info);
    }

    private int indexOf(View b) {
        for (int i = 0; i < 3; i++) if (ids[i] != 0 && b.getId() == ids[i]) return i;
        return -1;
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
            if (barAmount < 0.5f) { setTouchableInsets.invoke(info, 3); return; }   // hidden by Space Black: no touches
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

    /** In apps: SystemUI's own bar background, clipped to the 72 px apps give up, so each app's navigation bar colour
     *  shows the way it does on stock Android (the app draws it behind a transparent bar, or SystemUI draws its opaque
     *  black for apps that don't). Over Space Black: nothing, so Space Black's own background shows (owner, 2026-11-29;
     *  until then Space Black's brushed texture was drawn in every app). */
    private final class BarBackground extends Drawable implements Drawable.Callback {
        private Drawable original;
        private final Rect clip = new Rect();

        void wrap(Drawable d) {
            if (d == null || d == this) return;
            original = d;
            d.setCallback(this);
            d.setBounds(getBounds());
        }

        @Override protected void onBoundsChange(Rect b) { if (original != null) original.setBounds(b); }

        @Override public void draw(Canvas c) {
            if (appAmount <= 0f || original == null) return;
            Rect b = getBounds();
            clip.set(b.left, b.bottom - APP_BAND, b.right, b.bottom);
            int save = appAmount < 1f ? c.saveLayerAlpha(clip.left, clip.top, clip.right, clip.bottom, Math.round(255 * appAmount)) : c.save();
            c.clipRect(clip);
            original.draw(c);
            c.restoreToCount(save);
        }

        @Override public void invalidateDrawable(Drawable who) { invalidateSelf(); }
        @Override public void scheduleDrawable(Drawable who, Runnable what, long when) { scheduleSelf(what, when); }
        @Override public void unscheduleDrawable(Drawable who, Runnable what) { unscheduleSelf(what); }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
