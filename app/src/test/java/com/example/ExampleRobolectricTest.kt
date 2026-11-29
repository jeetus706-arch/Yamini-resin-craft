package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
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
    assertEquals("ResinCraft", appName)
  }

  @Test
  fun `upi deep link includes seller vpa and amount`() {
    val uri = com.example.util.UpiPaymentHelper.buildUpiPayUri(
      payeeVpa = "resincraft@okicici",
      payeeName = "ResinCraft Studio",
      amountInr = 1499.0,
      transactionNote = "Ocean Tray",
      transactionRefId = "RC1234"
    )
    assertEquals("upi", uri.scheme)
    assertEquals("pay", uri.authority)
    assertEquals("resincraft@okicici", uri.getQueryParameter("pa"))
    assertEquals("1499.00", uri.getQueryParameter("am"))
    assertEquals("INR", uri.getQueryParameter("cu"))
  }
}
