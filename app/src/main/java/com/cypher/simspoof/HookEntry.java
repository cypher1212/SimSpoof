package com.cypher.simspoof;

import java.lang.reflect.Method;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class HookEntry implements IXposedHookLoadPackage {
    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam l) {
        if (!"com.android.phone".equals(l.packageName)) return;
        Class<?> pim = XposedHelpers.findClassIfExists(
                "com.android.phone.PhoneInterfaceManager", l.classLoader);
        if (pim == null) {
            XposedBridge.log("SIMSPOOF: PhoneInterfaceManager not found");
            return;
        }
        int hooked = 0;
        for (Method m : pim.getDeclaredMethods()) {
            Integer kind = Spoof.kindOf(m);
            if (kind == null) continue;
            try {
                XposedBridge.hookMethod(m, new Spoof.Cb(kind));
                hooked++;
            } catch (Throwable t) {
                XposedBridge.log(t);
            }
        }
        XposedBridge.log("SIMSPOOF: hooked " + hooked + " methods");
    }
}
