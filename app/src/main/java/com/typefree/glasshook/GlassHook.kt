package com.typefree.glasshook

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.inputmethodservice.InputMethodService
import android.view.View
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * 拦截输入法根 View 的背景设置（对齐小布输入法通透模块的做法）。
 * 系统会在 SoftInputWindow.show() 之后反复设置不透明背景，
 * 只有在 setBackgroundDrawable 这一层拦截才拦得住。
 */
class GlassHook : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PACKAGE) return
        XposedBridge.log("[GlassHook] attached to $TARGET_PACKAGE")

        hookViewBackground()
        hookSoftInputWindowShow(lpparam)
    }

    /** 关键钩子：拦截 IME 根 View 的 setBackgroundDrawable */
    private fun hookViewBackground() {
        runCatching {
            XposedHelpers.findAndHookMethod(
                View::class.java,
                "setBackgroundDrawable",
                Drawable::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val view = param.thisObject as? View ?: return
                        if (!isImeRootView(view)) return
                        val d = param.args[0]
                        if (d is ColorDrawable && d.color != Color.TRANSPARENT) {
                            param.args[0] = ColorDrawable(Color.TRANSPARENT)
                            XposedBridge.log("[GlassHook] replaced root background: #" + Integer.toHexString(d.color))
                        }
                    }
                }
            )
            XposedBridge.log("[GlassHook] View.setBackgroundDrawable hooked")
        }.onFailure {
            XposedBridge.log("[GlassHook] hook setBackgroundDrawable failed: $it")
        }
    }

    /** 兜底：show() 之后下一帧再清一次 */
    private fun hookSoftInputWindowShow(lpparam: XC_LoadPackage.LoadPackageParam) {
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
                                d.window?.decorView?.setBackgroundColor(Color.TRANSPARENT)
                            }
                        }
                    }
                }
            )
            XposedBridge.log("[GlassHook] SoftInputWindow.show hooked")
        }.onFailure {
            XposedBridge.log("[GlassHook] hook show failed: $it")
        }
    }

    /** 只对输入法窗口的根 View 生效，键帽/面板等子 View 不动 */
    private fun isImeRootView(view: View): Boolean {
        if (view.rootView !== view) return false
        return view.context is InputMethodService
    }

    private companion object {
        const val TARGET_PACKAGE = "com.typefree.ime"
    }
}
