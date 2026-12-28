package com.example.cycloneconnect

import android.os.Debug
import android.util.Log
import android.view.WindowManager
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.cycloneconnect.data.sos.DistilBertPriorityClassifier
import org.junit.Test
import kotlin.concurrent.thread

class ClassifierMemoryTest {
    @Test fun measureMemory() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            Thread.sleep(5000) // let the app settle
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val before = Debug.getPss()

            val running = java.util.concurrent.atomic.AtomicBoolean(true)
            var peak = before
            val sampler = thread {
                while (running.get()) {
                    peak = maxOf(peak, Debug.getPss())
                    Thread.sleep(20)
                }
            }

            val classifier = DistilBertPriorityClassifier(context)
            repeat(10) { classifier.classify("We are trapped on the roof and the water is rising") }
            running.set(false)
            sampler.join()
            val after = Debug.getPss()

            Log.i(
                "CycloneMem",
                "before=${before / 1024} MB, peak=${peak / 1024} MB, after=${after / 1024} MB"
            )
            InstrumentationRegistry.getInstrumentation().sendStatus(
                0,
                android.os.Bundle().apply {
                    putString(
                        "stream",
                        "\nbefore=${before / 1024} MB, peak=${peak / 1024} MB, after=${after / 1024} MB\n"
                    )
                }
            )
        }
    }
}