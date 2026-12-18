package com.example

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.TripStage
import com.example.data.local.EventKind
import com.example.data.local.ImportEntryType
import com.example.data.local.TransitSubtype
import com.example.data.local.TripDatabase
import com.example.data.local.TripEventEntity
import com.example.logic.StageSuggestionLogic
import com.example.qr.DummyQrPattern
import com.example.qr.QrBitmapRenderer
import com.example.widget.TripAppWidgetReceiver
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun appNameAndVersionCodeMatchReleaseTwo() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("TripWidget Prototype", appName)

        val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }
        assertEquals(2L, versionCode)
    }

    @Test
    fun manifestHasNoInternetPermissionAndRegistersWidgetReceiver() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val permissions = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertFalse("INTERNET permission must not be present", Manifest.permission.INTERNET in permissions)
        assertFalse("ACCESS_NETWORK_STATE must not be present", Manifest.permission.ACCESS_NETWORK_STATE in permissions)
        assertTrue("CAMERA permission should be declared for QR scanning", Manifest.permission.CAMERA in permissions)

        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setPackage(context.packageName)
        val receivers = context.packageManager.queryBroadcastReceivers(intent, 0)
        val matched = receivers.any { it.activityInfo.name == TripAppWidgetReceiver::class.java.name }
        assertTrue("TripAppWidgetReceiver must be registered for ACTION_APPWIDGET_UPDATE", matched)
    }

    @Test
    fun timeSuggestionCoversAllFiveStagesAndManualOverrides() {
        assertEquals(TripStage.PRE_TRIP, StageSuggestionLogic.suggestForTime(3).stage)
        assertEquals(TripStage.AIRPORT, StageSuggestionLogic.suggestForTime(8).stage)
        assertEquals(TripStage.POST_ARRIVAL, StageSuggestionLogic.suggestForTime(13).stage)
        assertEquals(TripStage.PRE_MEETING, StageSuggestionLogic.suggestForTime(16).stage)
        assertEquals(TripStage.RETURN_TRIP, StageSuggestionLogic.suggestForTime(20).stage)

        val suggestion = StageSuggestionLogic.suggestForTime(8)
        assertEquals(
            TripStage.RETURN_TRIP,
            StageSuggestionLogic.resolveActiveStage(TripStage.RETURN_TRIP, suggestion),
        )
    }

    @Test
    fun qrRenderersGenerateBitmapsOffline() {
        val dummyBitmap = DummyQrPattern.renderBitmap(TripStage.AIRPORT, sizePx = 120)
        assertNotNull(dummyBitmap)
        assertEquals(120, dummyBitmap.width)

        val realQrBitmap = QrBitmapRenderer.renderPayloadBitmap(
            payload = "M1SAMPLE/TARO        EZZZ999 HNDCTSSM 0012 355Y014A0042 100",
            sizePx = 160,
        )
        assertNotNull(realQrBitmap)
        assertEquals(160, realQrBitmap!!.width)
    }

    @Test
    fun roomLocalDatabaseStoresAndReadsImportedEvents() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TripDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.tripEventDao()
            val entity = TripEventEntity(
                kind = EventKind.TRANSIT.name,
                transitSubtype = TransitSubtype.FLIGHT.name,
                title = "SM12 HND→CTS",
                carrierOrLine = "SM12",
                eventDate = "2026-12-21",
                startTime = "09:30",
                endTime = "",
                checkInTime = "",
                checkOutTime = "",
                origin = "HND",
                destination = "CTS",
                bookingReference = "ZZZ999",
                seat = "14A",
                gate = "",
                qrPayload = "M1SAMPLE/TARO        EZZZ999 HNDCTSSM 0012 355Y014A0042 100",
                qrFormat = "IATA_BCBP",
                journeyGroupId = null,
                transferPoint = "",
                transferWaitMinutes = null,
                sourceType = ImportEntryType.QR_CAMERA.name,
                rawExtractedText = "",
                notes = "",
            )
            val id = dao.insert(entity)
            val loaded = dao.getById(id)
            assertNotNull(loaded)
            assertEquals("ZZZ999", loaded!!.bookingReference)
            assertEquals("IATA_BCBP", loaded.qrFormat)
        } finally {
            db.close()
        }
    }
}
