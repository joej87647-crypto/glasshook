package com.typefree.glasshook

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.view.View
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class GlassHook : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != "com.typefree.ime") return
        XposedBridge.log("[GlassHook] attached")

        hookBackgroundSetter("setBackground")
        hookBackgroundSetter("setBackgroundDrawable")

        runCatching {
            XposedHelpers.findAndHookMethod(
                "android.inputmethodservice.SoftInputWindow",
                lpparam.classLoader,
                "show",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val d = param.thisObject as? Dialog ?: return
                        d.window?.decorView?.post {
                            runCatching {
                                d.window?.decorView?.setBackgroundColor(Color.TRANSPARENT)
                            }
                        }
                    }
                }
            )
            XposedBridge.log("[GlassHook] show hooked")
        }.onFailure {
            XposedBridge.log("[GlassHook] show hook failed")
        }
    }

    private fun hookBackgroundSetter(methodName: String) {
        runCatching {
            XposedHelpers.findAndHookMethod(
                View::class.java,
                methodName,
                Drawable::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val view = param.thisObject as? View ?: return
                        if (view.rootView !== view) return
                        val d = param.args[0]
                        val bgName = if (d == null) "null" else d.javaClass.name
                        XposedBridge.log("[GlassHook] " + methodName + " root=" + view.javaClass.name + " bg=" + bgName)
                        if (d is ColorDrawable && d.color != Color.TRANSPARENT) {
                            param.args[0] = ColorDrawable(Color.TRANSPARENT)
                            XposedBridge.log("[GlassHook] replaced root background")
                        }
                    }
                }
            )
            XposedBridge.log("[GlassHook] " + methodName + " hooked")
        }.onFailure {
            XposedBridge.log("[GlassHook] " + methodName + " hook failed")
        }
    }
}
