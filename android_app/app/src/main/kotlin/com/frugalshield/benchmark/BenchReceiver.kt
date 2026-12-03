package com.frugalshield.benchmark

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import com.frugalshield.ml.DecisionOnnxRunner
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * On-device benchmark entry for the ADB farm (thermal_loop_runner.py).
 * Trigger: adb shell am broadcast -a com.frugalshield.BENCH --ei bursts 20 --ei per_burst 50
 * Writes JSON result to filesDir/bench_result.json and to logcat (tag FrugalBench).
 * 100% offline: reads only the bundled gold sample list from assets.
 */
class BenchReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // QA re-audit P2-23: no-op on release builds — the bench is a
        // developer surface; DUMP protects it, but release ships dead weight
        // BuildConfig is not generated in this module config — use the app
        // flag directly (debuggable in debug builds, clean in release)
        val debuggable = (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!debuggable) return
        val bursts = intent.getIntExtra("bursts", 20)
        val perBurst = intent.getIntExtra("per_burst", 50)
        val result = goAsync()
        Thread {
            try {
                val out = runBench(context, bursts, perBurst)
                val f = File(context.filesDir, "bench_result.json")
                f.writeText(out.toString())
                Log.i(TAG, "BENCH_RESULT ${out}")
            } catch (t: Throwable) {
                Log.e(TAG, "bench failed", t)
            } finally {
                result.finish()
            }
        }.start()
    }

    private fun runBench(context: Context, bursts: Int, perBurst: Int): JSONObject {
        val runner = DecisionOnnxRunner.get(context)
        val samples = context.assets.open("gold_bench_sample.txt")
            .bufferedReader().readLines().filter { it.isNotBlank() }
        val loadMs = runner.loadSession()

        val burstArr = JSONArray()
        var si = 0
        val allP50 = ArrayList<Double>()
        for (b in 1..bursts) {
            val lat = ArrayList<Long>()
            for (j in 0 until perBurst) {
                val text = samples[si % samples.size]; si++
                val t0 = SystemClock.elapsedRealtime()
                runner.score(text)
                lat.add(SystemClock.elapsedRealtime() - t0)
            }
            val sorted = lat.sorted()
            val p50 = sorted[sorted.size / 2].toDouble()
            val p95 = sorted[(sorted.size * 0.95).toInt().coerceAtMost(sorted.size - 1)].toDouble()
            allP50.add(p50)
            val jb = JSONObject()
                .put("burst", b)
                .put("p50_ms", p50).put("p95_ms", p95)
                .put("mean_ms", lat.average())
                .put("rss_mb", rssMb())
            burstArr.put(jb)
            Log.i(TAG, "burst $b p50=$p50 p95=$p95 rss=${rssMb()}")
        }
        val cold = JSONObject().put("model_load_ms", loadMs)
        val summary = JSONObject()
            .put("model_load_ms", loadMs)
            .put("peak_rss_mb", peakRss)
            .put("p50_mean_ms", allP50.average())
            .put("thermal_degradation_ratio", (allP50.last() - allP50.first()) / allP50.first())
        return JSONObject().put("bursts", burstArr).put("cold_start", cold).put("summary", summary)
    }

    private fun rssMb(): Double {
        return try {
            java.io.File("/proc/self/status").readLines()
                .firstOrNull { it.startsWith("VmRSS:") }
                ?.split(Regex("\\s+"))?.get(1)?.toDouble()?.div(1024.0) ?: 0.0
        } catch (t: Throwable) { 0.0 }
    }

    companion object {
        private const val TAG = "FrugalBench"
        @Volatile private var peakRss: Double = 0.0
    }
}
