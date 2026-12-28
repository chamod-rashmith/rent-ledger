package com.example

import org.junit.Assert.*
import org.junit.Test

/**
 * Baseline JVM unit-test harness sanity check.
 */
class ExampleUnitTest {
  /**
   * **What is tested:** Local JVM JUnit 4 test runner execution sanity.
   *
   * **How it is tested:** Evaluates a trivial deterministic integer addition (`2 + 2`) on the host
   * JVM without Android framework dependencies.
   *
   * **Expected result:** `2 + 2` equals `4`, confirming the JUnit 4 unit-test pipeline executes.
   */
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }
}
