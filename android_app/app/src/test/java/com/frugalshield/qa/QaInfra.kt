// ============================================================
// CHAUKAS · QA STRESS-SWARM — JVM HARNESS (v2.7.0)
// ============================================================
// Plain-JVM (JUnit 4 only, no Robolectric/Mockito — the project's
// build file is off-limits to this swarm) harness for the qa.*
// stress suites. Three hostile realities of the AGP-8 unit-test
// JVM had to be engineered around:
//
//  1. The SDK android.jar is a stub: EVERY method body — including
//     `new Context()`'s implicit constructor — throws
//     RuntimeException("Stub!"). Subclassing Context normally is
//     therefore impossible. Fix: FakeContext (Java sibling file,
//     because the API-34 stub also carries strict nullability
//     annotations that Kotlin would enforce on overrides) is
//     allocated via sun.misc.Unsafe.allocateInstance through
//     reflection (no <init> ever runs) and its state is installed
//     by FakeContext.install().
//
//  2. android.util.Log methods throw on the stub. Main paths under
//     test (HybridRouter, KeyStoreHelper, CoercionSignalTracker,
//     VllmSr) call Log from inside catch blocks, so a stub throw
//     would PRECISELY mask the fail-safe behavior being tested.
//     Fix: QaAndroidShadows.kt (same qa/ directory, android.util
//     package declaration) compiles a no-op Log into the test
//     classes; test/app classes precede android.jar on the unit
//     test runtime classpath, so the shadow wins. QaInfra
//     verifies this at runtime (logShadowActive) and the suites
//     fall back to org.junit.Assume when the shadow is absent.
//
//  3. SharedPreferences on the JVM is likewise unusable. Fix:
//     FakePrefs — an in-memory, thread-safe, framework-faithful
//     map that LOUD-FAILS (ClassCastException) on type clashes and
//     stages edits like the framework (edits invisible until
//     commit/apply, so ShieldStore.migrateSchema's read-back
//     during an edit behaves exactly like on-device).
//
// The harness also owns the ShieldStore process-singleton RESET
// (reflection: appCtx = null + prefs delegate = null + re-init)
// so suites cannot pollute each other through the lazy prefs
// handle bound to a dead fake context.
// ============================================================
package com.frugalshield.qa

import android.content.SharedPreferences
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

// ── sun.misc.Unsafe bridge: naked instances (no <init>, no "Stub!") ──────────
// Referenced ONLY via reflection: the unit-test compile classpath does not
// expose the jdk.unsupported module to kotlinc (compile-time `sun.misc`
// references fail to resolve), but the runtime JDK carries it.

object QaUnsafe {
    private val unsafeObj: Any by lazy {
        val cls = Class.forName("sun.misc.Unsafe")
        val f = cls.getDeclaredField("theUnsafe")
        f.isAccessible = true
        f.get(null)
    }

    private val allocate: java.lang.reflect.Method by lazy {
        Class.forName("sun.misc.Unsafe").methods
            .first { it.name == "allocateInstance" && it.parameterCount == 1 }
    }

    /** Allocates [clazz] WITHOUT running any constructor. */
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> naked(clazz: Class<T>): T = allocate.invoke(unsafeObj, clazz) as T
}

// ── reflection helpers (pure java.lang.reflect — no kotlin-reflect dep) ──────

object QaReflect {
    fun readField(target: Any, name: String): Any? {
        var cls: Class<*>? = target.javaClass
        while (cls != null) {
            try {
                val f = cls.getDeclaredField(name)
                f.isAccessible = true
                return f.get(target)
            } catch (_: NoSuchFieldException) {
                cls = cls.superclass
            }
        }
        throw NoSuchFieldException("$name not found on ${target.javaClass.name} hierarchy")
    }

    fun writeField(target: Any, name: String, value: Any?) {
        var cls: Class<*>? = target.javaClass
        while (cls != null) {
            try {
                val f = cls.getDeclaredField(name)
                f.isAccessible = true
                f.set(target, value)
                return
            } catch (_: NoSuchFieldException) {
                cls = cls.superclass
            }
        }
        throw NoSuchFieldException("$name not found on ${target.javaClass.name} hierarchy")
    }

