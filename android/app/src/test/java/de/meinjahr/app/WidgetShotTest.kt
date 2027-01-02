package de.meinjahr.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h880dp-xhdpi")
class WidgetShotTest {
    private val app get() = RuntimeEnvironment.getApplication()

    private fun shot(name: String, w: Int, h: Int, build: () -> RemoteViews) {
        Store.update(app) { AppData().addWater(LocalDate.now(), 3).toggleHabit(LocalDate.now(), 0) }
        val view = build().apply(app, FrameLayout(app))
        val d = app.resources.displayMetrics.density
        fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec((dp * d).toInt(), View.MeasureSpec.EXACTLY)
        view.measure(exact(w), exact(h))
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        val bitmap = Bitmap.createBitmap(view.measuredWidth, view.measuredHeight, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        java.io.File("build/shots").mkdirs()
        java.io.File("build/shots/widget_$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun water() = shot("water", 160, 80) { Widgets.water(app) }
    @Test fun sport() = shot("sport", 170, 180) { Widgets.sport(app) }
    @Test fun day() = shot("day", 340, 230) { Widgets.day(app) }
    @Test fun daySmallest() = shot("day_min", 250, 180) { Widgets.day(app) }
    @Test fun dayTall() = shot("day_tall", 340, 320) { Widgets.day(app) }
}
