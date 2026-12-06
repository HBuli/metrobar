package com.hbuli.metrobar;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** 统一入口：按进程分发给各自的 hook */
public class MetroBarHook implements IXposedHookLoadPackage {

    private final MetrovFixHook metrov = new MetrovFixHook();
    private final StatusBarHideHook systemui = new StatusBarHideHook();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        String pkg = lpparam.packageName;
        if ("com.tuzkituan.metrov".equals(pkg)) {
            metrov.handleLoadPackage(lpparam);
        } else if ("com.android.systemui".equals(pkg)) {
            systemui.handleLoadPackage(lpparam);
        }
    }
}