    fun staticRead(clazz: Class<*>, name: String): Any? {
        val f = clazz.getDeclaredField(name)
        f.isAccessible = true
        return f.get(null)
    }

    fun invokePrivate(target: Any, name: String, vararg argTypes: Class<*>): java.lang.reflect.Method {
        val m = target.javaClass.getDeclaredMethod(name, *argTypes)
        m.isAccessible = true
        return m
    }
}

// ── FakePrefs: in-memory, loud-fail, framework-faithful staging ──────────────

class FakePrefs : SharedPreferences {

    val map = ConcurrentHashMap<String, Any?>()

    /** Framework-faithful: a stored value of the wrong type throws CCE, null → default. */
    private fun typed(key: String, wanted: Class<*>): Any? {
        val v = map[key] ?: return null
        if (!wanted.isInstance(v)) {
            throw ClassCastException(
                "FakePrefs type clash: key '$key' holds ${v.javaClass.simpleName}, " +
                    "queried as ${wanted.simpleName}"
            )
        }
        return v
    }

    override fun getAll(): MutableMap<String, *> = ConcurrentHashMap(map)

    override fun getString(key: String?, defValue: String?): String? {
        val k = key ?: return defValue
        return typed(k, String::class.java) as String? ?: defValue
    }

    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? {
        val k = key ?: return defValues
        val v = typed(k, MutableSet::class.java) as Set<*>? ?: return defValues
        return v.filterIsInstance<String>().toMutableSet()
    }

    override fun getInt(key: String?, defValue: Int): Int {
        val k = key ?: return defValue
        return typed(k, Int::class.javaObjectType) as Int? ?: defValue
    }

    override fun getLong(key: String?, defValue: Long): Long {
        val k = key ?: return defValue
        return typed(k, Long::class.javaObjectType) as Long? ?: defValue
    }

    override fun getFloat(key: String?, defValue: Float): Float {
        val k = key ?: return defValue
        return typed(k, Float::class.javaObjectType) as Float? ?: defValue
    }

    override fun getBoolean(key: String?, defValue: Boolean): Boolean {
        val k = key ?: return defValue
        return typed(k, Boolean::class.javaObjectType) as Boolean? ?: defValue
    }

    override fun contains(key: String?): Boolean = key != null && map.containsKey(key)

    override fun edit(): SharedPreferences.Editor = EditorImpl()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) {
        listener?.let(listeners::add)
    }

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) {
        listener?.let(listeners::remove)
    }

    private val listeners = CopyOnWriteArraySet<SharedPreferences.OnSharedPreferenceChangeListener>()

    private inner class EditorImpl : SharedPreferences.Editor {
        // framework-faithful staging: changes invisible until commit/apply
        private val staged = LinkedHashMap<String, Any?>()
        private val removals = LinkedHashSet<String>()
        private var cleared = false

        private fun stage(k: String, v: Any?): SharedPreferences.Editor {
            staged[k] = v
            removals.remove(k)
            return this
        }

        override fun putString(key: String?, value: String?): SharedPreferences.Editor =
            if (key == null) this else stage(key, value)

        override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor =
            if (key == null) this else stage(key, values?.let { HashSet(it) })

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor =
            if (key == null) this else stage(key, value)

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor =
            if (key == null) this else stage(key, value)

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor =
            if (key == null) this else stage(key, value)

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor =
            if (key == null) this else stage(key, value)

        override fun remove(key: String?): SharedPreferences.Editor {
            if (key != null) {
                removals.add(key)
                staged.remove(key)
            }
            return this
        }

        override fun clear(): SharedPreferences.Editor {
            cleared = true
            staged.clear()
            removals.clear()
            return this
        }

        override fun commit(): Boolean {
            flush()
            return true
        }

        override fun apply() {
            flush()
        }

        private fun flush() {
            synchronized(map) {
                if (cleared) map.clear()
                removals.forEach { map.remove(it) }
                staged.forEach { (k, v) -> map[k] = v }
            }
        }
    }
}

