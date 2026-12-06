package com.hbuli.metrobar;

import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;

/* JADX INFO: loaded from: classes.dex */
public class StatusBarHideHook implements IXposedHookLoadPackage {
    private static final String TAG = "StatusBarHide";
    private static final String TITLE_SHADE = "NotificationShade";
    private static final String TITLE_STATUS_BAR = "StatusBar";
    private static final int TOP_ZONE = 260;
    private static volatile WindowManager.LayoutParams sShadeParams;
    private static volatile View sShadeView;
    private static volatile WindowManager.LayoutParams sStatusBarParams;
    private static volatile View sStatusBarView;
    private static boolean EXP_LOCK_SHADE = false;
    private static volatile boolean sShadeExpanded = false;
    private static final Map<View, Boolean> HIDDEN = new WeakHashMap();
    private static boolean sTopGestureBlocked = false;

    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam loadPackageParam) {
        if (!"com.android.systemui".equals(loadPackageParam.packageName)) {
            return;
        }
        try {
            XposedBridge.hookAllMethods(Class.forName("android.view.ViewRootImpl"), "setView", new DrawHook());
            XposedBridge.log("StatusBarHide: ViewRootImpl.setView hooked");
        } catch (Throwable th) {
            XposedBridge.log("StatusBarHide: setView hook failed");
            XposedBridge.log(th);
        }
        try {
            XposedBridge.hookAllMethods(Class.forName("android.view.WindowManagerGlobal"), "updateViewLayout", new TouchHook());
            XposedBridge.log("StatusBarHide: updateViewLayout hook installed");
        } catch (Throwable th2) {
            XposedBridge.log("StatusBarHide: updateViewLayout hook failed");
            XposedBridge.log(th2);
        }
        blockTopEdgeGesture(loadPackageParam.classLoader);
        hookShadeInputReceiver(loadPackageParam.classLoader);
        blockPanelTopTouch(loadPackageParam.classLoader);
        probeShadeRootView(loadPackageParam.classLoader);
        probeExpandEntry(loadPackageParam.classLoader);
        hookShadeLayoutApplier(loadPackageParam.classLoader);
        probeStatusBarWindow(loadPackageParam.classLoader);
        hookStatusBarWindowView(loadPackageParam.classLoader);
        hookPanelTouchHandler(loadPackageParam.classLoader);
        hookPulseExpansion(loadPackageParam.classLoader);
        disableTopSwipeGesture(loadPackageParam.classLoader);
        watchShadeExpansion(loadPackageParam.classLoader);
    }

    private static void blockTopEdgeGesture(ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName("com.android.systemui.navigationbar.gestural.EdgeBackGestureHandler", false, classLoader);
            BlockTopGestureHook blockTopGestureHook = new BlockTopGestureHook();
            XposedBridge.log("StatusBarHide: edge gesture hooked, methods=" + (XposedBridge.hookAllMethods(cls, "onMotionEvent", blockTopGestureHook).size() + XposedBridge.hookAllMethods(cls, "onInputEvent", blockTopGestureHook).size()));
        } catch (Throwable th) {
            XposedBridge.log("StatusBarHide: edge gesture hook failed");
            XposedBridge.log(th);
        }
    }

    private static final class BlockTopGestureHook extends XC_MethodHook {
        private BlockTopGestureHook() {
        }

        protected void beforeHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
            try {
                Object obj = (methodHookParam.args == null || methodHookParam.args.length <= 0) ? null : methodHookParam.args[0];
                if (!(obj instanceof MotionEvent)) {
                    return;
                }
                MotionEvent motionEvent = (MotionEvent) obj;
                int actionMasked = motionEvent.getActionMasked();
                if (actionMasked == 0) {
                    boolean unused = StatusBarHideHook.sTopGestureBlocked = motionEvent.getY() < 260.0f && !StatusBarHideHook.sShadeExpanded;
                    if (StatusBarHideHook.sTopGestureBlocked) {
                        XposedBridge.log("StatusBarHide: top gesture dropped y=" + motionEvent.getY());
                    }
                }
                if (StatusBarHideHook.sTopGestureBlocked) {
                    methodHookParam.setResult((Object) null);
                    if (actionMasked == 1 || actionMasked == 3) {
                        boolean unused2 = StatusBarHideHook.sTopGestureBlocked = false;
                    }
                }
            } catch (Throwable th) {
                XposedBridge.log("StatusBarHide: top gesture hook error");
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void reapplyStatusBarTouch() {
        View view = sStatusBarView;
        WindowManager.LayoutParams layoutParams = sStatusBarParams;
        if (view == null || layoutParams == null || (layoutParams.flags & 16) != 0) {
            return;
        }
        layoutParams.flags |= 16;
        try {
            Class<?> cls = Class.forName("android.view.WindowManagerGlobal");
            Object objInvoke = cls.getMethod("getInstance", new Class[0]).invoke(null, new Object[0]);
            Method declaredMethod = cls.getDeclaredMethod("updateViewLayout", View.class, ViewGroup.LayoutParams.class);
            declaredMethod.setAccessible(true);
            declaredMethod.invoke(objInvoke, view, layoutParams);
            XposedBridge.log("StatusBarHide: status bar touch re-applied");
        } catch (Throwable th) {
        }
    }

    private static void hookShadeLayoutApplier(ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName("com.android.systemui.shade.NotificationShadeWindowControllerImpl", false, classLoader);
            XC_MethodHook xC_MethodHook = new XC_MethodHook() { // from class: com.hbuli.statusbarhide.StatusBarHideHook.1
                protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                    StatusBarHideHook.reapplyStatusBarTouch();
                }
            };
            XposedBridge.log("StatusBarHide: shade layout applier hooked=" + (XposedBridge.hookAllMethods(cls, "applyWindowLayoutParams", xC_MethodHook).size() + XposedBridge.hookAllMethods(cls, "batchApplyWindowLayoutParams", xC_MethodHook).size()));
        } catch (Throwable th) {
            XposedBridge.log("StatusBarHide: shade layout applier failed");
        }
    }

    private static void hookPulseExpansion(ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName("com.android.systemui.statusbar.PulseExpansionHandler", false, classLoader);
            XposedBridge.log("StatusBarHide: pulse expansion hooked=" + (XposedBridge.hookAllMethods(cls, "onTouchEvent", new DropTopTouchHook(false)).size() + 0 + XposedBridge.hookAllMethods(cls, "onInterceptTouchEvent", new DropTopTouchHook(false)).size() + XposedBridge.hookAllMethods(cls, "setExpandedHeight", new DropTopTouchHook(false)).size()));
        } catch (Throwable th) {
            XposedBridge.log("StatusBarHide: pulse expansion miss");
        }
    }

    private static void hookPanelTouchHandler(ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName("com.android.systemui.shade.NotificationPanelViewController$TouchHandler", false, classLoader);
            XposedBridge.log("StatusBarHide: touch handler hooked=" + (XposedBridge.hookAllMethods(cls, "onTouchEvent", new DropTopTouchHook(false)).size() + 0 + XposedBridge.hookAllMethods(cls, "onInterceptTouchEvent", new DropTopTouchHook(false)).size() + XposedBridge.hookAllMethods(cls, "onInterceptTouch", new DropTopTouchHook(false)).size()));
        } catch (Throwable th) {
            XposedBridge.log("StatusBarHide: touch handler miss");
        }
    }

    private static final class DropTopTouchHook extends XC_MethodHook {
        private final boolean probeOnly;

        DropTopTouchHook(boolean z) {
            this.probeOnly = z;
        }

        protected void beforeHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
            try {
                Object obj = (methodHookParam.args == null || methodHookParam.args.length <= 0) ? null : methodHookParam.args[0];
                if (!(obj instanceof MotionEvent)) {
                    return;
                }
                MotionEvent motionEvent = (MotionEvent) obj;
                int actionMasked = motionEvent.getActionMasked();
                if (actionMasked == 0) {
                    XposedBridge.log("StatusBarHide: SBW DOWN y=" + motionEvent.getY());
                    boolean unused = StatusBarHideHook.sTopGestureBlocked = !StatusBarHideHook.sShadeExpanded && motionEvent.getY() < 260.0f;
                }
                if (!this.probeOnly && StatusBarHideHook.sTopGestureBlocked) {
                    methodHookParam.setResult(Boolean.FALSE);
                    if (actionMasked == 1 || actionMasked == 3) {
                        boolean unused2 = StatusBarHideHook.sTopGestureBlocked = false;
                    }
                }
            } catch (Throwable th) {
                XposedBridge.log("StatusBarHide: sbw hook error");
            }
        }
    }

    private static void hookStatusBarWindowView(ClassLoader classLoader) {
        String[] strArr = {"com.android.systemui.statusbar.window.StatusBarWindowView", "com.android.systemui.statusbar.phone.StatusBarWindowView"};
        for (int i = 0; i < 2; i++) {
            String str = strArr[i];
            try {
                Class<?> cls = Class.forName(str, false, classLoader);
                XposedBridge.log("StatusBarHide: sbw hooked=" + (XposedBridge.hookAllMethods(cls, "dispatchTouchEvent", new DropTopTouchHook(false)).size() + 0 + XposedBridge.hookAllMethods(cls, "onInterceptTouchEvent", new DropTopTouchHook(false)).size() + XposedBridge.hookAllMethods(cls, "onTouchEvent", new DropTopTouchHook(false)).size()) + " " + str);
            } catch (Throwable th) {
                XposedBridge.log("StatusBarHide: sbw miss " + str);
            }
        }
    }

    private static void probeStatusBarWindow(ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName("com.android.systemui.statusbar.phone.StatusBarWindowView", false, classLoader);
            XC_MethodHook xC_MethodHook = new XC_MethodHook() { // from class: com.hbuli.statusbarhide.StatusBarHideHook.2
                protected void beforeHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                    try {
                        Object obj = (methodHookParam.args == null || methodHookParam.args.length <= 0) ? null : methodHookParam.args[0];
                        if (obj instanceof MotionEvent) {
                            MotionEvent motionEvent = (MotionEvent) obj;
                            if (motionEvent.getActionMasked() == 0) {
                                XposedBridge.log("StatusBarHide: STATUSBAR WINDOW got DOWN y=" + motionEvent.getY());
                            }
                        }
                    } catch (Throwable th) {
                    }
                }
            };
            XposedBridge.log("StatusBarHide: statusbar window probed=" + (XposedBridge.hookAllMethods(cls, "dispatchTouchEvent", xC_MethodHook).size() + XposedBridge.hookAllMethods(cls, "onInterceptTouchEvent", xC_MethodHook).size() + XposedBridge.hookAllMethods(cls, "onTouchEvent", xC_MethodHook).size()));
        } catch (Throwable th) {
            XposedBridge.log("StatusBarHide: statusbar window probe failed");
        }
    }

    private static void probeExpandEntry(ClassLoader classLoader) {
        int size;
        XC_MethodHook xC_MethodHook = new XC_MethodHook() { // from class: com.hbuli.statusbarhide.StatusBarHideHook.3
            protected void beforeHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                XposedBridge.log("StatusBarHide: ENTRY-STACK " + Log.getStackTraceString(new Throwable()).replace("\n", " | "));
            }
        };
        try {
            Class<?> cls = Class.forName("com.android.systemui.statusbar.CommandQueue", false, classLoader);
            size = XposedBridge.hookAllMethods(cls, "animateExpandNotificationsPanel", xC_MethodHook).size() + 0;
            try {
                size += XposedBridge.hookAllMethods(cls, "animateExpandSettingsPanel", xC_MethodHook).size();
                size += XposedBridge.hookAllMethods(cls, "animateExpandDisplay", xC_MethodHook).size();
            } catch (Throwable th) {
                XposedBridge.log("StatusBarHide: commandqueue probe failed");
            }
        } catch (Throwable th2) {
            size = 0;
        }
        try {
            size += XposedBridge.hookAllMethods(Class.forName("com.android.systemui.statusbar.StatusBarStateControllerImpl", false, classLoader), "setState", xC_MethodHook).size();
        } catch (Throwable th3) {
            XposedBridge.log("StatusBarHide: state probe failed");
        }
        try {
            Class<?> cls2 = Class.forName("com.android.systemui.shade.NotificationPanelViewController", false, classLoader);
            XposedBridge.hookAllMethods(cls2, "setExpandedFraction", xC_MethodHook);
            XposedBridge.hookAllMethods(cls2, "setExpandedHeight", xC_MethodHook);
        } catch (Throwable th4) {
            XposedBridge.log("StatusBarHide: panel height probe failed");
        }
        XposedBridge.log("StatusBarHide: entry probes=" + size);
    }

    private static void probeShadeRootView(ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName("com.android.systemui.shade.NotificationShadeWindowView", false, classLoader);
            XC_MethodHook xC_MethodHook = new XC_MethodHook() { // from class: com.hbuli.statusbarhide.StatusBarHideHook.4
                protected void beforeHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                    try {
                        Object obj = (methodHookParam.args == null || methodHookParam.args.length <= 0) ? null : methodHookParam.args[0];
                        if (obj instanceof MotionEvent) {
                            MotionEvent motionEvent = (MotionEvent) obj;
                            if (motionEvent.getActionMasked() == 0) {
                                XposedBridge.log("StatusBarHide: shade root got DOWN y=" + motionEvent.getY());
                            }
                        }
                    } catch (Throwable th) {
                    }
                }
            };
            XposedBridge.log("StatusBarHide: shade root probed=" + (XposedBridge.hookAllMethods(cls, "dispatchTouchEvent", xC_MethodHook).size() + XposedBridge.hookAllMethods(cls, "onInterceptTouchEvent", xC_MethodHook).size() + XposedBridge.hookAllMethods(cls, "onTouchEvent", xC_MethodHook).size()));
        } catch (Throwable th) {
            XposedBridge.log("StatusBarHide: shade root probe failed");
        }
    }

    private static void blockPanelTopTouch(ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName("com.android.systemui.shade.NotificationPanelView", false, classLoader);
            BlockTopGestureHook blockTopGestureHook = new BlockTopGestureHook();
            XposedBridge.log("StatusBarHide: panel touch hooked=" + (XposedBridge.hookAllMethods(cls, "onTouchEvent", blockTopGestureHook).size() + XposedBridge.hookAllMethods(cls, "onInterceptTouchEvent", blockTopGestureHook).size()));
        } catch (Throwable th) {
            XposedBridge.log("StatusBarHide: panel touch hook failed");
            XposedBridge.log(th);
        }
    }

    private static void hookShadeInputReceiver(ClassLoader classLoader) {
        BlockTopGestureHook blockTopGestureHook = new BlockTopGestureHook();
        int size = 0;
        for (int i = 1; i <= 15; i++) {
            try {
                size += XposedBridge.hookAllMethods(Class.forName("com.android.systemui.shade.NotificationShadeWindowViewController$" + i, false, classLoader), "onInputEvent", blockTopGestureHook).size();
            } catch (Throwable th) {
            }
        }
        XposedBridge.log("StatusBarHide: shade input receiver hooks=" + size);
    }

    private static void disableTopSwipeGesture(ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName("com.android.systemui.shade.NotificationShadeWindowViewController", false, classLoader);
            XC_MethodHook xC_MethodHook = new XC_MethodHook() { // from class: com.hbuli.statusbarhide.StatusBarHideHook.5
                protected void beforeHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                    methodHookParam.setResult(Boolean.FALSE);
                }
            };
            int i = 0;
            for (Method method : cls.getDeclaredMethods()) {
                if (method.getName().contains("didNotificationPanelInterceptEvent")) {
                    XposedBridge.hookMethod(method, xC_MethodHook);
                    i++;
                }
            }
            XposedBridge.log("StatusBarHide: external intercept disabled, methods=" + i);
        } catch (Throwable th) {
            XposedBridge.log("StatusBarHide: disable top swipe failed");
            XposedBridge.log(th);
        }
    }

    private static void watchShadeExpansion(ClassLoader classLoader) {
        try {
            Class<?> cls = Class.forName("com.android.systemui.shade.NotificationPanelViewController", false, classLoader);
            final Field declaredField = cls.getDeclaredField("mExpandedFraction");
            declaredField.setAccessible(true);
            XposedBridge.log("StatusBarHide: shade expansion watcher, methods=" + XposedBridge.hookAllMethods(cls, "setExpandedHeightInternal", new XC_MethodHook() { // from class: com.hbuli.statusbarhide.StatusBarHideHook.6
                protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                    try {
                        if (methodHookParam.thisObject != null) {
                            boolean z = ((Float) declaredField.get(methodHookParam.thisObject)).floatValue() > 0.02f;
                            if (z != StatusBarHideHook.sShadeExpanded && !StatusBarHideHook.EXP_LOCK_SHADE) {
                                StatusBarHideHook.applyShadeTouch(z);
                            }
                        }
                    } catch (Throwable th) {
                    }
                }
            }).size());
            XC_MethodHook xC_MethodHook = new XC_MethodHook() { // from class: com.hbuli.statusbarhide.StatusBarHideHook.7
                protected void beforeHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
                    XposedBridge.log("StatusBarHide: EXPAND-CALL " + Log.getStackTraceString(new Throwable()).replace("\n", " | "));
                }
            };
            int size = XposedBridge.hookAllMethods(cls, "expand", xC_MethodHook).size();
            Class<?> cls2 = Class.forName("com.android.systemui.statusbar.phone.CentralSurfacesImpl", false, classLoader);
            XposedBridge.log("StatusBarHide: expand call hooks=" + (size + XposedBridge.hookAllMethods(cls2, "animateExpandNotificationsPanel", xC_MethodHook).size() + XposedBridge.hookAllMethods(cls2, "animateExpandSettingsPanel", xC_MethodHook).size()));
        } catch (Throwable th) {
            XposedBridge.log("StatusBarHide: shade expansion watcher failed");
            XposedBridge.log(th);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void applyShadeTouch(boolean z) {
        sShadeExpanded = z;
        View view = sShadeView;
        WindowManager.LayoutParams layoutParams = sShadeParams;
        if (view == null || layoutParams == null) {
            return;
        }
        if (z) {
            layoutParams.flags &= -17;
        } else {
            layoutParams.flags |= 16;
        }
        try {
            Class<?> cls = Class.forName("android.view.WindowManagerGlobal");
            Object objInvoke = cls.getMethod("getInstance", new Class[0]).invoke(null, new Object[0]);
            Method declaredMethod = cls.getDeclaredMethod("updateViewLayout", View.class, ViewGroup.LayoutParams.class);
            declaredMethod.setAccessible(true);
            declaredMethod.invoke(objInvoke, view, layoutParams);
            XposedBridge.log("StatusBarHide: shade touchable=" + z);
        } catch (Throwable th) {
            XposedBridge.log("StatusBarHide: update shade layout failed");
        }
    }

    private static final class DrawHook extends XC_MethodHook {
        private DrawHook() {
        }

        protected void beforeHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
            try {
                WindowManager.LayoutParams layoutParamsFindAttrs = StatusBarHideHook.findAttrs(methodHookParam.args);
                if (layoutParamsFindAttrs != null) {
                    String strTitleOf = StatusBarHideHook.titleOf(layoutParamsFindAttrs);
                    boolean z = true;
                    if (StatusBarHideHook.TITLE_SHADE.equals(strTitleOf)) {
                        View viewFindView = StatusBarHideHook.findView(methodHookParam.args);
                        if (viewFindView != null) {
                            View unused = StatusBarHideHook.sShadeView = viewFindView;
                            WindowManager.LayoutParams unused2 = StatusBarHideHook.sShadeParams = layoutParamsFindAttrs;
                        }
                        if (StatusBarHideHook.sShadeExpanded) {
                            z = false;
                        }
                        StatusBarHideHook.setNotTouchable(layoutParamsFindAttrs, z);
                        return;
                    }
                    if (StatusBarHideHook.TITLE_STATUS_BAR.equals(strTitleOf) || "StatusBarBackground".equals(strTitleOf)) {
                        StatusBarHideHook.setNotTouchable(layoutParamsFindAttrs, true);
                    }
                }
            } catch (Throwable th) {
                XposedBridge.log("StatusBarHide: attrs hook error");
                XposedBridge.log(th);
            }
        }

        protected void afterHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
            try {
                View viewFindView = StatusBarHideHook.findView(methodHookParam.args);
                WindowManager.LayoutParams layoutParamsFindAttrs = StatusBarHideHook.findAttrs(methodHookParam.args);
                if (viewFindView != null && layoutParamsFindAttrs != null && StatusBarHideHook.isStatusBar(layoutParamsFindAttrs)) {
                    View unused = StatusBarHideHook.sStatusBarView = viewFindView;
                    WindowManager.LayoutParams unused2 = StatusBarHideHook.sStatusBarParams = layoutParamsFindAttrs;
                    StatusBarHideHook.hide(viewFindView);
                    XposedBridge.log("StatusBarHide: status bar window hidden");
                }
            } catch (Throwable th) {
                XposedBridge.log("StatusBarHide: draw hook error");
                XposedBridge.log(th);
            }
        }
    }

    private static final class TouchHook extends XC_MethodHook {
        private TouchHook() {
        }

        protected void beforeHookedMethod(XC_MethodHook.MethodHookParam methodHookParam) {
            try {
                WindowManager.LayoutParams layoutParamsFindAttrs = StatusBarHideHook.findAttrs(methodHookParam.args);
                if (layoutParamsFindAttrs != null) {
                    String strTitleOf = StatusBarHideHook.titleOf(layoutParamsFindAttrs);
                    boolean z = true;
                    if (StatusBarHideHook.TITLE_SHADE.equals(strTitleOf)) {
                        if (StatusBarHideHook.sShadeExpanded) {
                            z = false;
                        }
                        StatusBarHideHook.setNotTouchable(layoutParamsFindAttrs, z);
                    } else if (StatusBarHideHook.TITLE_STATUS_BAR.equals(strTitleOf) || "StatusBarBackground".equals(strTitleOf)) {
                        StatusBarHideHook.setNotTouchable(layoutParamsFindAttrs, true);
                    }
                }
            } catch (Throwable th) {
                XposedBridge.log("StatusBarHide: update hook error");
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void setNotTouchable(WindowManager.LayoutParams layoutParams, boolean z) {
        int i = layoutParams.flags;
        if (z) {
            layoutParams.flags |= 16;
        } else {
            layoutParams.flags &= -17;
        }
        if (i != layoutParams.flags) {
            XposedBridge.log("StatusBarHide: flags -> " + (z ? "not-touchable" : "touchable") + " (" + titleOf(layoutParams) + ")");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static View findView(Object[] objArr) {
        if (objArr == null) {
            return null;
        }
        for (Object obj : objArr) {
            if (obj instanceof View) {
                return (View) obj;
            }
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static WindowManager.LayoutParams findAttrs(Object[] objArr) {
        if (objArr == null) {
            return null;
        }
        for (Object obj : objArr) {
            if (obj instanceof WindowManager.LayoutParams) {
                return (WindowManager.LayoutParams) obj;
            }
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String titleOf(WindowManager.LayoutParams layoutParams) {
        CharSequence title = layoutParams.getTitle();
        if (title == null) {
            return null;
        }
        return title.toString();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static boolean isStatusBar(WindowManager.LayoutParams layoutParams) {
        String strTitleOf = titleOf(layoutParams);
        return TITLE_STATUS_BAR.equals(strTitleOf) || "StatusBarBackground".equals(strTitleOf);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void hide(final View view) {
        synchronized (HIDDEN) {
            if (HIDDEN.containsKey(view)) {
                view.setAlpha(0.0f);
                return;
            }
            HIDDEN.put(view, Boolean.TRUE);
            view.setAlpha(0.0f);
            view.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() { // from class: com.hbuli.statusbarhide.StatusBarHideHook.8
                @Override // android.view.ViewTreeObserver.OnPreDrawListener
                public boolean onPreDraw() {
                    if (view.getAlpha() != 0.0f) {
                        view.setAlpha(0.0f);
                        return true;
                    }
                    return true;
                }
            });
        }
    }
}
