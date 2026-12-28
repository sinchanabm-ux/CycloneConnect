package com.example.cycloneconnect

import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.cycloneconnect.data.sos.DistilBertPriorityClassifier
import org.junit.Test

class ClassifierLatencyTest {
    @Test fun measureLatency() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val classifier = DistilBertPriorityClassifier(context)

            fun timeMs(label: String): Double {
                val start = SystemClock.elapsedRealtimeNanos()
                classifier.classify("We are trapped on the roof and the water is rising")
                val ms = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
                Log.i("CyclonePerf", "$label: $ms ms")
                return ms
            }

            Log.i("CyclonePerf", "loading model")
            timeMs("first, including load")
            val runs = List(20) { timeMs("run ${it + 1}") }.sorted()
            Log.i("CyclonePerf", "median=${(runs[9] + runs[10]) / 2} ms, p95=${runs[18]} ms")
        }
    }
}