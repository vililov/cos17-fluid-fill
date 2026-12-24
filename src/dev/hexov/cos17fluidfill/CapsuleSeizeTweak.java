package dev.hexov.cos17fluidfill;

import android.view.animation.BaseInterpolator;
import android.view.animation.OvershootInterpolator;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Speeds up and livens the capsule seize (collapse) animation that runs when
 * the Fluid Cloud capsule is swiped sideways. The stock scene spends ~700 ms
 * on a flat ease, which feels slow and dull.
 */
final class CapsuleSeizeTweak {

    private static final String SEIZE_BUILDER =
            "com.oplus.systemui.plugins.seedling.animatorscenes.C0773m";
    private static final String CAPSULE_ANIM =
            "com.oplus.systemui.plugins.seedling.capsule.animation.F";
    private static final String DRIVER =
            "com.oplus.systemui.plugins.seedling.capsule.animation.N";
    private static final String SEGMENT =
            "com.oplus.systemui.plugins.seedling.capsule.animation.C0793b";
    private static final String PROPS =
            "com.oplus.systemui.plugins.seedling.capsule.animation.K";

    private static final ThreadLocal<Boolean> SEIZING = new ThreadLocal<>();
    private static final java.util.WeakHashMap<Object, Boolean> SEIZE_DRIVERS =
            new java.util.WeakHashMap<>();

    private CapsuleSeizeTweak() {
    }

    static void install(XC_LoadPackage.LoadPackageParam lp) {
        ClassLoader cl = lp.classLoader;
        Class<?> builder = XposedHelpers.findClass(SEIZE_BUILDER, cl);
        Class<?> ctx = XposedHelpers.findClass(
                "com.oplus.systemui.plugins.seedling.statemachine.event.b", cl);
        Class<?> evt = XposedHelpers.findClass(
                "com.oplus.systemui.plugins.seedling.statemachine.fluid.Q", cl);
        XposedHelpers.findAndHookMethod(builder, "c", ctx, evt, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                SEIZING.set(Boolean.TRUE);
            }

            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                SEIZING.remove();
            }
        });
        hookCapsuleAnim(XposedHelpers.findClass(CAPSULE_ANIM, cl));
        hookDriver(XposedHelpers.findClass(DRIVER, cl));
    }

    private static boolean seizing() {
        return Boolean.TRUE.equals(SEIZING.get());
    }

    private static void hookCapsuleAnim(Class<?> anim) {
        Class<?> container = XposedHelpers.findClass(
                "com.oplus.systemui.plugins.seedling.capsule.ui.view.CapsuleContainer",
                anim.getClassLoader());
        Class<?> capsule = XposedHelpers.findClass(
                "com.oplus.systemui.plugins.seedling.capsule.ui.view.CapsuleView",
                anim.getClassLoader());
        XposedHelpers.findAndHookMethod(anim, "<init>", container, capsule,
                android.view.View.class, int.class, boolean.class, int.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam p) {
                        if (!seizing()) {
                            return;
                        }
                        try {
                            replaceSegments(p.thisObject);
                        } catch (Throwable t) {
                            XposedBridge.log("[FluidFill] seize segments: " + t);
                        }
                    }
                });
    }

    private static void replaceSegments(Object anim) throws Exception {
        Class<?> segClass = anim.getClass().getDeclaredField("l").getType();
        java.lang.reflect.Constructor<?> ctor = segClass.getConstructor(
                BaseInterpolator.class, long.class, long.class);
        Object[] segments = {
                ctor.newInstance(new OvershootInterpolator(0.9f), 140L, 0L),
                ctor.newInstance(new OvershootInterpolator(0.6f), 140L, 0L),
                ctor.newInstance(new OvershootInterpolator(0.8f), 300L, 0L),
                ctor.newInstance(new OvershootInterpolator(0.5f), 300L, 0L),
        };
        String[] names = {"l", "m", "n", "o"};
        for (int i = 0; i < names.length; i++) {
            java.lang.reflect.Field field = anim.getClass().getDeclaredField(names[i]);
            field.setAccessible(true);
            field.set(anim, segments[i]);
        }
    }

    private static void hookDriver(Class<?> driver) {
        Class<?> props = XposedHelpers.findClass(PROPS, driver.getClassLoader());
        XposedHelpers.findAndHookMethod(driver, "<init>", android.view.View.class,
                long.class, props, boolean.class, int.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam p) {
                        if (seizing()) {
                            SEIZE_DRIVERS.put(p.thisObject, Boolean.TRUE);
                        }
                    }
                });
        Class<?> ctx = XposedHelpers.findClass(
                "com.oplus.systemui.plugins.seedling.engine.animatorengine.o",
                driver.getClassLoader());
        XposedHelpers.findAndHookMethod(driver, "g", ctx, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (SEIZE_DRIVERS.remove(p.thisObject) == null) {
                    return;
                }
                Object result = p.getResult();
                if (result instanceof android.animation.Animator) {
                    ((android.animation.Animator) result).setDuration(460L);
                }
            }
        });
    }
}
