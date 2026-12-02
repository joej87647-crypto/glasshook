package com.typefree.glasshook

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class GlassHook : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PACKAGE) return
        XposedBridge.log("[GlassHook] attached to $TARGET_PACKAGE")

        runCatching {
            XposedHelpers.findAndHookMethod(
                SOFT_INPUT_WINDOW_CLASS,
                lpparam.classLoader,
                "show",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val dialog = param.thisObject as? Dialog ?: return
                        val decor = dialog.window?.decorView ?: return
                        // 延迟到下一帧：show() 期间窗口属性还没落地，此时改动会触发递归
                        decor.post { applyTransparent(dialog) }
                    }
                }
            )
            XposedBridge.log("[GlassHook] SoftInputWindow.show hooked")
        }.onFailure {
            XposedBridge.log("[GlassHook] hook failed: $it")
        }
    }

    private fun applyTransparent(dialog: Dialog) {
        runCatching {
            val w = dialog.window ?: return
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            w.decorView?.setBackgroundColor(Color.TRANSPARENT)
            XposedBridge.log("[GlassHook] window cleared")
        }.onFailure {
            XposedBridge.log("[GlassHook] clear failed: $it")
        }
    }

    private companion object {
        const val TARGET_PACKAGE = "com.typefree.ime"
        const val SOFT_INPUT_WINDOW_CLASS = "android.inputmethodservice.SoftInputWindow"
    }
}