// ── FakeContext: naked instance of a real android.content.Context subclass ───
// Kotlin (not Java): AGP's javac path needs `jlink`, absent in this stripped
// JDK — Java test sources cannot compile. The API-34 stub's strict nullability
// annotations are honored by the generated overrides below (built from the
// javap -v annotation dump by scripts/gen_fake_context_kt2.py).

class FakeContext private constructor() : android.content.Context() {

    lateinit var filesDirOverride: File

    /** Mandatory after QaUnsafe.naked() — <init> never ran, so state lives here. */
    fun install(filesDir: File) {
        filesDirOverride = filesDir
    }

    fun createInstance(dir: File?): FakeContext {
        val d = dir ?: java.nio.file.Files.createTempDirectory("chaukas-qa").toFile()
        val c = QaUnsafe.naked(FakeContext::class.java)
        c.install(d)
        QaInfra.registerTempRoot(d)
        return c
    }

    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences {
        val key = name ?: "null"
        // ALL fake contexts share ONE registry per prefs name: ShieldStore's
        // static-final lazy prefs handle binds to the first FakePrefs it sees,
        // so isolation between suites = clearing the shared registry maps.
        return QaInfra.globalPrefs.computeIfAbsent(key) { FakePrefs() }
    }

    override fun getFilesDir(): File = filesDirOverride

    override fun getApplicationContext(): android.content.Context = this

    override fun getPackageName(): String = "com.frugalshield"

    override fun getSystemService(name: String): Any? = null

    override fun getSystemServiceName(serviceClass: Class<*>): String? = null

    override fun deleteSharedPreferences(name: String?): Boolean =
        name != null && QaInfra.globalPrefs.remove(name) != null

    /** Null main-looper (never dereferenced by the paths under test). */
    override fun getMainLooper(): android.os.Looper? = null

    override fun getCacheDir(): File = File(filesDirOverride, "cache").apply { mkdirs() }

    override fun getDataDir(): File = filesDirOverride

    override fun isDeviceProtectedStorage(): Boolean = false

    // ── everything below is a LOUD-FAIL: the suites promise no test path
    //    wanders into the Android framework; a trip here is a finding. ──

    override fun getAssets(): android.content.res.AssetManager? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getAssets reached (unexpected framework call)")

    override fun getResources(): android.content.res.Resources? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getResources reached (unexpected framework call)")

    override fun getPackageManager(): android.content.pm.PackageManager? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getPackageManager reached (unexpected framework call)")

    override fun getContentResolver(): android.content.ContentResolver? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getContentResolver reached (unexpected framework call)")

    override fun setTheme(p0: Int): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.setTheme reached (unexpected framework call)")

    override fun getTheme(): android.content.res.Resources.Theme? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getTheme reached (unexpected framework call)")

    override fun getClassLoader(): ClassLoader? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getClassLoader reached (unexpected framework call)")

    override fun getApplicationInfo(): android.content.pm.ApplicationInfo? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getApplicationInfo reached (unexpected framework call)")

    override fun getPackageResourcePath(): String? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getPackageResourcePath reached (unexpected framework call)")

    override fun getPackageCodePath(): String? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getPackageCodePath reached (unexpected framework call)")

    override fun moveSharedPreferencesFrom(p0: android.content.Context?, p1: String?): Boolean =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.moveSharedPreferencesFrom reached (unexpected framework call)")

    override fun openFileInput(p0: String?): java.io.FileInputStream? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.openFileInput reached (unexpected framework call)")

    override fun openFileOutput(p0: String?, p1: Int): java.io.FileOutputStream? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.openFileOutput reached (unexpected framework call)")

    override fun deleteFile(p0: String?): Boolean =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.deleteFile reached (unexpected framework call)")

    override fun getFileStreamPath(p0: String?): java.io.File? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getFileStreamPath reached (unexpected framework call)")

