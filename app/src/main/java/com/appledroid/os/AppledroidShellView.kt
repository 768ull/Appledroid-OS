package com.appledroid.os

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ArrayAdapter
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.EditorInfo
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import android.graphics.PointF
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

private enum class ShellScreen { HOME, DRAWER, FAVORITES, FOLDER, CONTROL, SETTINGS, ABOUT }
private data class ShellFolder(val id: String, var name: String, val actions: MutableList<String>, var x: Float, var top: Float)
private data class ShellApp(
    val title: String, val symbol: String, val startColor: Int,
    val endColor: Int, val action: String
)

class AppledroidShellView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private var screen = ShellScreen.HOME
    private var designScale = 1f
    private var offsetX = 0f
    private var offsetY = 0f
    private var downX = 0f
    private var downY = 0f
    private var darkMode = true
    private var focusMode = false
    private var brightness = 0.82f
    private val preferences: SharedPreferences = context.getSharedPreferences("appledroid_launcher", Context.MODE_PRIVATE)
    private val homePositions = linkedMapOf(
        "phone" to PointF(62f, 428f), "messages" to PointF(152f, 428f),
        "photos" to PointF(241f, 428f), "camera" to PointF(331f, 428f),
        "music" to PointF(62f, 541f), "files" to PointF(152f, 541f),
        "settings" to PointF(241f, 541f), "browser" to PointF(331f, 541f)
    )
    private val folders = mutableListOf<ShellFolder>()
    private val favorites = linkedSetOf("phone", "messages", "photos", "camera")
    private var openFolderId: String? = null
    private var pressedAction: String? = null
    private var pressedFolderId: String? = null
    private var pressedSource: ShellScreen? = null
    private var draggingAction: String? = null
    private var dragX = 0f
    private var dragY = 0f

    private val apps = listOf(
        ShellApp("Telefone", "✆", Color.rgb(30,196,132), Color.rgb(14,126,112), "phone"),
        ShellApp("Mensagens", "•••", Color.rgb(57,167,255), Color.rgb(48,94,220), "messages"),
        ShellApp("Fotos", "◉", Color.rgb(255,145,92), Color.rgb(218,75,126), "photos"),
        ShellApp("Câmera", "◎", Color.rgb(117,130,255), Color.rgb(74,74,184), "camera"),
        ShellApp("Música", "♫", Color.rgb(255,102,154), Color.rgb(163,68,202), "music"),
        ShellApp("Arquivos", "▤", Color.rgb(72,188,235), Color.rgb(35,111,183), "files"),
        ShellApp("Ajustes", "⚙", Color.rgb(125,145,171), Color.rgb(61,78,110), "settings"),
        ShellApp("Navegador", "◎", Color.rgb(38,190,216), Color.rgb(43,102,210), "browser"),
        ShellApp("Calendário", "▦", Color.rgb(255,105,105), Color.rgb(200,59,94), "calendar"),
        ShellApp("Sobre", "A", Color.rgb(89,170,255), Color.rgb(89,102,222), "about")
    )
    private val dateFormatter = SimpleDateFormat("EEEE, d 'de' MMMM", Locale("pt", "BR"))
    private val timeFormatter = SimpleDateFormat("HH:mm", Locale("pt", "BR"))

    init { loadLayout() }

    private fun c(hex: String) = Color.parseColor(hex)

    private fun rounded(
        canvas: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float,
        color: Int, stroke: Int? = null, strokeWidth: Float = 1f
    ) {
        ink.shader = null
        ink.style = Paint.Style.FILL
        ink.color = color
        canvas.drawRoundRect(l, t, r, b, radius, radius, ink)
        if (stroke != null) {
            ink.color = stroke
            ink.style = Paint.Style.STROKE
            ink.strokeWidth = strokeWidth
            canvas.drawRoundRect(l, t, r, b, radius, radius, ink)
            ink.style = Paint.Style.FILL
        }
    }

    private fun label(
        canvas: Canvas, value: String, x: Float, y: Float, size: Float,
        color: Int, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT
    ) {
        ink.shader = null
        ink.style = Paint.Style.FILL
        ink.color = color
        ink.textSize = size
        ink.textAlign = align
        ink.typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        canvas.drawText(value, x, y, ink)
    }

    private fun centerLabel(
        canvas: Canvas, value: String, x: Float, y: Float, size: Float,
        color: Int, bold: Boolean = false
    ) = label(canvas, value, x, y, size, color, bold, Paint.Align.CENTER)

    private fun drawBackdrop(canvas: Canvas) {
        val top = if (darkMode) c("#08132D") else c("#EAF2FF")
        val bottom = if (darkMode) c("#111C3D") else c("#D7E6FF")
        ink.shader = LinearGradient(0f, 0f, 0f, 873f, top, bottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, 393f, 873f, ink)
        ink.shader = RadialGradient(316f, 118f, 270f,
            intArrayOf(if (darkMode) c("#653F9D") else c("#B8C8FF"), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP)
        canvas.drawCircle(316f, 118f, 270f, ink)
        ink.shader = RadialGradient(22f, 560f, 245f,
            intArrayOf(if (darkMode) c("#174D79") else c("#B5E8F4"), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP)
        canvas.drawCircle(22f, 560f, 245f, ink)
        ink.shader = null
    }

    private fun glass(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float = 24f) {
        rounded(canvas, l, t, r, b, radius,
            if (darkMode) c("#20FFFFFF") else c("#CFFFFFFF"),
            if (darkMode) c("#35FFFFFF") else c("#B5FFFFFF"))
    }

    private fun drawSearchGlyph(canvas: Canvas, x: Float, y: Float, color: Int) {
        ink.shader = null
        ink.color = color
        ink.style = Paint.Style.STROKE
        ink.strokeWidth = 2.2f
        canvas.drawCircle(x, y, 7f, ink)
        ink.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(x+5f, y+5f, x+11f, y+11f, ink)
        ink.style = Paint.Style.FILL
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()
    private fun appFor(action: String?): ShellApp? = apps.firstOrNull { it.action == action }

    private fun loadLayout() {
        favorites.clear()
        favorites.addAll(preferences.getStringSet("favorites", setOf("phone","messages","photos","camera")) ?: emptySet())
        try {
            val root = JSONObject(preferences.getString("layout", "{}") ?: "{}")
            val positions = root.optJSONObject("positions") ?: JSONObject()
            val iterator = positions.keys()
            while (iterator.hasNext()) {
                val action = iterator.next()
                val point = positions.optJSONArray(action) ?: continue
                if (point.length() >= 2 && appFor(action) != null)
                    homePositions[action] = PointF(point.optDouble(0).toFloat(), point.optDouble(1).toFloat())
            }
            val savedFolders = root.optJSONArray("folders") ?: JSONArray()
            folders.clear()
            for (i in 0 until savedFolders.length()) {
                val item = savedFolders.optJSONObject(i) ?: continue
                val actionArray = item.optJSONArray("actions") ?: JSONArray()
                val actions = mutableListOf<String>()
                for (j in 0 until actionArray.length()) {
                    val action = actionArray.optString(j)
                    if (appFor(action) != null) actions.add(action)
                }
                if (actions.isNotEmpty()) folders.add(ShellFolder(
                    item.optString("id", "folder_" + i),
                    item.optString("name", "Pasta"),
                    actions,
                    item.optDouble("x", 196.0).toFloat(),
                    item.optDouble("top", 570.0).toFloat()
                ))
            }
            folders.forEach { folder -> folder.actions.forEach { homePositions.remove(it) } }
        } catch (_: Exception) {
            // Use the standard starting layout when preferences are unreadable.
        }
    }

    private fun saveLayout() {
        val root = JSONObject()
        val positions = JSONObject()
        homePositions.forEach { (action, point) ->
            positions.put(action, JSONArray().put(point.x).put(point.y))
        }
        root.put("positions", positions)
        val savedFolders = JSONArray()
        folders.forEach { folder ->
            val actions = JSONArray()
            folder.actions.forEach { actions.put(it) }
            savedFolders.put(JSONObject().put("id", folder.id).put("name", folder.name)
                .put("actions", actions).put("x", folder.x).put("top", folder.top))
        }
        root.put("folders", savedFolders)
        preferences.edit().putString("layout", root.toString())
            .putStringSet("favorites", HashSet(favorites)).apply()
    }

    private fun showAppSearch() {
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(8))
        }
        val input = EditText(context).apply {
            hint = "Digite o nome de um aplicativo"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        val results = ListView(context)
        val rows = mutableListOf<String>()
        val adapter = ArrayAdapter(context, android.R.layout.simple_list_item_1, rows)
        results.adapter = adapter
        column.addView(input, LinearLayout.LayoutParams(-1, dp(52)))
        column.addView(results, LinearLayout.LayoutParams(-1, dp(260)))
        val dialog = android.app.AlertDialog.Builder(context)
            .setTitle("Buscar aplicativos").setView(column)
            .setNegativeButton("Fechar", null).create()

        fun refresh(query: String) {
            val matches = apps.filter { it.title.contains(query.trim(), true) || it.action.contains(query.trim(), true) }
            rows.clear()
            rows.addAll(matches.map { it.title })
            adapter.notifyDataSetChanged()
        }
        refresh("")
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { refresh(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: Editable?) {}
        })
        results.setOnItemClickListener { _, _, position, _ ->
            val app = apps.firstOrNull { it.title == rows.getOrNull(position) }
            dialog.dismiss()
            if (app != null) launch(app)
        }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH && rows.isNotEmpty()) {
                val app = apps.firstOrNull { it.title == rows.first() }
                dialog.dismiss()
                if (app != null) launch(app)
                true
            } else false
        }
        dialog.setOnShowListener {
            input.requestFocus()
            input.post { (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                ?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT) }
        }
        dialog.show()
    }

    private fun drawNavigation(canvas: Canvas) {
        rounded(canvas, 22f, 828f, 371f, 871f, 22f,
            if (darkMode) c("#D91A2947") else c("#DCEAF5FF"),
            if (darkMode) c("#42FFFFFF") else c("#B7FFFFFF"), 1f)
        val fg = if (darkMode) c("#EDF5FF") else c("#314763")
        ink.color = fg
        ink.style = Paint.Style.STROKE
        ink.strokeWidth = 2.7f
        ink.strokeCap = Paint.Cap.ROUND
        ink.strokeJoin = Paint.Join.ROUND
        val back = android.graphics.Path().apply {
            moveTo(103f,842f); lineTo(94f,850f); lineTo(103f,858f)
            moveTo(95f,850f); lineTo(111f,850f)
        }
        canvas.drawPath(back, ink)
        canvas.drawRoundRect(184f,841f,208f,859f,6f,6f,ink)
        ink.style = Paint.Style.FILL
        val star = android.graphics.Path().apply {
            moveTo(299f,839f); lineTo(302.5f,846f); lineTo(310f,847f)
            lineTo(304.5f,852f); lineTo(306f,860f); lineTo(299f,856f)
            lineTo(292f,860f); lineTo(293.5f,852f); lineTo(288f,847f)
            lineTo(295.5f,846f); close()
        }
        canvas.drawPath(star, ink)
        ink.style = Paint.Style.FILL
    }

    private fun drawFolderIcon(canvas: Canvas, folder: ShellFolder) {
        val x = folder.x
        val top = folder.top
        rounded(canvas,x-29f,top,x+29f,top+58f,17f,
            if (darkMode) c("#344D72") else c("#B8D3F3"),
            if (darkMode) c("#72FFFFFF") else c("#A0FFFFFF"),1f)
        folder.actions.take(4).forEachIndexed { i, action ->
            val app = appFor(action) ?: return@forEachIndexed
            val cx = x + if (i%2==0) -11f else 11f
            val cy = top + if (i<2) 18f else 40f
            rounded(canvas,cx-8f,cy-8f,cx+8f,cy+8f,5f,app.startColor)
        }
        centerLabel(canvas,folder.name,x,top+76f,10f,if (darkMode) c("#E7EFFB") else c("#354967"))
    }

    private fun drawFavorites(canvas: Canvas) {
        drawBackdrop(canvas)
        drawStatus(canvas)
        label(canvas,"Favoritos",24f,82f,27f,if (darkMode) Color.WHITE else c("#17213B"),true)
        label(canvas,"Seus aplicativos favoritos em um só lugar",25f,107f,11f,
            if (darkMode) c("#AFC3E2") else c("#607694"))
        val selected = apps.filter { favorites.contains(it.action) }
        val centers = floatArrayOf(62f,152f,241f,331f)
        selected.forEachIndexed { index, app ->
            val row=index/4; val col=index%4; val top=174f+row*125f
            drawAppIcon(canvas,app,centers[col],top,58f)
            centerLabel(canvas,app.title,centers[col],top+76f,10.5f,
                if (darkMode) c("#E7EFFB") else c("#354967"))
        }
        if (selected.isEmpty()) {
            centerLabel(canvas,"Nenhum favorito ainda",196f,260f,14f,
                if (darkMode) c("#C5D6F0") else c("#52698C"))
            centerLabel(canvas,"Segure um aplicativo na Biblioteca para adicionar.",196f,287f,10f,
                if (darkMode) c("#91A9CC") else c("#687E9E"))
        }
        centerLabel(canvas,"Deslize para baixo para fechar",196f,805f,10f,
            if (darkMode) c("#91A9CC") else c("#687E9E"))
    }

    private fun drawFolderScreen(canvas: Canvas) {
        drawBackdrop(canvas)
        drawStatus(canvas)
        val folder = folders.firstOrNull { it.id == openFolderId }
        label(canvas,"‹",24f,82f,32f,if (darkMode) Color.WHITE else c("#17213B"))
        label(canvas,folder?.name ?: "Pasta",65f,80f,25f,
            if (darkMode) Color.WHITE else c("#17213B"),true)
        val centers=floatArrayOf(62f,152f,241f,331f)
        folder?.actions?.forEachIndexed { index, action ->
            val app=appFor(action) ?: return@forEachIndexed
            val top=170f+(index/4)*126f
            drawAppIcon(canvas,app,centers[index%4],top,58f)
            centerLabel(canvas,app.title,centers[index%4],top+76f,10.5f,
                if (darkMode) c("#E7EFFB") else c("#354967"))
        }
        centerLabel(canvas,"Toque em um aplicativo para abrir",196f,804f,10f,
            if (darkMode) c("#91A9CC") else c("#687E9E"))
    }

    private fun hitHomeAction(x: Float,y: Float): String? =
        homePositions.entries.firstOrNull { (_,p) ->
            x in (p.x-37f)..(p.x+37f) && y in (p.y-8f)..(p.y+86f)
        }?.key

    private fun hitHomeFolder(x: Float,y: Float): String? =
        folders.firstOrNull { f -> x in (f.x-38f)..(f.x+38f) && y in (f.top-8f)..(f.top+86f) }?.id

    private fun hitDrawerAction(x: Float,y: Float): String? {
        if (y !in 205f..610f) return null
        val row=((y-205f)/132f).toInt().coerceIn(0,2)
        val col=when { x<107f->0; x<196f->1; x<286f->2; else->3 }
        val app=apps.getOrNull(row*4+col) ?: return null
        return if (y<=217f+row*132f+90f) app.action else null
    }

    private fun hitFavoriteAction(x: Float,y: Float): String? {
        val selected=apps.filter { favorites.contains(it.action) }
        if (y !in 165f..700f) return null
        val row=((y-165f)/125f).toInt().coerceAtLeast(0)
        val col=when { x<107f->0; x<196f->1; x<286f->2; else->3 }
        return selected.getOrNull(row*4+col)?.action
    }

    private fun createFolder(first: String,second: String,x: Float,top: Float) {
        homePositions.remove(first)
        homePositions.remove(second)
        val folder=ShellFolder("folder_"+System.currentTimeMillis(),"Pasta",
            mutableListOf(first,second),x.coerceIn(48f,345f),top.coerceIn(410f,710f))
        folders.add(folder)
        saveLayout()
        val nameInput=EditText(context).apply { setText(folder.name); setSelection(text.length); hint="Nome da pasta" }
        android.app.AlertDialog.Builder(context).setTitle("Nome da pasta").setView(nameInput)
            .setPositiveButton("Salvar") { _, _ ->
                folder.name=nameInput.text.toString().trim().ifBlank { "Pasta" }
                saveLayout(); invalidate()
            }.setNegativeButton("Depois",null).show()
    }

    private fun addToFavorites(action: String) {
        favorites.add(action)
        saveLayout()
        Toast.makeText(context,"Adicionado aos Favoritos",Toast.LENGTH_SHORT).show()
    }

    private fun dropDraggedAction(action: String,x: Float,y: Float,source: ShellScreen?) {
        if (source==ShellScreen.DRAWER && y>=828f && x>=250f) { addToFavorites(action); return }
        if (y !in 390f..815f) return
        val targetFolderId=hitHomeFolder(x,y)
        if (targetFolderId!=null) {
            val folder=folders.firstOrNull { it.id==targetFolderId }
            if (folder!=null && !folder.actions.contains(action)) {
                folder.actions.add(action); homePositions.remove(action); saveLayout()
            }
            return
        }
        val targetAction=hitHomeAction(x,y)
        if (targetAction!=null && targetAction!=action) {
            createFolder(targetAction,action,x,y.coerceAtMost(700f)); return
        }
        homePositions[action]=PointF(x.coerceIn(48f,345f),(y-12f).coerceIn(410f,710f))
        saveLayout()
    }

    private fun openScreenBack() {
        when (screen) {
            ShellScreen.HOME -> Unit
            ShellScreen.FOLDER -> { screen=ShellScreen.HOME; openFolderId=null }
            ShellScreen.ABOUT -> screen=ShellScreen.SETTINGS
            else -> screen=ShellScreen.HOME
        }
        invalidate()
    }

    private fun navigationTap(x: Float) {
        when { x<145f -> openScreenBack(); x<245f -> {screen=ShellScreen.HOME;openFolderId=null}
            else -> screen=if (screen==ShellScreen.FAVORITES) ShellScreen.HOME else ShellScreen.FAVORITES }
        invalidate()
    }

    private fun drawStatus(canvas: Canvas) {
        val fg = if (darkMode) Color.WHITE else c("#17213B")
        label(canvas, timeFormatter.format(Date()), 24f, 29f, 13f, fg, true)
        for (i in 0..3) {
            val h = 5f + i * 3f
            rounded(canvas, 302f + i * 5f, 27f - h, 305f + i * 5f, 27f, 1.5f, fg)
        }
        rounded(canvas, 328f, 16f, 355f, 29f, 3f, Color.TRANSPARENT, fg, 1.3f)
        rounded(canvas, 356f, 20f, 359f, 25f, 1.5f, fg)
        rounded(canvas, 331f, 19f, 352f, 26f, 1.5f, fg)
    }

    private fun drawAppIcon(canvas: Canvas, app: ShellApp, centerX: Float, top: Float, size: Float = 54f) {
        val half = size / 2f
        val bounds = android.graphics.RectF(centerX - half, top, centerX + half, top + size)

        // Soft depth, polished gradient and a fine highlight around every app tile.
        ink.shader = null
        ink.style = Paint.Style.FILL
        ink.color = c("#30030A18")
        canvas.drawRoundRect(bounds.left, bounds.top + 2f, bounds.right, bounds.bottom + 2f, 18f, 18f, ink)

        ink.shader = LinearGradient(
            bounds.left, bounds.top, bounds.right, bounds.bottom,
            app.startColor, app.endColor, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(bounds, 17f, 17f, ink)
        ink.shader = null

        ink.color = c("#22FFFFFF")
        canvas.drawRoundRect(bounds.left + 1f, bounds.top + 1f, bounds.right - 1f,
            bounds.top + size * 0.43f, 16f, 16f, ink)
        ink.color = c("#48FFFFFF")
        ink.style = Paint.Style.STROKE
        ink.strokeWidth = 1f
        canvas.drawRoundRect(bounds.left + 0.8f, bounds.top + 0.8f,
            bounds.right - 0.8f, bounds.bottom - 0.8f, 16.5f, 16.5f, ink)
        ink.style = Paint.Style.FILL

        val save = canvas.save()
        canvas.translate(bounds.left, bounds.top)
        canvas.scale(size / 72f, size / 72f)
        drawAppGlyph(canvas, app.action)
        canvas.restoreToCount(save)
        ink.shader = null
        ink.style = Paint.Style.FILL
    }

    private fun drawAppGlyph(canvas: Canvas, action: String) {
        val p = ink
        p.shader = null
        p.alpha = 255
        p.color = Color.WHITE
        p.style = Paint.Style.FILL
        p.strokeWidth = 5f
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND

        when (action) {
            "phone" -> {
                val handset = android.graphics.Path().apply {
                    moveTo(20f, 12f)
                    cubicTo(16f, 12f, 12f, 16f, 13f, 21f)
                    cubicTo(16f, 40f, 32f, 56f, 51f, 59f)
                    cubicTo(56f, 60f, 60f, 56f, 60f, 52f)
                    lineTo(59f, 47f)
                    cubicTo(58f, 43f, 51f, 40f, 47f, 42f)
                    lineTo(42f, 46f)
                    cubicTo(34f, 43f, 29f, 38f, 26f, 30f)
                    lineTo(30f, 25f)
                    cubicTo(32f, 21f, 29f, 15f, 25f, 13f)
                    close()
                }
                canvas.drawPath(handset, p)
            }
            "messages" -> {
                canvas.drawRoundRect(10f, 13f, 62f, 51f, 15f, 15f, p)
                val tail = android.graphics.Path().apply {
                    moveTo(22f, 47f); lineTo(17f, 61f); lineTo(36f, 49f); close()
                }
                canvas.drawPath(tail, p)
                p.color = c("#3478D7")
                canvas.drawCircle(24f, 32f, 3f, p)
                canvas.drawCircle(36f, 32f, 3f, p)
                canvas.drawCircle(48f, 32f, 3f, p)
            }
            "photos" -> {
                val petals = intArrayOf(
                    c("#FF595E"), c("#FFCA3A"), c("#8AC926"),
                    c("#20C4B5"), c("#3987FF"), c("#B66DFF")
                )
                for (i in 0..5) {
                    val save = canvas.save()
                    canvas.rotate(i * 60f, 36f, 36f)
                    p.color = petals[i]
                    canvas.drawOval(30f, 7f, 42f, 35f, p)
                    canvas.restoreToCount(save)
                }
                p.color = Color.WHITE
                canvas.drawCircle(36f, 36f, 7f, p)
            }
            "camera" -> {
                p.color = Color.WHITE
                canvas.drawRoundRect(9f, 21f, 63f, 57f, 9f, 9f, p)
                canvas.drawRoundRect(21f, 15f, 39f, 25f, 4f, 4f, p)
                p.color = c("#5366C7")
                canvas.drawCircle(37f, 39f, 13f, p)
                p.color = c("#263A83")
                canvas.drawCircle(37f, 39f, 9f, p)
                p.color = c("#91E4FF")
                canvas.drawCircle(33f, 35f, 3.2f, p)
                p.color = c("#E9F8FF")
                canvas.drawCircle(48f, 29f, 2f, p)
            }
            "music" -> {
                p.style = Paint.Style.STROKE
                p.strokeWidth = 5.5f
                val note = android.graphics.Path().apply {
                    moveTo(45f, 15f); lineTo(45f, 49f)
                    cubicTo(45f, 56f, 37f, 61f, 30f, 57f)
                    cubicTo(24f, 54f, 26f, 47f, 32f, 44f)
                    cubicTo(36f, 42f, 41f, 43f, 45f, 46f)
                    moveTo(45f, 17f); lineTo(58f, 13f); lineTo(58f, 23f); lineTo(45f, 27f)
                }
                canvas.drawPath(note, p)
                p.style = Paint.Style.FILL
                p.color = c("#FFD9F1")
                canvas.drawCircle(32f, 51f, 4f, p)
            }
            "files" -> {
                val folder = android.graphics.Path().apply {
                    moveTo(9f, 21f); quadTo(9f, 16f, 14f, 16f)
                    lineTo(29f, 16f); lineTo(35f, 23f); lineTo(58f, 23f)
                    quadTo(63f, 23f, 63f, 28f); lineTo(63f, 53f)
                    quadTo(63f, 58f, 58f, 58f); lineTo(14f, 58f)
                    quadTo(9f, 58f, 9f, 53f); close()
                }
                canvas.drawPath(folder, p)
                p.color = c("#9BE4FF")
                canvas.drawRoundRect(13f, 31f, 59f, 53f, 5f, 5f, p)
                p.color = c("#EAFBFF")
                canvas.drawRoundRect(17f, 36f, 55f, 39f, 1.5f, 1.5f, p)
            }
            "settings" -> {
                p.style = Paint.Style.STROKE
                p.strokeWidth = 5.5f
                for (i in 0..7) {
                    val save = canvas.save()
                    canvas.rotate(i * 45f, 36f, 36f)
                    canvas.drawLine(36f, 7f, 36f, 17f, p)
                    canvas.restoreToCount(save)
                }
                p.style = Paint.Style.FILL
                canvas.drawCircle(36f, 36f, 22f, p)
                p.color = c("#667C9A")
                canvas.drawCircle(36f, 36f, 9f, p)
                p.color = c("#DCEBFF")
                canvas.drawCircle(36f, 36f, 5f, p)
            }
            "browser" -> {
                p.style = Paint.Style.STROKE
                p.strokeWidth = 4f
                canvas.drawCircle(36f, 36f, 25f, p)
                canvas.drawOval(25f, 11f, 47f, 61f, p)
                canvas.drawLine(12f, 36f, 60f, 36f, p)
                p.style = Paint.Style.FILL
                val needle = android.graphics.Path().apply {
                    moveTo(48f, 20f); lineTo(40f, 43f); lineTo(25f, 52f)
                    lineTo(33f, 29f); close()
                }
                p.color = c("#FFEBF1")
                canvas.drawPath(needle, p)
                p.color = c("#FFCF75")
                canvas.drawCircle(36f, 36f, 3.5f, p)
            }
            "calendar" -> {
                p.color = Color.WHITE
                canvas.drawRoundRect(11f, 13f, 61f, 60f, 8f, 8f, p)
                p.color = c("#F05E73")
                canvas.drawRoundRect(11f, 13f, 61f, 29f, 8f, 8f, p)
                p.color = c("#D94C68")
                canvas.drawRect(11f, 22f, 61f, 29f, p)
                p.color = c("#52617D")
                for (x in 23..51 step 14) {
                    canvas.drawRoundRect(x.toFloat(), 35f, x + 5f, 40f, 2f, 2f, p)
                    canvas.drawRoundRect(x.toFloat(), 45f, x + 5f, 50f, 2f, 2f, p)
                }
                p.color = c("#F05E73")
                canvas.drawRoundRect(23f, 45f, 28f, 50f, 2f, 2f, p)
                p.color = c("#687A98")
                canvas.drawRoundRect(23f, 7f, 28f, 19f, 2f, 2f, p)
                canvas.drawRoundRect(44f, 7f, 49f, 19f, 2f, 2f, p)
            }
            "about" -> {
                p.style = Paint.Style.STROKE
                p.strokeWidth = 6f
                val mark = android.graphics.Path().apply {
                    moveTo(14f, 55f); lineTo(34f, 15f); quadTo(36f, 11f, 39f, 17f)
                    lineTo(59f, 55f); moveTo(24f, 39f); lineTo(49f, 39f)
                }
                canvas.drawPath(mark, p)
                p.style = Paint.Style.FILL
                p.color = c("#91E9FF")
                canvas.drawCircle(55f, 16f, 4f, p)
            }
        }
        p.shader = null
        p.style = Paint.Style.FILL
        p.strokeWidth = 1f
        p.alpha = 255
    }

    private fun drawControlGlyph(canvas: Canvas, kind: String, centerX: Float, centerY: Float) {
        val p = ink
        p.shader = null
        p.color = Color.WHITE
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3.2f
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        when (kind) {
            "wifi" -> {
                for (r in listOf(9f, 17f, 25f)) {
                    canvas.drawArc(centerX-r, centerY-r, centerX+r, centerY+r,
                        225f, 90f, false, p)
                }
                p.style = Paint.Style.FILL
                canvas.drawCircle(centerX, centerY+15f, 3f, p)
            }
            "bluetooth" -> {
                val path = android.graphics.Path().apply {
                    moveTo(centerX, centerY-17f); lineTo(centerX+12f, centerY-6f)
                    lineTo(centerX-10f, centerY+13f); moveTo(centerX, centerY-17f)
                    lineTo(centerX, centerY+18f); lineTo(centerX+12f, centerY+7f)
                    lineTo(centerX-10f, centerY-12f)
                }
                canvas.drawPath(path, p)
            }
            "focus" -> {
                p.style = Paint.Style.FILL
                canvas.drawCircle(centerX, centerY, 13f, p)
                p.color = c("#3C70C8")
                canvas.drawCircle(centerX+7f, centerY-6f, 12f, p)
            }
            "appearance" -> {
                canvas.drawCircle(centerX, centerY, 9f, p)
                for (i in 0..7) {
                    val save = canvas.save()
                    canvas.rotate(i*45f, centerX, centerY)
                    canvas.drawLine(centerX, centerY-15f, centerX, centerY-22f, p)
                    canvas.restoreToCount(save)
                }
            }
            else -> {
                p.style = Paint.Style.FILL
                canvas.drawRoundRect(centerX-12f, centerY-12f, centerX-2f, centerY-2f, 3f, 3f, p)
                canvas.drawRoundRect(centerX+2f, centerY-12f, centerX+12f, centerY-2f, 3f, 3f, p)
                canvas.drawRoundRect(centerX-12f, centerY+2f, centerX-2f, centerY+12f, 3f, 3f, p)
                canvas.drawRoundRect(centerX+2f, centerY+2f, centerX+12f, centerY+12f, 3f, 3f, p)
            }
        }
        p.style = Paint.Style.FILL
        p.strokeWidth = 1f
    }
    private fun drawHome(canvas: Canvas) {
        drawBackdrop(canvas)
        drawStatus(canvas)
        label(canvas, "APPLEDROID OS", 24f, 68f, 11f,
            if (darkMode) c("#91B9E9") else c("#5A729C"), true)
        label(canvas, "Tudo conectado.", 24f, 91f, 22f,
            if (darkMode) Color.WHITE else c("#17213B"), true)

        glass(canvas, 20f, 108f, 373f, 268f, 27f)
        rounded(canvas, 37f, 126f, 122f, 149f, 11f,
            if (darkMode) c("#263C64") else c("#D4E2FF"))
        centerLabel(canvas, "A", 79f, 142f, 13f,
            if (darkMode) Color.WHITE else c("#284A85"), true)
        label(canvas, "SUA EXPERIÊNCIA, EM HARMONIA", 139f, 143f, 9.5f,
            if (darkMode) c("#AFC7EA") else c("#597096"), true)
        rounded(canvas, 298f, 125f, 354f, 149f, 12f,
            if (darkMode) c("#2C4770") else c("#D4E2FF"))
        centerLabel(canvas, "TESTE", 326f, 141f, 9f,
            if (darkMode) c("#D5E7FF") else c("#385A92"), true)

        label(canvas, timeFormatter.format(Date()), 39f, 211f, 65f,
            if (darkMode) Color.WHITE else c("#17213B"), true)
        val date = dateFormatter.format(Date()).replaceFirstChar { it.uppercase(Locale("pt", "BR")) }
        label(canvas, date, 42f, 240f, 13f,
            if (darkMode) c("#C5D6F0") else c("#52698C"))
        label(canvas, "Design familiar. Liberdade Android.", 42f, 259f, 10f,
            if (darkMode) c("#8EA6CA") else c("#7185A7"))

        glass(canvas, 20f, 284f, 373f, 361f, 20f)
        rounded(canvas, 34f, 300f, 77f, 344f, 13f, c("#2D7DE0"))
        drawControlGlyph(canvas, "control", 55f, 323f)
        label(canvas, "Central de Controle", 91f, 316f, 13f,
            if (darkMode) Color.WHITE else c("#17213B"), true)
        label(canvas, "Conexões, brilho e modo de foco", 91f, 338f, 10f,
            if (darkMode) c("#A9BEDD") else c("#617694"))
        centerLabel(canvas, "›", 346f, 331f, 25f,
            if (darkMode) c("#D8E7FF") else c("#52698C"))

        label(canvas, "Seus aplicativos", 24f, 405f, 16f,
            if (darkMode) Color.WHITE else c("#17213B"), true)
        label(canvas, "BIBLIOTECA", 369f, 404f, 9f,
            if (darkMode) c("#9BB9E3") else c("#60789D"), true, Paint.Align.RIGHT)

        homePositions.forEach { (action, point) ->
            val app=appFor(action) ?: return@forEach
            drawAppIcon(canvas,app,point.x,point.y,55f)
            centerLabel(canvas,app.title,point.x,point.y+73f,10.5f,
                if (darkMode) c("#E7EFFB") else c("#354967"))
            if (favorites.contains(action)) centerLabel(canvas,"★",point.x+21f,point.y+9f,10f,c("#FFE08A"),true)
        }
        folders.forEach { drawFolderIcon(canvas,it) }

        rounded(canvas, 20f, 660f, 373f, 710f, 18f,
            if (darkMode) c("#25FFFFFF") else c("#D5FFFFFF"),
            if (darkMode) c("#25FFFFFF") else c("#B8FFFFFF"))
        drawSearchGlyph(canvas, 48f, 685f, if (darkMode) c("#BBD0EC") else c("#5F7597"))
        label(canvas, "Buscar aplicativos", 68f, 691f, 12f,
            if (darkMode) c("#BBD0EC") else c("#5F7597"))

        rounded(canvas, 20f, 731f, 373f, 823f, 27f,
            if (darkMode) c("#2AFFFFFF") else c("#DFFFFFFF"),
            if (darkMode) c("#30FFFFFF") else c("#C0FFFFFF"))
        val dockApps = listOf(apps[0], apps[2], apps[7], apps[6])
        val dockX = floatArrayOf(72f, 155f, 238f, 321f)
        for (i in dockApps.indices) drawAppIcon(canvas, dockApps[i], dockX[i], 748f, 53f)
        // The three-button system navigation is drawn above the app.
    }

    private fun drawDrawer(canvas: Canvas) {
        drawBackdrop(canvas)
        drawStatus(canvas)
        label(canvas, "Biblioteca", 24f, 82f, 27f,
            if (darkMode) Color.WHITE else c("#17213B"), true)
        label(canvas, "Seus aplicativos, em um só lugar", 25f, 107f, 11f,
            if (darkMode) c("#AFC3E2") else c("#607694"))
        rounded(canvas, 20f, 126f, 373f, 174f, 17f,
            if (darkMode) c("#28FFFFFF") else c("#DFFFFFFF"),
            if (darkMode) c("#30FFFFFF") else c("#B8FFFFFF"))
        drawSearchGlyph(canvas, 47f, 149f, if (darkMode) c("#BBD0EC") else c("#5F7597"))
        label(canvas, "Pesquisar na biblioteca", 68f, 156f, 12f,
            if (darkMode) c("#BBD0EC") else c("#5F7597"))
        val centers = floatArrayOf(62f, 152f, 241f, 331f)
        for (i in apps.indices) {
            val row = i / 4
            val col = i % 4
            val top = 217f + row * 132f
            drawAppIcon(canvas, apps[i], centers[col], top, 58f)
            centerLabel(canvas, apps[i].title, centers[col], top + 76f, 10.5f,
                if (darkMode) c("#E7EFFB") else c("#354967"))
        }
        centerLabel(canvas, "Segure para mover • Arraste até Favoritos ou sobre outro app para criar pasta",196f,805f,8.5f,
            if (darkMode) c("#91A9CC") else c("#687E9E"))
    }

    private fun controlTile(
        canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float,
        symbol: String, title: String, subtitle: String, active: Boolean
    ) {
        rounded(canvas, left, top, right, bottom, 20f,
            if (active) c("#3C70C8") else if (darkMode) c("#27FFFFFF") else c("#DFFFFFFF"),
            if (darkMode) c("#28FFFFFF") else c("#B8FFFFFF"))
        drawControlGlyph(canvas, symbol, left + 28f, top + 34f)
        label(canvas, title, left + 17f, top + 70f, 12f,
            if (darkMode || active) Color.WHITE else c("#1B2B48"), true)
        label(canvas, subtitle, left + 17f, top + 88f, 9f,
            if (darkMode || active) c("#D5E5FF") else c("#52698C"))
    }

    private fun drawControl(canvas: Canvas) {
        drawBackdrop(canvas)
        rounded(canvas, 0f, 0f, 393f, 873f, 0f,
            if (darkMode) c("#8C061027") else c("#80E8F0FF"))
        rounded(canvas, 151f, 17f, 242f, 22f, 3f,
            if (darkMode) c("#86FFFFFF") else c("#65758F"))
        label(canvas, "Central de Controle", 24f, 82f, 25f,
            if (darkMode) Color.WHITE else c("#17213B"), true)
        label(canvas, "Atalhos rápidos do Appledroid", 25f, 106f, 11f,
            if (darkMode) c("#AFC3E2") else c("#607694"))
        controlTile(canvas, 20f, 135f, 188f, 245f, "wifi", "Wi-Fi", "Configurações de rede", true)
        controlTile(canvas, 205f, 135f, 373f, 245f, "bluetooth", "Bluetooth", "Dispositivos próximos", false)
        controlTile(canvas, 20f, 260f, 188f, 370f, "focus", "Modo de foco",
            if (focusMode) "Ativado" else "Pausar distrações", focusMode)
        controlTile(canvas, 205f, 260f, 373f, 370f, "appearance", "Aparência",
            if (darkMode) "Escura" else "Clara", darkMode)
        glass(canvas, 20f, 388f, 373f, 493f, 19f)
        label(canvas, "Brilho da tela", 39f, 419f, 13f,
            if (darkMode) Color.WHITE else c("#17213B"), true)
        label(canvas, (brightness * 100).toInt().toString() + "%", 352f, 419f, 11f,
            if (darkMode) c("#C3D8F4") else c("#52698C"), false, Paint.Align.RIGHT)
        rounded(canvas, 39f, 445f, 354f, 454f, 5f,
            if (darkMode) c("#4BFFFFFF") else c("#7789A5"))
        rounded(canvas, 39f, 445f, 39f + 315f * brightness, 454f, 5f, c("#73D9FF"))
        ink.color = Color.WHITE
        canvas.drawCircle(39f + 315f * brightness, 449.5f, 9f, ink)
        glass(canvas, 20f, 512f, 373f, 593f, 18f)
        label(canvas, "Ajustes do dispositivo", 40f, 545f, 13f,
            if (darkMode) Color.WHITE else c("#17213B"), true)
        label(canvas, "Rede, tela, som e outras opções do Android", 40f, 566f, 10f,
            if (darkMode) c("#AFC3E2") else c("#607694"))
        centerLabel(canvas, "›", 345f, 560f, 25f,
            if (darkMode) c("#D8E7FF") else c("#52698C"))
        centerLabel(canvas, "Toque no puxador para voltar", 196f, 824f, 10f,
            if (darkMode) c("#91A9CC") else c("#687E9E"))
    }

    private fun settingsCard(canvas: Canvas, top: Float, title: String, detail: String, value: String? = null) {
        glass(canvas, 20f, top, 373f, top + 82f, 18f)
        label(canvas, title, 40f, top + 32f, 13f,
            if (darkMode) Color.WHITE else c("#17213B"), true)
        label(canvas, detail, 40f, top + 55f, 10f,
            if (darkMode) c("#AFC3E2") else c("#607694"))
        if (value != null) {
            label(canvas, value, 350f, top + 44f, 11f,
                if (darkMode) c("#8FDFFF") else c("#376DB8"), true, Paint.Align.RIGHT)
        } else {
            centerLabel(canvas, "›", 348f, top + 49f, 24f,
                if (darkMode) c("#D8E7FF") else c("#52698C"))
        }
    }

    private fun drawSettings(canvas: Canvas) {
        drawBackdrop(canvas)
        drawStatus(canvas)
        label(canvas, "‹", 24f, 81f, 34f, if (darkMode) Color.WHITE else c("#17213B"))
        label(canvas, "Ajustes", 65f, 80f, 25f,
            if (darkMode) Color.WHITE else c("#17213B"), true)
        label(canvas, "Personalize seu Appledroid", 25f, 106f, 11f,
            if (darkMode) c("#AFC3E2") else c("#607694"))
        settingsCard(canvas, 137f, "Aparência", "Escolha entre visual claro e escuro",
            if (darkMode) "Escuro" else "Claro")
        settingsCard(canvas, 235f, "Modo de foco", "Reduza distrações na interface",
            if (focusMode) "Ativo" else "Inativo")
        settingsCard(canvas, 333f, "Sistema e dispositivo", "Abrir as configurações do Android")
        settingsCard(canvas, 431f, "Sobre o Appledroid OS", "Versão de prévia 0.1.0")
        glass(canvas, 20f, 548f, 373f, 666f, 19f)
        label(canvas, "Appledroid OS", 40f, 583f, 15f,
            if (darkMode) Color.WHITE else c("#17213B"), true)
        label(canvas, "Uma interface experimental para Android.", 40f, 607f, 10f,
            if (darkMode) c("#AFC3E2") else c("#607694"))
        label(canvas, "Build de teste • 0.1.0", 40f, 638f, 10f,
            if (darkMode) c("#8FDFFF") else c("#376DB8"), true)
    }

    private fun drawAbout(canvas: Canvas) {
        drawBackdrop(canvas)
        drawStatus(canvas)
        label(canvas, "‹", 24f, 81f, 34f, if (darkMode) Color.WHITE else c("#17213B"))
        centerLabel(canvas, "A", 196f, 243f, 88f, Color.WHITE, true)
        centerLabel(canvas, "Appledroid OS", 196f, 303f, 25f,
            if (darkMode) Color.WHITE else c("#17213B"), true)
        centerLabel(canvas, "Versão 0.1.0 • Prévia de teste", 196f, 331f, 12f,
            if (darkMode) c("#AFC3E2") else c("#607694"))
        glass(canvas, 24f, 385f, 369f, 530f, 22f)
        label(canvas, "Uma nova experiência para Android.", 45f, 431f, 14f,
            if (darkMode) Color.WHITE else c("#17213B"), true)
        label(canvas, "Inspirada na simplicidade do iOS e na", 45f, 462f, 11f,
            if (darkMode) c("#C0D2EA") else c("#607694"))
        label(canvas, "liberdade e flexibilidade do Android.", 45f, 482f, 11f,
            if (darkMode) c("#C0D2EA") else c("#607694"))
        centerLabel(canvas, "Este app não substitui o sistema Android.", 196f, 573f, 10f,
            if (darkMode) c("#91A9CC") else c("#687E9E"))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val scale = min(width / 393f, height / 873f)
        designScale = if (scale.isFinite() && scale > 0f) scale else 1f
        offsetX = (width - 393f * designScale) / 2f
        offsetY = (height - 873f * designScale) / 2f
        val saved = canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(designScale, designScale)
        when (screen) {
            ShellScreen.HOME -> drawHome(canvas)
            ShellScreen.DRAWER -> drawDrawer(canvas)
            ShellScreen.FAVORITES -> drawFavorites(canvas)
            ShellScreen.FOLDER -> drawFolderScreen(canvas)
            ShellScreen.CONTROL -> drawControl(canvas)
            ShellScreen.SETTINGS -> drawSettings(canvas)
            ShellScreen.ABOUT -> drawAbout(canvas)
        }
        drawNavigation(canvas)
        if (draggingAction != null) {
            val app=appFor(draggingAction)
            if (app!=null) {
                drawAppIcon(canvas,app,dragX,dragY-28f,59f)
                centerLabel(canvas,"Solte sobre outro app para criar uma pasta",196f,790f,9f,
                    if (darkMode) Color.WHITE else c("#243B5B"),true)
            }
        }
        canvas.restoreToCount(saved)
    }

    private fun openSystemSettings(action: String) {
        try {
            context.startActivity(Intent(action))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Esta opção não está disponível neste Android.", Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            Toast.makeText(context, "O Android não permitiu abrir esta opção.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startExternal(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Nenhum aplicativo compatível foi encontrado.", Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            Toast.makeText(context, "O Android bloqueou a abertura deste aplicativo.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launch(app: ShellApp) {
        when (app.action) {
            "settings" -> screen = ShellScreen.SETTINGS
            "about" -> screen = ShellScreen.ABOUT
            "phone" -> startExternal(Intent(Intent.ACTION_DIAL))
            "messages" -> startExternal(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")))
            "camera" -> startExternal(Intent(MediaStore.ACTION_IMAGE_CAPTURE))
            "photos" -> startExternal(Intent.createChooser(
                Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }, "Escolher foto"))
            "music" -> startExternal(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "audio/*"
            })
            "files" -> startExternal(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
            })
            "browser" -> startExternal(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")))
            "calendar" -> startExternal(Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI))
        }
        invalidate()
    }

    private fun applyBrightness() {
        val host = context as? android.app.Activity ?: return
        val params = host.window.attributes
        params.screenBrightness = brightness.coerceIn(0.12f, 1f)
        host.window.attributes = params
    }

    private fun homeTap(x: Float,y: Float) {
        if (y in 280f..365f) screen=ShellScreen.CONTROL
        else if (y in 650f..720f) showAppSearch()
        else if (y in 420f..815f) {
            val folderId=hitHomeFolder(x,y)
            if (folderId!=null) { openFolderId=folderId; screen=ShellScreen.FOLDER }
            else hitHomeAction(x,y)?.let { appFor(it)?.let { app -> launch(app) } }
        } else if (y in 730f..825f) {
            val dock=listOf("phone","photos","browser","settings")
            val index=when {x<112f->0;x<196f->1;x<280f->2;else->3}
            appFor(dock[index])?.let { launch(it) }
        }
        invalidate()
    }

    private fun drawerTap(x: Float,y: Float) {
        if (y in 120f..180f) showAppSearch()
        else hitDrawerAction(x,y)?.let { appFor(it)?.let { app -> launch(app) } }
        invalidate()
    }

    private fun controlTap(x: Float, y: Float) {
        when {
            y < 75f -> screen = ShellScreen.HOME
            y in 135f..245f && x < 195f -> openSystemSettings(Settings.ACTION_WIFI_SETTINGS)
            y in 135f..245f && x >= 195f -> openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
            y in 260f..370f && x < 195f -> focusMode = !focusMode
            y in 260f..370f && x >= 195f -> darkMode = !darkMode
            y in 420f..480f -> {
                brightness = ((x - 39f) / 315f).coerceIn(0.12f, 1f)
                applyBrightness()
            }
            y in 512f..600f -> openSystemSettings(Settings.ACTION_SETTINGS)
            y > 760f -> screen = ShellScreen.HOME
        }
        invalidate()
    }

    private fun settingsTap(y: Float) {
        when {
            y < 115f -> screen = ShellScreen.HOME
            y in 130f..225f -> darkMode = !darkMode
            y in 230f..325f -> focusMode = !focusMode
            y in 330f..425f -> openSystemSettings(Settings.ACTION_SETTINGS)
            y in 430f..520f -> screen = ShellScreen.ABOUT
        }
        invalidate()
    }

    fun handleBack(): Boolean {
        if (screen==ShellScreen.HOME) return false
        openScreenBack()
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x=(event.x-offsetX)/designScale
        val y=(event.y-offsetY)/designScale
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX=x; downY=y; pressedSource=screen
                pressedAction=when(screen) {
                    ShellScreen.HOME -> hitHomeAction(x,y)
                    ShellScreen.DRAWER -> hitDrawerAction(x,y)
                    ShellScreen.FAVORITES -> hitFavoriteAction(x,y)
                    ShellScreen.FOLDER -> {
                        val folder=folders.firstOrNull { it.id==openFolderId }
                        if (folder!=null && y in 165f..700f) {
                            val row=((y-165f)/126f).toInt().coerceAtLeast(0)
                            val col=when {x<107f->0;x<196f->1;x<286f->2;else->3}
                            folder.actions.getOrNull(row*4+col)
                        } else null
                    }
                    else -> null
                }
                pressedFolderId=if(screen==ShellScreen.HOME) hitHomeFolder(x,y) else null
                draggingAction=null; dragX=x; dragY=y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val candidate=pressedAction
                if (candidate!=null && draggingAction==null &&
                    event.eventTime-event.downTime>=420L &&
                    (kotlin.math.abs(x-downX)>7f || kotlin.math.abs(y-downY)>7f)) {
                    draggingAction=candidate
                    dragX=x; dragY=y
                } else if (draggingAction!=null) {
                    dragX=x; dragY=y
                }
                if (draggingAction!=null) invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx=x-downX; val dy=y-downY
                val dragged=draggingAction
                if (y>=828f && kotlin.math.abs(dy)<50f && dragged==null) {
                    navigationTap(x); resetGesture(); return true
                }
                if (dragged!=null) {
                    dropDraggedAction(dragged,x,y,pressedSource)
                    resetGesture(); invalidate(); return true
                }
                when(screen) {
                    ShellScreen.HOME -> {
                        if (downY>720f && dy< -48f) screen=ShellScreen.DRAWER
                        else if (kotlin.math.abs(dx)<25f && kotlin.math.abs(dy)<25f) {
                            if (pressedFolderId!=null) {
                                openFolderId=pressedFolderId; screen=ShellScreen.FOLDER
                            } else homeTap(x,y)
                        }
                    }
                    ShellScreen.DRAWER -> {
                        if (dy>58f && downY<760f) screen=ShellScreen.HOME
                        else if (kotlin.math.abs(dx)<25f && kotlin.math.abs(dy)<25f) drawerTap(x,y)
                    }
                    ShellScreen.FAVORITES -> {
                        if (dy>58f) screen=ShellScreen.HOME
                        else if (kotlin.math.abs(dx)<25f && kotlin.math.abs(dy)<25f)
                            hitFavoriteAction(x,y)?.let { appFor(it)?.let { app -> launch(app) } }
                    }
                    ShellScreen.FOLDER -> {
                        if (dy>58f) { screen=ShellScreen.HOME; openFolderId=null }
                        else if (kotlin.math.abs(dx)<25f && kotlin.math.abs(dy)<25f)
                            pressedAction?.let { appFor(it)?.let { app -> launch(app) } }
                    }
                    ShellScreen.CONTROL -> {
                        if (dy < -58f) screen=ShellScreen.HOME
                        else if (kotlin.math.abs(dx)<25f && kotlin.math.abs(dy)<25f) controlTap(x,y)
                    }
                    ShellScreen.SETTINGS -> if (kotlin.math.abs(dx)<25f && kotlin.math.abs(dy)<25f) settingsTap(y)
                    ShellScreen.ABOUT -> if (y<120f || dy>70f) screen=ShellScreen.SETTINGS
                }
                resetGesture(); invalidate(); return true
            }
            MotionEvent.ACTION_CANCEL -> { resetGesture(); return true }
        }
        return true
    }

    private fun resetGesture() {
        pressedAction=null
        pressedFolderId=null
        pressedSource=null
        draggingAction=null
    }

}
