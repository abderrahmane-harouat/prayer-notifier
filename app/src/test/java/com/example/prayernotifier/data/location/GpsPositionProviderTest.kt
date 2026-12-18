package com.example.prayernotifier.data.location

import android.Manifest
import android.location.LocationManager
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GpsPositionProviderTest {

    private val provider = GpsPositionProvider(ApplicationProvider.getApplicationContext())

    @Test
    fun `no permission reports PermissionMissing`() = runTest {
        assertEquals(PositionOutcome.PermissionMissing, provider.currentFix())
    }

    @Test
    fun `granted permission but GPS off reports ServiceDisabled`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        val manager = app.getSystemService(LocationManager::class.java)
        Shadows.shadowOf(manager).setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        assertEquals(PositionOutcome.ServiceDisabled, provider.currentFix())
    }
}
