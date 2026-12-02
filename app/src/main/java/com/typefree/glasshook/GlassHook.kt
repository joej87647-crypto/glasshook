package com.typefree.glasshook

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class GlassHook : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != "com.typefree.ime") return
        XposedBridge.log("[GlassHook] attached")

        runCatching {
            XposedHelpers.findAndHookMethod(
                "android.inputmethodservice.SoftInputWindow",
                lpparam.classLoader,
                "show",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val d = param.thisObject as? Dialog ?: return
                        val decor = d.window?.decorView ?: return
                        decor.post {
                            runCatching {
                                clearBackgrounds(decor)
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

    private fun clearBackgrounds(view: View) {
        runCatching {
            val bg = view.background
            if (bg is ColorDrawable && bg.color != Color.TRANSPARENT) {
                view.background = null
                XposedBridge.log("[GlassHook] cleared " + view.javaClass.name)
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                clearBackgrounds(view.getChildAt(i))
            }
        }
    }
}
