package com.example

import com.example.util.UpiPaymentHelper
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun upiValidationAndResolution_workCorrectly() {
    assertTrue(UpiPaymentHelper.isValidUpiId("resincraft@okicici"))
    assertFalse(UpiPaymentHelper.isValidUpiId("invalid-upi"))
    assertTrue(UpiPaymentHelper.isValidPhoneOrUpiNumber("9876543210"))
    assertEquals("resincraft@okicici", UpiPaymentHelper.resolvePayeeVpa("resincraft@okicici", "9876543210"))
    assertEquals("9876543210@upi", UpiPaymentHelper.resolvePayeeVpa("", "9876543210"))
  }
}
