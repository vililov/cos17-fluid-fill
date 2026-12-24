package dev.hexov.cos17fluidfill;

import android.animation.Animator;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewAnimationUtils;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class FluidFillModule implements IXposedHookLoadPackage {

    private static final String TARGET_PACKAGE = "com.android.systemui";

    private static final String CLONE_PREDRAW_CLASS =
            "com.oplus.systemui.statusbar.notification.customcard.popupmenu"
                    + ".OplusCustomRowCloner$animateClip$$inlined$doOnPreDraw$1";
    private static final String CLONER_CLASS =
            "com.oplus.systemui.statusbar.notification.customcard.popupmenu"
                    + ".OplusCustomRowCloner";
    private static final String CLONE_VIEW_CLASS =
            "com.oplus.systemui.statusbar.notification.customcard.popupmenu"
                    + ".OplusCustomViewRoundClipView";
    private static final String CLONE_VIEW_FIELD = "$clonedView$inlined";

    private static final long DURATION_MS = 400L;

    private static ClassLoader sLoader;
    private static Interpolator sInterpolator;
    private static boolean sRevealDone;
    private static boolean sCollapseDone;
    private static boolean sSeizeDone;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!TARGET_PACKAGE.equals(lpparam.packageName)) {
            return;
        }
        sLoader = lpparam.classLoader;
        retryInstall(lpparam, 0);
    }

    private static void retryInstall(XC_LoadPackage.LoadPackageParam lpparam, int attempt) {
        Throwable failed = null;
        if (!sRevealDone) {
            try {
                installRevealHook(lpparam);
                sRevealDone = true;
            } catch (Throwable t) {
                failed = t;
            }
        }
        if (!sCollapseDone) {
            try {
                installCollapseHook(lpparam);
                sCollapseDone = true;
            } catch (Throwable t) {
                failed = t;
            }
        }
        if (!sSeizeDone) {
            try {
                CapsuleSeizeTweak.install(lpparam);
                sSeizeDone = true;
            } catch (Throwable t) {
                failed = t;
            }
        }
        if (failed == null) {
            XposedBridge.log("[FluidFill] hooks installed on attempt " + attempt);
            return;
        }
        if (attempt >= 40) {
            XposedBridge.log("[FluidFill] giving up: " + failed);
            return;
        }
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                () -> retryInstall(lpparam, attempt + 1), 500L);
    }

    private static void installRevealHook(XC_LoadPackage.LoadPackageParam lpparam) {
        Class<?> preDraw = XposedHelpers.findClass(CLONE_PREDRAW_CLASS, lpparam.classLoader);
        XposedHelpers.findAndHookMethod(preDraw, "run", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    View clone = (View) XposedHelpers.getObjectField(
                            param.thisObject, CLONE_VIEW_FIELD);
                    reveal(clone, 0f, 1f);
                } catch (Throwable t) {
                    XposedBridge.log("[FluidFill] reveal: " + t);
                }
            }
        });
    }

    private static void installCollapseHook(XC_LoadPackage.LoadPackageParam lpparam) {
        Class<?> cloner = XposedHelpers.findClass(CLONER_CLASS, lpparam.classLoader);
        XposedHelpers.findAndHookMethod(cloner, "animateTo", View.class, View.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            View clone = (View) param.args[0];
                            if (clone != null && CLONE_VIEW_CLASS.equals(
                                    clone.getClass().getName())) {
                                reveal(clone, 1f, 0f);
                            }
                        } catch (Throwable t) {
                            XposedBridge.log("[FluidFill] collapse: " + t);
                        }
                    }
                });
    }

    private static void reveal(View view, float from, float to) {
        if (view == null || !view.isAttachedToWindow()) {
            return;
        }
        int w = view.getWidth();
        int h = view.getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        float maxRadius = (float) Math.hypot(w / 2f, h / 2f);
        Animator animator = ViewAnimationUtils.createCircularReveal(
                view, w / 2, h / 2, maxRadius * from, maxRadius * to);
        animator.setDuration(DURATION_MS);
        animator.setInterpolator(interpolator());
        animateScale(view, to >= 1f, animator);
        animator.start();
    }

    /** Stretch wobble while the fill completes, slight squeeze while it drains. */
    private static void animateScale(View view, boolean filling, Animator animator) {
        if (filling) {
            ValueAnimator stretch = ValueAnimator.ofFloat(0f, 1f);
            stretch.setDuration(DURATION_MS);
            stretch.setInterpolator(new OvershootInterpolator(1.5f));
            stretch.addUpdateListener(a -> {
                float t = Math.min(1f, (float) a.getAnimatedValue());
                float wobble = (float) Math.sin(Math.PI * t);
                view.setScaleY(1f + 0.02f * wobble);
                view.setScaleX(1f - 0.008f * wobble);
            });
            stretch.start();
            return;
        }
        view.animate().scaleX(0.985f).scaleY(0.985f).setDuration(DURATION_MS)
                .withEndAction(() -> view.animate().scaleX(1f).scaleY(1f)
                        .setDuration(150L).start())
                .start();
    }

    private static Interpolator interpolator() {
        if (sInterpolator != null) {
            return sInterpolator;
        }
        try {
            Class<?> clazz = Class.forName(
                    "com.coui.appcompat.animation.COUIInEaseInterpolator", false, sLoader);
            sInterpolator = (Interpolator) clazz.getDeclaredConstructor().newInstance();
        } catch (Throwable t) {
            sInterpolator = new DecelerateInterpolator(1.6f);
        }
        return sInterpolator;
    }
}
