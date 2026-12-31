package com.harelco.kesher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.TabTemplate
import androidx.car.app.model.Template
import androidx.car.app.testing.TestCarContext
import com.harelco.kesher.car.CarAllFavoritesScreen
import com.harelco.kesher.car.CarData
import com.harelco.kesher.car.CarFavoritesScreen
import com.harelco.kesher.car.CarFilterScreen
import com.harelco.kesher.car.CarLetterContactsScreen
import com.harelco.kesher.car.CarLettersScreen
import com.harelco.kesher.car.CarMainScreen
import com.harelco.kesher.car.CarRecentsScreen
import com.harelco.kesher.car.CarSearchScreen
import com.harelco.kesher.data.CallEntry
import com.harelco.kesher.data.Contact
import com.harelco.kesher.data.PhoneNumber
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Draws the templates the app sends to the car into PNGs, so the layout can be looked at
 * without a head unit. This is an APPROXIMATION of a host: it lays out the template model
 * (header, rows, tiles, tab bar) the way Android Auto does, but the colours, fonts and exact
 * metrics are ours, not the host's. It is for catching overflow, tile counts, truncation and
 * dead-end screens - not for judging the host's own styling.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CarPreviewRenderTest {

    private val carContext = TestCarContext.createCarContext(
        androidx.test.core.app.ApplicationProvider.getApplicationContext()
    )

    private val outDir = File("build/reports/car-preview")

    private val w = 1280
    private val h = 720

    private val bg = Color.parseColor("#101418")
    private val headerBg = Color.parseColor("#1B1F24")
    private val textColor = Color.parseColor("#F2F3F5")
    private val subColor = Color.parseColor("#A8AFB8")
    private val accent = Color.parseColor("#7FB2FF")
    private val tileBg = Color.parseColor("#232A31")

    private fun paint(size: Float, color: Int, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun contact(id: Long, name: String, number: String, label: String = "נייד") = Contact(
        id = id, lookupKey = "k$id", name = name, photoUri = null, starred = true,
        numbers = listOf(PhoneNumber(number, number, label)),
    )

    @Before
    fun seed() {
        val dana = contact(1, "דנה כהן", "0521234567")
        val avi = contact(2, "אבי מזרחי", "0537778899")
        val maya = contact(3, "Maya Ben David", "0584443322")
        val yossi = contact(4, "יוסי לוי", "054-9876543", "עבודה")
        val noa = contact(5, "נועה בר", "050-5551234")
        val eran = contact(6, "ערן שגב", "052-3334455", "חברים")
        val tamar = contact(7, "תמר אזולאי", "054-2223344")
        val alex = contact(8, "Alex Katz", "058-4443322")
        CarData.contacts = listOf(dana, avi, maya, yossi, noa, eran, tamar, alex)
        CarData.byId = CarData.contacts.associateBy { it.id }
        CarData.buildLetters(CarData.contacts)
        CarData.favorites = listOf(avi, dana, maya, yossi, noa, eran, tamar, alex)
        CarData.labels = mapOf(1L to setOf("עבודה"), 2L to setOf("חברים"))
        CarData.labelOrder = listOf("עבודה", "אישי", "חברים")
        CarData.selectedLabel = null
        CarData.recents = listOf(
            CallEntry(1, "0521234567", "0521234567", "דנה כהן", 1, System.currentTimeMillis(), 42, 1),
            CallEntry(2, "0537778899", "0537778899", "אבי מזרחי", 3, System.currentTimeMillis() - 3_600_000, 0, 2),
        )
        CarData.loaded = true
    }

    @Test
    fun renderEveryCarScreen() {
        outDir.mkdirs()
        val screens = mapOf(
            "01-tabs-favorites" to CarMainScreen(carContext).onGetTemplate(),
            "02-favorites-screen" to CarFavoritesScreen(carContext).onGetTemplate(),
            "03-all-favorites" to CarAllFavoritesScreen(carContext).onGetTemplate(),
            "04-recents" to CarRecentsScreen(carContext).onGetTemplate(),
            "05-letters" to CarLettersScreen(carContext).onGetTemplate(),
            "06-letter-contacts" to CarLetterContactsScreen(carContext, "ד").onGetTemplate(),
            "07-filter" to CarFilterScreen(carContext).onGetTemplate(),
            "08-search" to CarSearchScreen(carContext).onGetTemplate(),
        )
        for ((name, template) in screens) render(template, name)
        println("car previews written to ${outDir.absolutePath}")
    }

    private fun render(template: Template, name: String) {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(bg)

        var contentTop = 0
        var contentBottom = h

        if (template is TabTemplate) {
            val inner = template.tabContents?.template
            drawHeader(canvas, title = null, hasBack = false)
            contentTop = 96
            contentBottom = h - 88
            drawTabBar(canvas, template)
            inner?.let { drawContent(canvas, it, contentTop, contentBottom) }
        } else {
            val title = when (template) {
                is ListTemplate -> template.header?.title?.toString()
                is GridTemplate -> template.header?.title?.toString()
                is SearchTemplate -> null
                else -> null
            }
            val hasBack = when (template) {
                is ListTemplate -> template.header?.startHeaderAction != null
                is GridTemplate -> template.headerAction != null
                is SearchTemplate -> template.headerAction != null
                else -> false
            }
            drawHeader(canvas, title, hasBack)
            contentTop = 96
            if (template is SearchTemplate) {
                drawSearchField(canvas, template.searchHint ?: "", contentTop + 16)
                contentTop += 108
            }
            drawContent(canvas, template, contentTop, contentBottom)
        }

        // Icon actions sit on a strip above the tab bar, the way a host draws them.
        val stripSource = if (template is TabTemplate) template.tabContents?.template else template
        val strip = when (stripSource) {
            is ListTemplate -> stripSource.actionStrip
            is GridTemplate -> stripSource.actionStrip
            is SearchTemplate -> stripSource.actionStrip
            else -> null
        }
        strip?.actions?.forEachIndexed { index, action ->
            val cx = w - 70f - index * 96f
            val cy = (if (template is TabTemplate) h - 130f else h - 60f)
            canvas.drawCircle(cx, cy, 34f, Paint().apply { color = tileBg })
            val glyph = if (action.title != null) "T" else "⚙"
            canvas.drawText(glyph, cx - 10f, cy + 10f, paint(28f, accent))
        }

        val file = File(outDir, "$name.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("wrote ${file.name}")
    }

    private fun drawHeader(canvas: Canvas, title: String?, hasBack: Boolean) {
        canvas.drawRect(0f, 0f, w.toFloat(), 96f, Paint().apply { color = headerBg })
        if (hasBack) {
            val p = paint(44f, textColor, bold = true)
            canvas.drawText("‹", 40f, 64f, p)
        }
        title?.let { canvas.drawText(it, 110f, 62f, paint(34f, textColor, bold = true)) }
    }

    private fun drawSearchField(canvas: Canvas, hint: String, top: Int) {
        val rect = RectF(48f, top.toFloat(), w - 48f, top + 76f)
        canvas.drawRoundRect(rect, 38f, 38f, Paint().apply { color = tileBg })
        canvas.drawText("⌕", 80f, top + 52f, paint(32f, subColor))
        canvas.drawText(hint, 130f, top + 50f, paint(28f, subColor))
    }

    private fun drawTabBar(canvas: Canvas, template: TabTemplate) {
        val top = h - 88f
        canvas.drawRect(0f, top, w.toFloat(), h.toFloat(), Paint().apply { color = headerBg })
        val tabs = template.tabs
        if (tabs.isEmpty()) return
        val slot = w.toFloat() / tabs.size
        tabs.forEachIndexed { index, tab ->
            val active = tab.contentId == template.activeTabContentId
            val cx = slot * index + slot / 2
            canvas.drawCircle(cx, top + 30f, 6f, Paint().apply { color = if (active) accent else subColor })
            val p = paint(24f, if (active) accent else subColor)
            val label = tab.title?.toString() ?: ""
            canvas.drawText(label, cx - p.measureText(label) / 2, top + 72f, p)
        }
    }

    private fun drawContent(canvas: Canvas, template: Template, top: Int, bottom: Int) {
        when (template) {
            is ListTemplate -> drawRows(canvas, template.singleList?.items.orEmpty(), top, bottom)
            is GridTemplate -> drawGrid(canvas, template.singleList?.items.orEmpty(), top, bottom)
            is SearchTemplate -> drawRows(canvas, template.itemList?.items.orEmpty(), top, bottom)
            else -> canvas.drawText(
                "template: ${template::class.java.simpleName}",
                60f, top + 60f, paint(28f, subColor),
            )
        }
    }

    private fun drawRows(canvas: Canvas, items: List<Any>, top: Int, bottom: Int) {
        var y = top + 20
        for (item in items) {
            if (y + 92 > bottom) break
            if (item !is Row) continue
            val title = item.title?.toString().orEmpty()
            val sub = item.texts.joinToString(" · ") { it.toString() }
            canvas.drawCircle(72f, y + 42f, 30f, Paint().apply { color = tileBg })
            canvas.drawText(
                title.take(1), 72f - paint(26f, accent).measureText(title.take(1)) / 2, y + 52f, paint(26f, accent),
            )
            canvas.drawText(title, 130f, y + 40f, paint(30f, textColor))
            if (sub.isNotEmpty()) canvas.drawText(sub, 130f, y + 72f, paint(22f, subColor))
            y += 96
        }
    }

    private fun drawGrid(canvas: Canvas, items: List<Any>, top: Int, bottom: Int) {
        val columns = 3
        val gap = 24f
        val margin = 40f
        val tileW = (w - 2 * margin - (columns - 1) * gap) / columns
        val tileH = 200f
        var index = 0
        for (item in items) {
            if (item !is GridItem) continue
            val col = index % columns
            val row = index / columns
            val x = margin + col * (tileW + gap)
            val y = top + 16 + row * (tileH + gap)
            if (y + tileH > bottom) break
            canvas.drawRoundRect(RectF(x, y, x + tileW, y + tileH), 20f, 20f, Paint().apply { color = tileBg })
            val title = item.title?.toString().orEmpty()
            canvas.drawCircle(x + tileW / 2, y + 74f, 44f, Paint().apply { color = Color.parseColor("#2E3742") })
            val p = paint(26f, textColor)
            canvas.drawText(title, x + tileW / 2 - p.measureText(title) / 2, y + 156f, p)
            val sub = item.text?.toString().orEmpty()
            if (sub.isNotEmpty()) {
                val sp = paint(20f, subColor)
                canvas.drawText(sub, x + tileW / 2 - sp.measureText(sub) / 2, y + 182f, sp)
            }
            index++
        }
    }
}
