package com.shilapi.xcertplay

import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.LinearLayout
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers

/** One native-graphics sandbox for Connection Setup screenshots, separate from the behaviour tests. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ConnectionSetupScreenshotsTest {
    private data class Case(val filename: String, val widthDp: Int, val languageTag: String)

    @Test
    fun connectionSetupFitsLargeFontsInCompactFullAndRtlLayouts() {
        val activity = Robolectric.buildActivity(DiPlayActivity::class.java).get()
        // Match mobile's manifest; this library's test manifest does not declare RTL support.
        activity.applicationInfo.flags = activity.applicationInfo.flags or ApplicationInfo.FLAG_SUPPORTS_RTL
        activity.setTheme(android.R.style.Theme_Material_NoActionBar)
        ReflectionHelpers.setField(activity, "page", "connection")
        val method = DiPlayActivity::class.java.getDeclaredMethod("connectionSetup", LinearLayout::class.java)
            .apply { isAccessible = true }
        val dir = File("build/reports/connection-setup-ui").apply { mkdirs() }
        try {
            for (case in listOf(
                Case("compact_setup.png", 320, "en-US"),
                Case("full_setup_large_font.png", 960, "en-US"),
                Case("arabic_rtl_setup.png", 320, "ar-SA"),
            )) {
                val locale = Locale.forLanguageTag(case.languageTag)
                val configuration = Configuration(activity.resources.configuration).apply {
                    screenWidthDp = case.widthDp
                    fontScale = 1.5f
                    densityDpi = 320
                    setLocale(locale)
                    setLayoutDirection(locale)
                }
                @Suppress("DEPRECATION")
                activity.resources.updateConfiguration(configuration, activity.resources.displayMetrics)
                val content = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutDirection = configuration.layoutDirection
                }
                method.invoke(activity, content)
                val widthPx = (case.widthDp * activity.resources.displayMetrics.density).toInt()
                content.measure(
                    View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                )
                content.layout(0, 0, widthPx, content.measuredHeight)
                val bitmap = Bitmap.createBitmap(
                    content.width.coerceAtLeast(100),
                    content.height.coerceAtLeast(100),
                    Bitmap.Config.ARGB_8888,
                )
                val outputFile = File(dir, case.filename)
                try {
                    val canvas = Canvas(bitmap)
                    canvas.drawColor(DiPlayPalette.DARK.background)
                    content.draw(canvas)
                    FileOutputStream(outputFile).use { stream ->
                        assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
                    }
                } finally {
                    bitmap.recycle()
                }
                assertTrue("${case.filename} should exist and be non-empty", outputFile.exists() && outputFile.length() > 0L)
            }
        } finally {
            activity.finish()
        }
    }
}
