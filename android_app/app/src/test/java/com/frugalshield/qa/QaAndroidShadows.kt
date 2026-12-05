// ============================================================
// CHAUKAS · QA STRESS-SWARM — android.util.Log JVM SHADOW
// ============================================================
// This file lives in the qa/ source directory but declares the
// android.util package: the Kotlin compiler places source classes
// ahead of the SDK android.jar on the unit-test runtime classpath,
// so the no-op Log below wins over the stub whose methods all
// `throw RuntimeException("Stub!")`.
//
// Why a shadow and not runCatching wrappers: the Log call sites in
// main code sit INSIDE catch blocks (HybridRouter.runLocal,
// KeyStoreHelper.loadOnlineConfig, CoercionSignalTracker.unregister,
// VllmSr parse paths) — a stub throw there would escape the very
// fail-safe behavior the suites are proving.
// QaInfra.logShadowActive verifies at runtime that this class is
// the one actually loaded; suites Assume around Log-sensitive
// assertions when it is not.
// ============================================================
@file:Suppress("unused")
package android.util

public object Log {

    @JvmStatic public fun v(tag: String?, msg: String?): Int = 0
    @JvmStatic public fun v(tag: String?, msg: String?, tr: Throwable?): Int = 0
    @JvmStatic public fun d(tag: String?, msg: String?): Int = 0
    @JvmStatic public fun d(tag: String?, msg: String?, tr: Throwable?): Int = 0
    @JvmStatic public fun i(tag: String?, msg: String?): Int = 0
    @JvmStatic public fun i(tag: String?, msg: String?, tr: Throwable?): Int = 0
    @JvmStatic public fun w(tag: String?, msg: String?): Int = 0
    @JvmStatic public fun w(tag: String?, msg: String?, tr: Throwable?): Int = 0
    @JvmStatic public fun e(tag: String?, msg: String?): Int = 0
    @JvmStatic public fun e(tag: String?, msg: String?, tr: Throwable?): Int = 0
    @JvmStatic public fun wtf(tag: String?, msg: String?): Int = 0
    @JvmStatic public fun wtf(tag: String?, tr: Throwable?): Int = 0
    @JvmStatic public fun wtf(tag: String?, msg: String?, tr: Throwable?): Int = 0
    @JvmStatic public fun getStackTraceString(tr: Throwable?): String = tr?.toString() ?: ""
    @JvmStatic public fun println(priority: Int, tag: String?, msg: String?): Int = 0
    @JvmStatic public fun isLoggable(tag: String?, level: Int): Boolean = false
}
