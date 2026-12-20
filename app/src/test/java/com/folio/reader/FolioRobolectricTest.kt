package com.folio.reader

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FolioRobolectricTest {

    @Test
    fun `app name resource matches Folio`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Folio", context.getString(R.string.app_name))
    }
}
