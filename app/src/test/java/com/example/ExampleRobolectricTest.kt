package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.PaymentRepository
import com.example.data.ProviderAdapterRegistry
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
    assertEquals("ai-studio-android-aimclass-5a406eee-fe74-490a-ac8e-69f782ccc664", context.getString(R.string.firestore_database_id))
  }

  @Test
  fun `provider adapter registry reports configured firebase and missing placeholder secrets`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(context)
    }
    val statuses = ProviderAdapterRegistry.inspectClientStatuses(context)
    assertEquals(11, statuses.size)
    assertTrue(statuses.first { it.providerId == "firestore" }.clientConfigured)
    assertTrue(statuses.first { it.providerId == "app_check" }.clientConfigured)
    assertFalse(statuses.first { it.providerId == "razorpay" }.clientConfigured)
    assertFalse(PaymentRepository().isFullyConfigured())
  }
}