    override fun getNoBackupFilesDir(): java.io.File? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getNoBackupFilesDir reached (unexpected framework call)")

    override fun getExternalFilesDir(p0: String?): java.io.File? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getExternalFilesDir reached (unexpected framework call)")

    override fun getExternalFilesDirs(p0: String?): Array<java.io.File>? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getExternalFilesDirs reached (unexpected framework call)")

    override fun getObbDir(): java.io.File? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getObbDir reached (unexpected framework call)")

    override fun getObbDirs(): Array<java.io.File>? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getObbDirs reached (unexpected framework call)")

    override fun getCodeCacheDir(): java.io.File? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getCodeCacheDir reached (unexpected framework call)")

    override fun getExternalCacheDir(): java.io.File? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getExternalCacheDir reached (unexpected framework call)")

    override fun getExternalCacheDirs(): Array<java.io.File>? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getExternalCacheDirs reached (unexpected framework call)")

    override fun getExternalMediaDirs(): Array<java.io.File>? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getExternalMediaDirs reached (unexpected framework call)")

    override fun fileList(): Array<String>? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.fileList reached (unexpected framework call)")

    override fun getDir(p0: String?, p1: Int): java.io.File? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getDir reached (unexpected framework call)")

    override fun openOrCreateDatabase(p0: String?, p1: Int, p2: android.database.sqlite.SQLiteDatabase.CursorFactory?): android.database.sqlite.SQLiteDatabase? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.openOrCreateDatabase reached (unexpected framework call)")

    override fun openOrCreateDatabase(p0: String?, p1: Int, p2: android.database.sqlite.SQLiteDatabase.CursorFactory?, p3: android.database.DatabaseErrorHandler?): android.database.sqlite.SQLiteDatabase? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.openOrCreateDatabase reached (unexpected framework call)")

    override fun moveDatabaseFrom(p0: android.content.Context?, p1: String?): Boolean =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.moveDatabaseFrom reached (unexpected framework call)")

    override fun deleteDatabase(p0: String?): Boolean =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.deleteDatabase reached (unexpected framework call)")

    override fun getDatabasePath(p0: String?): java.io.File? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getDatabasePath reached (unexpected framework call)")

    override fun databaseList(): Array<String>? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.databaseList reached (unexpected framework call)")

    override fun getWallpaper(): android.graphics.drawable.Drawable? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getWallpaper reached (unexpected framework call)")

    override fun peekWallpaper(): android.graphics.drawable.Drawable? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.peekWallpaper reached (unexpected framework call)")

    override fun getWallpaperDesiredMinimumWidth(): Int =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getWallpaperDesiredMinimumWidth reached (unexpected framework call)")

    override fun getWallpaperDesiredMinimumHeight(): Int =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.getWallpaperDesiredMinimumHeight reached (unexpected framework call)")

