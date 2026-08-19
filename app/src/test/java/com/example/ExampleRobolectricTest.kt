package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.QualityLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("NetPulse", appName)
    }

    @Test
    fun `launch MainActivity successfully`() {
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNotNull(controller.get())
    }

    @Test
    fun `quality level classification check`() {
        assertEquals("Excellent", QualityLevel.EXCELLENT.label)
        assertEquals("Good", QualityLevel.GOOD.label)
        assertEquals("Fair", QualityLevel.FAIR.label)
        assertEquals("Poor", QualityLevel.POOR.label)
        assertEquals("Offline", QualityLevel.OFFLINE.label)
    }
}
