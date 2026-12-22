package com.youssef.mochimusic.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real device-side measurements on the emulator: cold and warm startup to the
 * first frame of the app's own UI. Nothing here runs on the JVM renderer.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun coldStartup() = rule.measureRepeated(
        packageName = TARGET,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        iterations = 5,
        startupMode = StartupMode.COLD,
    ) {
        pressHome()
        startActivityAndWait()
        // Wait for the app's own first screen, not just the activity.
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
            .wait(Until.hasObject(By.pkg(TARGET).depth(0)), 5_000)
    }

    @Test
    fun warmStartup() = rule.measureRepeated(
        packageName = TARGET,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        iterations = 5,
        startupMode = StartupMode.WARM,
    ) {
        pressHome()
        startActivityAndWait()
    }

    @Test
    fun scrollHomeJank() = rule.measureRepeated(
        packageName = TARGET,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        iterations = 5,
        startupMode = StartupMode.COLD,
    ) {
        pressHome()
        startActivityAndWait()
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.wait(Until.hasObject(By.pkg(TARGET).depth(0)), 5_000)
        repeat(3) {
            device.swipe(540, 1_600, 540, 400, 24)
            device.waitForIdle()
        }
    }

    @Test
    fun scrollLibraryJank() = rule.measureRepeated(
        packageName = TARGET,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        iterations = 5,
        startupMode = StartupMode.COLD,
    ) {
        pressHome()
        startActivityAndWait()
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.wait(Until.hasObject(By.pkg(TARGET).depth(0)), 5_000)
        // Library is the third tab; tap it by its accessibility label.
        device.findObject(By.text(LIBRARY_LABEL))?.click()
        device.waitForIdle()
        repeat(3) {
            device.swipe(540, 1_600, 540, 400, 24)
            device.waitForIdle()
        }
    }

    @Test
    fun tabSwitch() = rule.measureRepeated(
        packageName = TARGET,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        iterations = 5,
        startupMode = StartupMode.COLD,
    ) {
        pressHome()
        startActivityAndWait()
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.wait(Until.hasObject(By.pkg(TARGET).depth(0)), 5_000)
        device.findObject(By.text(LIBRARY_LABEL))?.click()
        device.wait(Until.hasObject(By.text(LIBRARY_TITLE)), 2_000)
        device.findObject(By.text(HOME_LABEL))?.click()
        device.waitForIdle()
    }

    @Test
    fun nowPlayingOpen() = rule.measureRepeated(
        packageName = TARGET,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        iterations = 5,
        startupMode = StartupMode.COLD,
    ) {
        pressHome()
        startActivityAndWait()
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.wait(Until.hasObject(By.pkg(TARGET).depth(0)), 5_000)
        device.findObject(By.text(FIRST_TRACK))?.click()
        device.wait(Until.hasObject(By.text(PLAYING_FROM)), 3_000)
    }

    private companion object {
        const val TARGET = "com.youssef.mochimusic"
        const val HOME_LABEL = "الرئيسية"
        const val LIBRARY_LABEL = "المكتبة"
        const val LIBRARY_TITLE = "مكتبتك"
        const val FIRST_TRACK = "Nocturne in Blue"
        const val PLAYING_FROM = "يُشغَّل من"
    }
}
