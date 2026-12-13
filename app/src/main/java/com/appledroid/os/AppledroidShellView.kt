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
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

private enum class ShellScreen { HOME, DRAWER, CONTROL, SETTINGS, ABOUT }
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
        ink.shader = LinearGradient(centerX - half, top, centerX + half, top + size,
            app.startColor, app.endColor, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(centerX - half, top, centerX + half, top + size, 17f, 17f, ink)
        ink.shader = null
        rounded(canvas, centerX - half + 1f, top + 1f, centerX + half - 1f, top + size - 1f,
            16f, Color.TRANSPARENT, c("#35FFFFFF"), 1f)
        centerLabel(canvas, app.symbol, centerX, top + size * 0.66f,
            if (app.symbol.length > 1) 21f else 29f, Color.WHITE, true)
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
        centerLabel(canvas, "⌘", 55f, 329f, 23f, Color.WHITE, true)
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

        val centers = floatArrayOf(62f, 152f, 241f, 331f)
        for (i in 0..7) {
            val row = i / 4
            val col = i % 4
            val top = if (row == 0) 428f else 541f
            drawAppIcon(canvas, apps[i], centers[col], top, 55f)
            centerLabel(canvas, apps[i].title, centers[col], top + 73f, 10.5f,
                if (darkMode) c("#E7EFFB") else c("#354967"))
        }

        rounded(canvas, 20f, 660f, 373f, 710f, 18f,
            if (darkMode) c("#25FFFFFF") else c("#D5FFFFFF"),
            if (darkMode) c("#25FFFFFF") else c("#B8FFFFFF"))
        centerLabel(canvas, "⌕", 48f, 693f, 26f,
            if (darkMode) c("#BBD0EC") else c("#5F7597"))
        label(canvas, "Buscar aplicativos", 68f, 691f, 12f,
            if (darkMode) c("#BBD0EC") else c("#5F7597"))

        rounded(canvas, 20f, 731f, 373f, 823f, 27f,
            if (darkMode) c("#2AFFFFFF") else c("#DFFFFFFF"),
            if (darkMode) c("#30FFFFFF") else c("#C0FFFFFF"))
        val dockApps = listOf(apps[0], apps[2], apps[7], apps[6])
        val dockX = floatArrayOf(72f, 155f, 238f, 321f)
        for (i in dockApps.indices) drawAppIcon(canvas, dockApps[i], dockX[i], 748f, 53f)
        rounded(canvas, 164f, 846f, 229f, 850f, 3f,
            if (darkMode) c("#8FFFFFFF") else c("#66728A"))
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
        centerLabel(canvas, "⌕", 47f, 157f, 25f,
            if (darkMode) c("#BBD0EC") else c("#5F7597"))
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
        centerLabel(canvas, "Toque em um app para abrir", 196f, 814f, 10f,
            if (darkMode) c("#91A9CC") else c("#687E9E"))
    }

    private fun controlTile(
        canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float,
        symbol: String, title: String, subtitle: String, active: Boolean
    ) {
        rounded(canvas, left, top, right, bottom, 20f,
            if (active) c("#3C70C8") else if (darkMode) c("#27FFFFFF") else c("#DFFFFFFF"),
            if (darkMode) c("#28FFFFFF") else c("#B8FFFFFF"))
        centerLabel(canvas, symbol, left + 28f, top + 39f, 21f, Color.WHITE, true)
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
        controlTile(canvas, 20f, 135f, 188f, 245f, "⌁", "Wi-Fi", "Configurações de rede", true)
        controlTile(canvas, 205f, 135f, 373f, 245f, "ᛒ", "Bluetooth", "Dispositivos próximos", false)
        controlTile(canvas, 20f, 260f, 188f, 370f, "◌", "Modo de foco",
            if (focusMode) "Ativado" else "Pausar distrações", focusMode)
        controlTile(canvas, 205f, 260f, 373f, 370f, "◐", "Aparência",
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
            ShellScreen.CONTROL -> drawControl(canvas)
            ShellScreen.SETTINGS -> drawSettings(canvas)
            ShellScreen.ABOUT -> drawAbout(canvas)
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

    private fun homeTap(x: Float, y: Float) {
        if (y in 280f..365f) {
            screen = ShellScreen.CONTROL
        } else if (y in 650f..720f) {
            screen = ShellScreen.DRAWER
        } else if (y in 420f..660f) {
            val row = if (y < 540f) 0 else 1
            val col = when {
                x < 107f -> 0
                x < 196f -> 1
                x < 286f -> 2
                else -> 3
            }
            launch(apps[row * 4 + col])
        } else if (y in 730f..840f) {
            val dockApp = when {
                x < 112f -> apps[0]
                x < 196f -> apps[2]
                x < 280f -> apps[7]
                else -> apps[6]
            }
            launch(dockApp)
        }
        invalidate()
    }

    private fun drawerTap(x: Float, y: Float) {
        if (y < 180f) {
            screen = ShellScreen.HOME
        } else if (y in 205f..610f) {
            val row = ((y - 205f) / 132f).toInt().coerceIn(0, 2)
            val col = when {
                x < 107f -> 0
                x < 196f -> 1
                x < 286f -> 2
                else -> 3
            }
            val index = row * 4 + col
            if (index in apps.indices) launch(apps[index])
        } else {
            screen = ShellScreen.HOME
        }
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
        if (screen == ShellScreen.HOME) return false
        screen = if (screen == ShellScreen.ABOUT) ShellScreen.SETTINGS else ShellScreen.HOME
        invalidate()
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = event.x - downX
                val dy = event.y - downY
                val x = (event.x - offsetX) / designScale
                val y = (event.y - offsetY) / designScale
                when (screen) {
                    ShellScreen.HOME -> {
                        if (downY < 85f * designScale + offsetY && dy > 70f * designScale) {
                            screen = ShellScreen.CONTROL
                            invalidate()
                        } else if (downY > height - 135f * designScale && dy < -65f * designScale) {
                            screen = ShellScreen.DRAWER
                            invalidate()
                        } else if (abs(dx) < 30f && abs(dy) < 30f) homeTap(x, y)
                    }
                    ShellScreen.DRAWER -> {
                        if (dy < -65f * designScale) {
                            screen = ShellScreen.HOME
                            invalidate()
                        } else if (abs(dx) < 30f && abs(dy) < 30f) drawerTap(x, y)
                    }
                    ShellScreen.CONTROL -> {
                        if (dy < -60f * designScale) {
                            screen = ShellScreen.HOME
                            invalidate()
                        } else if (abs(dx) < 30f && abs(dy) < 30f) controlTap(x, y)
                    }
                    ShellScreen.SETTINGS -> if (abs(dx) < 30f && abs(dy) < 30f) settingsTap(y)
                    ShellScreen.ABOUT -> if (y < 120f || dy > 80f * designScale) {
                        screen = ShellScreen.SETTINGS
                        invalidate()
                    }
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> return true
        }
        return true
    }
}
