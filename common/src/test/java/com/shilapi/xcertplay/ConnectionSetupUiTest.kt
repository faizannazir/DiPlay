package com.shilapi.xcertplay

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import com.shilapi.xcertplay.host.R
import com.shilapi.xcertplay.orchestration.WirelessHotspotMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowContextImpl
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], qualifiers = "en", manifest = Config.NONE)
class ConnectionSetupUiTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val activities = mutableListOf<DiPlayActivity>()

    @Before
    fun setUp() {
        for (name in listOf("xcertplay_airplay", "diplay_car_hotspot", "diplay")) {
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
        }
        CarPlayBackgroundSession.clear()
    }

    @After
    fun tearDown() {
        activities.forEach { it.finish() }
        activities.clear()
        CarPlayBackgroundSession.clear()
    }

    private fun openSetup(): DiPlayActivity {
        val intent = Intent(context, DiPlayActivity::class.java).putExtra("page", "connection")
        return Robolectric.buildActivity(DiPlayActivity::class.java, intent)
            .setup()
            .get()
            .also { activities.add(it) }
    }

    private fun descendants(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                yieldAll(descendants(view.getChildAt(index)))
            }
        }
    }

    private fun texts(screen: DiPlayActivity): List<String> =
        descendants(screen.window.decorView).filterIsInstance<TextView>().map { it.text.toString() }.toList()

    private fun buttons(screen: DiPlayActivity): List<Button> =
        descendants(screen.window.decorView).filterIsInstance<Button>().toList()

    @Test
    fun selectingConnectionMethodUpdatesPersistenceAndRefreshesGuidedSteps() {
        val screen = openSetup()

        assertTrue(AirPlayPersistence.loadWirelessEnabled(context))
        assertEquals(WirelessHotspotMode.MANUAL, AirPlayPersistence.loadWirelessHotspotMode(context))

        val usbBtn = buttons(screen).single {
            it.text.toString().contains(screen.getString(R.string.settings_usb_connection_method))
        }
        usbBtn.performClick()
        shadowOf(Looper.getMainLooper()).idle()

        assertFalse(AirPlayPersistence.loadWirelessEnabled(context))
        assertTrue(texts(screen).any { it.contains(screen.getString(R.string.review_app_permissions)) })
        assertTrue(buttons(screen).any { it.text.toString() == screen.getString(R.string.connect_with_usb) })

        val p2pBtn = buttons(screen).single {
            it.text.toString().contains(screen.getString(R.string.wifi_direct))
        }
        p2pBtn.performClick()
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(AirPlayPersistence.loadWirelessEnabled(context))
        assertEquals(WirelessHotspotMode.WIFI_P2P, AirPlayPersistence.loadWirelessHotspotMode(context))
        assertTrue(buttons(screen).any { it.text.toString() == screen.getString(R.string.connect_phone) })
    }

    @Test
    fun unavailableWifiDirectDisablesTileAndShowsUnsupportedGuidance() {
        AirPlayPersistence.saveWirelessEnabled(context, true)
        AirPlayPersistence.saveWirelessHotspotMode(context, WirelessHotspotMode.WIFI_P2P)
        val screen = openSetup()
        Shadow.extract<ShadowContextImpl>(screen.baseContext).removeSystemService(Context.WIFI_P2P_SERVICE)
        ReflectionHelpers.callInstanceMethod<Unit>(screen, "render")
        shadowOf(Looper.getMainLooper()).idle()

        val unavailableLabel = "${screen.getString(R.string.wifi_direct)} · ${screen.getString(R.string.settings_wifi_direct_unavailable)}"
        val p2pBtn = buttons(screen).single { it.text.toString().contains(unavailableLabel) }
        assertFalse(p2pBtn.isEnabled)
        assertTrue(texts(screen).contains(screen.getString(R.string.this_head_unit_does_not_support_wi_fi_direct)))
        assertTrue(texts(screen).contains(screen.getString(R.string.settings_wifi_direct_unsupported_help)))
    }

    @Test
    fun hotspotCredentialsMissingVsSavedStateAndPasswordIsHidden() {
        val missingScreen = openSetup()
        val shownMissing = texts(missingScreen)
        assertTrue(
            shownMissing.toString(),
            missingScreen.getString(R.string.finish_setup_save_your_hotspot_details_to_use_this_mode) in shownMissing,
        )

        AirPlayPersistence.saveManualHotspotSsid(context, "CarHotspot5G")
        AirPlayPersistence.saveManualHotspotPassphrase(context, "SecretPass123")

        val savedScreen = openSetup()
        val shownSaved = texts(savedScreen)
        assertTrue(shownSaved.toString(), shownSaved.any { it.contains("CarHotspot5G") })
        assertTrue(
            shownSaved.toString(),
            shownSaved.any { it.startsWith(savedScreen.getString(R.string.edit_saved_hotspot_prefix)) },
        )
        assertFalse(shownSaved.toString(), shownSaved.any { it.contains("SecretPass123") })
    }

    @Test
    fun credentialValidationErrorsPreventSavingInDialog() {
        val screen = openSetup()
        val editBtn = buttons(screen).first {
            it.text.toString().contains(screen.getString(R.string.save_hotspot_details_and_use_this_mode))
        }
        editBtn.performClick()
        shadowOf(Looper.getMainLooper()).idle()

        val dialog = ShadowAlertDialog.getLatestAlertDialog()
        val inputs = descendants(dialog.window!!.decorView).filterIsInstance<EditText>().toList()

        inputs[0].setText("MyCarHotspot")
        inputs[1].setText("123")
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(dialog.isShowing)

        inputs[1].setText("12345678")
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()

        assertFalse(dialog.isShowing)
        assertEquals("MyCarHotspot", AirPlayPersistence.loadManualHotspotSsid(context))
        assertEquals("12345678", AirPlayPersistence.loadManualHotspotPassphrase(context))
    }

    @Test
    fun connectionStatusAndPrimaryButtonReflectUsbVsWirelessMode() {
        DiPlayPreferences.savePhone(context, "11:22:33:44:55:66", "Driver iPhone")
        AirPlayPersistence.saveWirelessEnabled(context, true)
        val wirelessScreen = openSetup()
        // Unit tests run without bundled offline-mfi assets, so DiPlayBootstrap sets setupError.
        assertTrue(texts(wirelessScreen).contains(wirelessScreen.getString(R.string.setup_needs_attention)))
        assertFalse(buttons(wirelessScreen).single { it.text.toString() == wirelessScreen.getString(R.string.connect_phone) }.isEnabled)

        ReflectionHelpers.setField(wirelessScreen, "setupError", null)
        ReflectionHelpers.callInstanceMethod<Unit>(wirelessScreen, "render")
        shadowOf(Looper.getMainLooper()).idle()
        val expectedReady = "${wirelessScreen.getString(R.string.status_ready_for_prefix)}Driver iPhone"
        assertTrue(texts(wirelessScreen).contains(expectedReady))
        assertTrue(buttons(wirelessScreen).single { it.text.toString() == wirelessScreen.getString(R.string.connect_phone) }.isEnabled)

        AirPlayPersistence.saveWirelessEnabled(context, false)
        val usbScreen = openSetup()
        ReflectionHelpers.setField(usbScreen, "setupError", null)
        ReflectionHelpers.callInstanceMethod<Unit>(usbScreen, "render")
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(texts(usbScreen).contains(usbScreen.getString(R.string.ready_when_you_are)))
        assertTrue(buttons(usbScreen).single { it.text.toString() == usbScreen.getString(R.string.connect_with_usb) }.isEnabled)
    }

    @Test
    fun backNavigationReturnsToPreviousPage() {
        val screen = openSetup()
        val backBtn = buttons(screen).single { it.text.toString() == screen.getString(R.string.back) }
        backBtn.performClick()
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals("home", ReflectionHelpers.getField<String>(screen, "page"))
    }
}
