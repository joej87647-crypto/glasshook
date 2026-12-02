package com.typefree.glasshook

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * TypeFree Glass Hook
 *
 * TypeFree 的键盘圆角（KeyboardScreen 里的 topStart/topEnd RoundedCornerShape）要生效，
 * 前提是输入法窗口本身透明。但 SoftInputWindow 继承 Dialog，show() 之后会把 theme 的
 * windowBackground 重新套到 DecorView 上，App 内任何 onCreateInputView / onWindowShown
 * 里调的 setBackgroundDrawable 都会被它盖掉。
 *
 * 这里 hook SoftInputWindow.show() 的 afterHook —— 此时所有 theme 背景都已套完、
 * 第一帧还没绘制，是唯一能稳定清空背景的时机。
 */
class GlassHook : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PACKAGE) return
        XposedBridge.log("[GlassHook] attached to $TARGET_PACKAGE")

        hookSoftInputWindow(lpparam)
        hookSoftInputWindowConstructor(lpparam)
    }

    /** 主钩子：每次 IME 窗口显示后清背景 */
    private fun hookSoftInputWindow(lpparam: XC_LoadPackage.LoadPackageParam) {
        runCatching {
            XposedHelpers.findAndHookMethod(
                SOFT_INPUT_WINDOW_CLASS,
                lpparam.classLoader,
                "show",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        clearBackground(param.thisObject as? Dialog, "show")
                    }
                }
            )
            XposedBridge.log("[GlassHook] SoftInputWindow.show hooked")
        }.onFailure {
            XposedBridge.log("[GlassHook] hook show() failed: $it")
        }
    }

    /** 备份钩子：有的 ROM 会在构造时就写好不透明背景，构造后立刻清一次 */
    private fun hookSoftInputWindowConstructor(lpparam: XC_LoadPackage.LoadPackageParam) {
        runCatching {
            val cls = XposedHelpers.findClass(SOFT_INPUT_WINDOW_CLASS, lpparam.classLoader)
            for (ctor in cls.declaredConstructors) {
                XposedBridge.hookMethod(ctor, object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        clearBackground(param.thisObject as? Dialog, "ctor")
                    }
                })
            }
            XposedBridge.log("[GlassHook] SoftInputWindow constructors hooked: ${cls.declaredConstructors.size}")
        }.onFailure {
            XposedBridge.log("[GlassHook] hook constructor failed: $it")
        }
    }

    private fun clearBackground(dialog: Dialog?, source: String) {
        val d = dialog ?: return
        runCatching {
            val w = d.window ?: return
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            w.decorView?.let { decor ->
                decor.setBackgroundColor(Color.TRANSPARENT)
                decor.background = null
            }
            XposedBridge.log("[GlassHook] window cleared ($source)")
        }.onFailure {
            XposedBridge.log("[GlassHook] clear failed ($source): $it")
        }
    }

    private companion object {
        const val TARGET_PACKAGE = "com.typefree.ime"
        const val SOFT_INPUT_WINDOW_CLASS = "android.inputmethodservice.SoftInputWindow"
    }
}
