package com.safemode.safekeepingforxc2

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.safemode.safekeepingforxc2.ui.util.openLink
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OpenLinkTest {

    @Test
    fun aDeviceWithNoBrowserDoesNotCrash() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val tried = mutableListOf<String?>()
        val context = object : ContextWrapper(instrumentation.targetContext) {
            override fun startActivity(intent: Intent) {
                tried += intent.dataString
                throw ActivityNotFoundException()
            }
        }
        instrumentation.runOnMainSync { openLink(context, "https://example.com/") }
        assertEquals(listOf("https://example.com/"), tried)
    }
}