    override fun setWallpaper(p0: android.graphics.Bitmap?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.setWallpaper reached (unexpected framework call)")

    override fun setWallpaper(p0: java.io.InputStream?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.setWallpaper reached (unexpected framework call)")

    override fun clearWallpaper(): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.clearWallpaper reached (unexpected framework call)")

    override fun startActivity(p0: android.content.Intent?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.startActivity reached (unexpected framework call)")

    override fun startActivity(p0: android.content.Intent?, p1: android.os.Bundle?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.startActivity reached (unexpected framework call)")

    override fun startActivities(p0: Array<android.content.Intent>?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.startActivities reached (unexpected framework call)")

    override fun startActivities(p0: Array<android.content.Intent>?, p1: android.os.Bundle?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.startActivities reached (unexpected framework call)")

    override fun startIntentSender(p0: android.content.IntentSender?, p1: android.content.Intent?, p2: Int, p3: Int, p4: Int): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.startIntentSender reached (unexpected framework call)")

    override fun startIntentSender(p0: android.content.IntentSender?, p1: android.content.Intent?, p2: Int, p3: Int, p4: Int, p5: android.os.Bundle?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.startIntentSender reached (unexpected framework call)")

    override fun sendBroadcast(p0: android.content.Intent?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.sendBroadcast reached (unexpected framework call)")

    override fun sendBroadcast(p0: android.content.Intent?, p1: String?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.sendBroadcast reached (unexpected framework call)")

    override fun sendOrderedBroadcast(p0: android.content.Intent?, p1: String?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.sendOrderedBroadcast reached (unexpected framework call)")

    override fun sendOrderedBroadcast(p0: android.content.Intent, p1: String?, p2: android.content.BroadcastReceiver?, p3: android.os.Handler?, p4: Int, p5: String?, p6: android.os.Bundle?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.sendOrderedBroadcast reached (unexpected framework call)")

    override fun sendBroadcastAsUser(p0: android.content.Intent?, p1: android.os.UserHandle?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.sendBroadcastAsUser reached (unexpected framework call)")

    override fun sendBroadcastAsUser(p0: android.content.Intent?, p1: android.os.UserHandle?, p2: String?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.sendBroadcastAsUser reached (unexpected framework call)")

    override fun sendOrderedBroadcastAsUser(p0: android.content.Intent?, p1: android.os.UserHandle?, p2: String?, p3: android.content.BroadcastReceiver?, p4: android.os.Handler?, p5: Int, p6: String?, p7: android.os.Bundle?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.sendOrderedBroadcastAsUser reached (unexpected framework call)")

    override fun sendStickyBroadcast(p0: android.content.Intent?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.sendStickyBroadcast reached (unexpected framework call)")

    override fun sendStickyOrderedBroadcast(p0: android.content.Intent?, p1: android.content.BroadcastReceiver?, p2: android.os.Handler?, p3: Int, p4: String?, p5: android.os.Bundle?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.sendStickyOrderedBroadcast reached (unexpected framework call)")

    override fun removeStickyBroadcast(p0: android.content.Intent?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.removeStickyBroadcast reached (unexpected framework call)")

    override fun sendStickyBroadcastAsUser(p0: android.content.Intent?, p1: android.os.UserHandle?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.sendStickyBroadcastAsUser reached (unexpected framework call)")

    override fun sendStickyOrderedBroadcastAsUser(p0: android.content.Intent?, p1: android.os.UserHandle?, p2: android.content.BroadcastReceiver?, p3: android.os.Handler?, p4: Int, p5: String?, p6: android.os.Bundle?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.sendStickyOrderedBroadcastAsUser reached (unexpected framework call)")

    override fun removeStickyBroadcastAsUser(p0: android.content.Intent?, p1: android.os.UserHandle?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.removeStickyBroadcastAsUser reached (unexpected framework call)")

    override fun registerReceiver(p0: android.content.BroadcastReceiver?, p1: android.content.IntentFilter?): android.content.Intent? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.registerReceiver reached (unexpected framework call)")

    override fun registerReceiver(p0: android.content.BroadcastReceiver?, p1: android.content.IntentFilter?, p2: Int): android.content.Intent? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.registerReceiver reached (unexpected framework call)")

    override fun registerReceiver(p0: android.content.BroadcastReceiver?, p1: android.content.IntentFilter?, p2: String?, p3: android.os.Handler?): android.content.Intent? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.registerReceiver reached (unexpected framework call)")

    override fun registerReceiver(p0: android.content.BroadcastReceiver?, p1: android.content.IntentFilter?, p2: String?, p3: android.os.Handler?, p4: Int): android.content.Intent? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.registerReceiver reached (unexpected framework call)")

    override fun unregisterReceiver(p0: android.content.BroadcastReceiver?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.unregisterReceiver reached (unexpected framework call)")

    override fun startService(p0: android.content.Intent?): android.content.ComponentName? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.startService reached (unexpected framework call)")

    override fun startForegroundService(p0: android.content.Intent?): android.content.ComponentName? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.startForegroundService reached (unexpected framework call)")

    override fun stopService(p0: android.content.Intent?): Boolean =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.stopService reached (unexpected framework call)")

    override fun bindService(p0: android.content.Intent, p1: android.content.ServiceConnection, p2: Int): Boolean =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.bindService reached (unexpected framework call)")

    override fun unbindService(p0: android.content.ServiceConnection): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.unbindService reached (unexpected framework call)")

    override fun startInstrumentation(p0: android.content.ComponentName, p1: String?, p2: android.os.Bundle?): Boolean =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.startInstrumentation reached (unexpected framework call)")

    override fun checkPermission(p0: String, p1: Int, p2: Int): Int =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.checkPermission reached (unexpected framework call)")

    override fun checkCallingPermission(p0: String): Int =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.checkCallingPermission reached (unexpected framework call)")

    override fun checkCallingOrSelfPermission(p0: String): Int =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.checkCallingOrSelfPermission reached (unexpected framework call)")

    override fun checkSelfPermission(p0: String): Int =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.checkSelfPermission reached (unexpected framework call)")

    override fun enforcePermission(p0: String, p1: Int, p2: Int, p3: String?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.enforcePermission reached (unexpected framework call)")

    override fun enforceCallingPermission(p0: String, p1: String?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.enforceCallingPermission reached (unexpected framework call)")

    override fun enforceCallingOrSelfPermission(p0: String, p1: String?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.enforceCallingOrSelfPermission reached (unexpected framework call)")

    override fun grantUriPermission(p0: String?, p1: android.net.Uri?, p2: Int): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.grantUriPermission reached (unexpected framework call)")

    override fun revokeUriPermission(p0: android.net.Uri?, p1: Int): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.revokeUriPermission reached (unexpected framework call)")

    override fun revokeUriPermission(p0: String?, p1: android.net.Uri?, p2: Int): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.revokeUriPermission reached (unexpected framework call)")

    override fun checkUriPermission(p0: android.net.Uri?, p1: Int, p2: Int, p3: Int): Int =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.checkUriPermission reached (unexpected framework call)")

    override fun checkCallingUriPermission(p0: android.net.Uri?, p1: Int): Int =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.checkCallingUriPermission reached (unexpected framework call)")

    override fun checkCallingOrSelfUriPermission(p0: android.net.Uri?, p1: Int): Int =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.checkCallingOrSelfUriPermission reached (unexpected framework call)")

    override fun checkUriPermission(p0: android.net.Uri?, p1: String?, p2: String?, p3: Int, p4: Int, p5: Int): Int =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.checkUriPermission reached (unexpected framework call)")

    override fun enforceUriPermission(p0: android.net.Uri?, p1: Int, p2: Int, p3: Int, p4: String?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.enforceUriPermission reached (unexpected framework call)")

    override fun enforceCallingUriPermission(p0: android.net.Uri?, p1: Int, p2: String?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.enforceCallingUriPermission reached (unexpected framework call)")

    override fun enforceCallingOrSelfUriPermission(p0: android.net.Uri?, p1: Int, p2: String?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.enforceCallingOrSelfUriPermission reached (unexpected framework call)")

    override fun enforceUriPermission(p0: android.net.Uri?, p1: String?, p2: String?, p3: Int, p4: Int, p5: Int, p6: String?): Unit =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.enforceUriPermission reached (unexpected framework call)")

    override fun createPackageContext(p0: String?, p1: Int): android.content.Context? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.createPackageContext reached (unexpected framework call)")

    override fun createContextForSplit(p0: String?): android.content.Context? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.createContextForSplit reached (unexpected framework call)")

    override fun createConfigurationContext(p0: android.content.res.Configuration): android.content.Context? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.createConfigurationContext reached (unexpected framework call)")

    override fun createDisplayContext(p0: android.view.Display): android.content.Context? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.createDisplayContext reached (unexpected framework call)")

    override fun createDeviceProtectedStorageContext(): android.content.Context? =
        throw UnsupportedOperationException("QaInfra loud-fail: FakeContext.createDeviceProtectedStorageContext reached (unexpected framework call)")
}

// ── the harness itself ────────────────────────────────────────────────────────

object QaInfra {

    /** Temp roots created for fake contexts; suites delete them via sweep(). */
    private val tempRoots = CopyOnWriteArraySet<File>()

    /**
     * Process-wide registry of in-memory prefs stores, SHARED by every
     * FakeContext (name → store). Isolation between suites = clearing these
     * maps, NOT swapping contexts — because ShieldStore's `prefs` delegate is
     * a static-final lazy that reflection cannot null on modern JDKs; it stays
     * bound to the first FakePrefs it captured, so that instance must be the
     * one that gets cleared.
     */
    val globalPrefs = ConcurrentHashMap<String, FakePrefs>()

    fun registerTempRoot(dir: File) {
        tempRoots.add(dir)
    }

    fun fakeContext(dir: File? = null): FakeContext =
        QaUnsafe.naked(FakeContext::class.java).createInstance(dir)

    /** Recursively deletes every temp root created so far. */
    fun sweep() {
        tempRoots.forEach { root ->
            root.takeIf { it.exists() }?.walkBottomUp()?.toMutableList()?.forEach {
                runCatching { it.delete() }
            }
        }
        tempRoots.clear()
    }

    /**
     * Resets the ShieldStore process-wide singleton for suite isolation:
     *  · nulls the STATIC `appCtx` lateinit backing field (plain reflection
     *    works — it is static but not final), so the next init() is not
     *    short-circuited by the `appCtx === ctx` idempotence guard;
     *  · clears every shared FakePrefs map (see [globalPrefs] for why the
     *    static-final `prefs$delegate` itself is left alone).
     * The next bootShieldStore() therefore runs a complete fresh install.
     */
    val orderTrace = CopyOnWriteArraySet<String>()

    private fun trace(what: String) {
        val caller = Thread.currentThread().stackTrace.getOrNull(3)?.className?.substringAfterLast('.') ?: "?"
        orderTrace.add("$what @${currentLog()} by $caller t=${Thread.currentThread().name}")
    }

    private fun currentLog(): String {
        val p = sharedPrefs()
        return "rs=${p.getInt("stat_rs_flagged", -1)} state=[rupees=${com.frugalshield.context.ShieldStore.run { rupeesFlagged }}]"
    }

    fun resetShieldStore() {
        trace("reset")
        val cls = Class.forName("com.frugalshield.context.ShieldStore")
        val f = cls.getDeclaredField("appCtx")
        f.isAccessible = true
        f.set(null, null) // static field: instance arg ignored
        clearAllPrefs()
    }

    /** Clears every shared in-memory prefs store (without touching appCtx). */
    fun clearAllPrefs() {
        globalPrefs.values.forEach { it.map.clear() }
    }

    /** The shared "frugalshield" store — where ShieldStore's lazy handle points. */
    fun sharedPrefs(name: String = "frugalshield"): FakePrefs =
        globalPrefs.computeIfAbsent(name) { FakePrefs() }

    /** Boot the REAL ShieldStore against a (fresh) fake context. */
    fun bootShieldStore(ctx: android.content.Context) {
        com.frugalshield.context.ShieldStore.init(ctx)
        trace("boot")
    }

    /**
     * Runtime probe: does the test-classpath android.util.Log shadow win over
     * the SDK stub (whose methods throw "Stub!")? Suites gate Log-sensitive
     * paths on this.
     */
    val logShadowActive: Boolean by lazy {
        runCatching { android.util.Log.w("qa-probe", "probe") }.isSuccess
    }

    /** Runtime probe: is org.json usable on this JVM (it is NOT on the stub jar)? */
    val jsonStubThrows: Boolean by lazy {
        runCatching {
            val o = org.json.JSONObject()
            o.put("k", "v")
            o.toString()
        }.isFailure
    }

    /** Classpath location that served android.util.Log (probe diagnostics). */
    val logCodeSource: String by lazy {
        runCatching {
            android.util.Log::class.java.protectionDomain?.codeSource?.location?.toString() ?: "<no code source>"
        }.getOrDefault("<reflection refused>")
    }
}
