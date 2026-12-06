package com.hbuli.metrobar;


import java.util.HashMap;
import java.util.Map;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class MetrovFixHook implements IXposedHookLoadPackage {

    private static final String TARGET_PKG = "com.tuzkituan.metrov";
    private static final String KEY = "use_system_status_bar";
    private static final String FULL_KEY = "flutter." + KEY;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!TARGET_PKG.equals(lpparam.packageName)) return;
        XposedBridge.log("[MetrovFix] hooked into " + lpparam.packageName);
        // 1) 写入拦截
        try {
            Class<?> editorImpl = XposedHelpers.findClass("android.app.SharedPreferencesImpl$EditorImpl", null);
            XposedBridge.hookAllMethods(editorImpl, "putBoolean", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args == null || param.args.length < 2) return;
                    if (!(param.args[0] instanceof String) || !(param.args[1] instanceof Boolean)) return;
                    String key = (String) param.args[0];
                    boolean val = (Boolean) param.args[1];
                    if (val && key != null && key.endsWith(KEY)) {
                        param.args[1] = false;
                        XposedBridge.log("[MetrovFix] blocked write " + key + "=true -> false");
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("[MetrovFix] putBoolean hook failed: " + t);
        }

        // 2) getBoolean 读取拦截
        try {
            Class<?> impl = XposedHelpers.findClass("android.app.SharedPreferencesImpl", null);
            XposedBridge.hookAllMethods(impl, "getBoolean", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.args == null || param.args.length < 1) return;
                    if (!(param.args[0] instanceof String)) return;
                    String key = (String) param.args[0];
                    if (key != null && key.endsWith(KEY)) {
                        Object before = param.getResult();
                        param.setResult(false);
                        XposedBridge.log("[MetrovFix] getBoolean " + key + " was " + before + " -> false");
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("[MetrovFix] getBoolean hook failed: " + t);
        }

        // 3) getAll 读取拦截
        try {
            Class<?> impl2 = XposedHelpers.findClass("android.app.SharedPreferencesImpl", null);
            XposedBridge.hookAllMethods(impl2, "getAll", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    Object r = param.getResult();
                    if (!(r instanceof Map)) return;
                    Map<?, ?> src = (Map<?, ?>) r;
                    Object v = src.get(FULL_KEY);
                    if (v == null) return;
                    Map<Object, Object> copy = new HashMap<Object, Object>(src);
                    copy.put(FULL_KEY, Boolean.FALSE);
                    param.setResult(copy);
                    XposedBridge.log("[MetrovFix] getAll " + FULL_KEY + " was " + v + " -> false");
                }
            });
            XposedBridge.log("[MetrovFix] hooks installed");
        } catch (Throwable t) {
            XposedBridge.log("[MetrovFix] getAll hook failed: " + t);
        }
    }
}
