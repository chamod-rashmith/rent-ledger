package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric Android resource resolution sanity test suite.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  /**
   * **What is tested:** Android string resource resolution for `R.string.app_name` under
   * Robolectric.
   *
   * **How it is tested:** Retrieves the Robolectric application [Context] via
   * [ApplicationProvider.getApplicationContext] and resolves `R.string.app_name`.
   *
   * **Expected result:** `R.string.app_name` resolves cleanly to `"RentLedger"` (non-blank).
   */
  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
    org.junit.Assert.assertEquals("RentLedger", appName)
  }
}
