package com.ayetkilit.app

import android.graphics.Bitmap
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Stüdyo taslağı. Kullanıcı Kaydet'e basana kadar yalnızca önizlemeye yansır; Kaydet ile Prefs'e yazılır
 * ve canlı duvar kağıdı, sabit duvar kağıdı ve Ana sekme aynı ayarları kullanır.
 */
class StudioState(prefs: Prefs) {
    var position by mutableStateOf(prefs.position)
    var studio by mutableStateOf(prefs.studio())

    /** Düzenlenen blok: 0 Arapça, 1 Türkçe */
    var selected by mutableStateOf(0)

    var savedPosition by mutableStateOf(position)
    var savedStudio by mutableStateOf(studio)

    val dirty: Boolean get() = position != savedPosition || studio != savedStudio
    val block: BlockStyle get() = if (selected == 0) studio.arabic else studio.turkish

    fun edit(f: (BlockStyle) -> BlockStyle) = editBlock(selected, f)

    fun editBlock(index: Int, f: (BlockStyle) -> BlockStyle) {
        studio = if (index == 0) studio.copy(arabic = f(studio.arabic)) else studio.copy(turkish = f(studio.turkish))
    }

    /** Üst / Orta / Alt: konumu hazır ayara alır ve sürükleme sapmalarını sıfırlar. */
    fun applyPreset(p: Int) {
        position = p
        studio = studio.copy(
            arabic = studio.arabic.copy(dx = 0f, dy = 0f),
            turkish = studio.turkish.copy(dx = 0f, dy = 0f),
        )
    }

    fun reset() {
        position = 1
        studio = StudioStyle()
    }

    fun markSaved() {
        savedPosition = position
        savedStudio = studio
    }

    /** Taslakta değişiklik yoksa kaydedilmiş ayarları yeniden okur (Ayarlar sekmesinde konum değişmiş olabilir). */
    fun reloadIfClean(prefs: Prefs) {
        if (dirty) return
        position = prefs.position
        studio = prefs.studio()
        markSaved()
    }
}

private const val PREVIEW_W = 540

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioTab(state: StudioState, rev: Int, bump: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var section by remember { mutableStateOf(0) }
    var showLock by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) { state.reloadIfClean(prefs) }

    val ayah = remember(rev) { Selector.current(ctx) }
    val bg = remember(rev) { Backgrounds.current(ctx) }
    val style = remember(rev, state.position, state.studio) {
        prefs.style().copy(position = state.position, studio = state.studio)
    }

    val (sw, sh) = remember { WallpaperRenderer.screenSize(ctx) }
    val pw = PREVIEW_W
    val ph = (pw.toFloat() * sh / sw).roundToInt()

    fun save() {
        prefs.position = state.position
        prefs.saveStudio(state.studio)
        state.markSaved()
        bump()
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Duvar Kağıdı Stüdyosu", color = Gold, fontSize = 17.sp, modifier = Modifier.weight(1f))
            FilterChip(selected = showLock, onClick = { showLock = !showLock }, label = { Text("Kilit ekranı") })
        }

        Box(Modifier.fillMaxWidth().weight(1.1f), contentAlignment = Alignment.Center) {
            StudioPreview(state, ayah, bg, style, pw, ph, showLock)
            TextButton(
                onClick = { Selector.advance(ctx, manual = true); Backgrounds.advance(ctx); bump() },
                modifier = Modifier.align(Alignment.TopStart),
            ) { Text("↻ Sonraki", fontSize = 12.sp) }
        }

        Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Chips(listOf("Metin", "Konum", "Arka plan"), section) { section = it }
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (section) {
                    0 -> TextSection(state)
                    1 -> PositionSection(state)
                    else -> BackgroundSection(state)
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    state.reset()
                    Toast.makeText(ctx, "Varsayılana döndü. Kalıcı olması için Kaydet'e dokunun.", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) { Text("Sıfırla", maxLines = 1) }
            Button(
                onClick = {
                    save()
                    Toast.makeText(ctx, "Kaydedildi", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) { Text(if (state.dirty) "Kaydet •" else "Kaydet", maxLines = 1) }
            OutlinedButton(
                enabled = !busy,
                onClick = {
                    save()
                    busy = true
                    scope.launch {
                        val ok = withContext(Dispatchers.Default) { runCatching { WallpaperApplier.apply(ctx) }.isSuccess }
                        busy = false
                        Toast.makeText(ctx, if (ok) "Kaydedildi ve duvar kağıdı ayarlandı" else "Ayarlanamadı", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.weight(1.4f),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) { Text(if (busy) "Uygulanıyor…" else "Kaydet + Uygula", maxLines = 1, fontSize = 13.sp) }
        }
    }
}

// ------------------------------------------------------------------ ÖNİZLEME

private fun pickBlock(b: WallpaperRenderer.TextBlocks, x: Float, y: Float, pad: Float): Int {
    val a = RectF(b.arabic).apply { inset(-pad, -pad) }
    val t = RectF(b.turkish).apply { inset(-pad, -pad) }
    val nearerArabic = abs(y - b.arabic.centerY()) <= abs(y - b.turkish.centerY())
    return when {
        a.contains(x, y) && t.contains(x, y) -> if (nearerArabic) 0 else 1
        a.contains(x, y) -> 0
        t.contains(x, y) -> 1
        else -> if (nearerArabic) 0 else 1
    }
}

@Composable
private fun StudioPreview(
    state: StudioState, ayah: Ayah, bg: BgChoice, style: Style, pw: Int, ph: Int, showLock: Boolean,
) {
    val aspect = pw.toFloat() / ph

    // Arka plan (parlaklık + bulanıklık dahil) yalnızca bunlar değişince yeniden çizilir; metin her karede çizilir.
    val bgBitmap = remember(bg, style.studio.blur, style.studio.brightness, style.theme, style.overlay) {
        Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888).also {
            WallpaperRenderer.drawBackgroundLayer(android.graphics.Canvas(it), pw.toFloat(), ph.toFloat(), bg, style)
        }
    }

    val styleNow by rememberUpdatedState(style)
    val ayahNow by rememberUpdatedState(ayah)
    val outline = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
        }
    }

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(60_000L - (System.currentTimeMillis() % 60_000L))
        }
    }

    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier.fillMaxHeight().aspectRatio(aspect, matchHeightConstraintsFirst = true)
            .clip(shape).border(2.dp, Color(0x66FFFFFF), shape)
    ) {
        Canvas(
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { off ->
                        val s = size.width.toFloat() / pw
                        val blocks = WallpaperRenderer.textBlocks(pw, ph, ayahNow, styleNow)
                        state.selected = pickBlock(blocks, off.x / s, off.y / s, 30f)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { off ->
                            val s = size.width.toFloat() / pw
                            val blocks = WallpaperRenderer.textBlocks(pw, ph, ayahNow, styleNow)
                            val pick = pickBlock(blocks, off.x / s, off.y / s, 30f)
                            state.selected = pick
                            // Ekrana sığdırma sapmayı değiştirmiş olabilir; sürüklemeye görünen konumdan başla
                            if (pick == 0) state.editBlock(0) { it.copy(dx = blocks.arabicDx, dy = blocks.arabicDy) }
                            else state.editBlock(1) { it.copy(dx = blocks.turkishDx, dy = blocks.turkishDy) }
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            val s = size.width.toFloat() / pw
                            val blocks = WallpaperRenderer.textBlocks(pw, ph, ayahNow, styleNow)
                            val idx = state.selected
                            val r = if (idx == 0) blocks.arabic else blocks.turkish
                            val mx = minOf(maxOf(amount.x / s, -r.left), pw - r.right)
                            val my = minOf(maxOf(amount.y / s, -r.top), ph - r.bottom)
                            state.editBlock(idx) { it.copy(dx = it.dx + mx / pw, dy = it.dy + my / ph) }
                        },
                    )
                }
        ) {
            val nc = drawContext.canvas.nativeCanvas
            val s = size.width / pw
            nc.save()
            nc.scale(s, s)
            nc.drawBitmap(bgBitmap, 0f, 0f, null)
            val blocks = WallpaperRenderer.drawTextLayer(nc, pw, ph, ayah, bg, style)
            outline.strokeWidth = 2f / s
            val sel = state.selected
            outline.color = 0x55FFFFFF
            nc.drawRect(if (sel == 0) blocks.turkish else blocks.arabic, outline)
            outline.color = 0xFFE0B65A.toInt()
            nc.drawRect(if (sel == 0) blocks.arabic else blocks.turkish, outline)
            nc.restore()
        }

        if (showLock) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                LockOverlay(maxWidth, now)
            }
        }
    }
}

/** Sadece önizleme: gerçek kilit ekranının saat, tarih ve alt öğelerinin duvar kağıdına nasıl bindiğini gösterir. */
@Composable
private fun LockOverlay(w: Dp, now: LocalDateTime) {
    val time = now.format(DateTimeFormatter.ofPattern("HH:mm"))
    val date = now.format(DateTimeFormatter.ofPattern("d MMMM EEEE", Locale.forLanguageTag("tr-TR")))
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.align(Alignment.TopCenter).padding(top = w * 0.14f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(date, color = Color.White.copy(alpha = 0.9f), fontSize = (w.value * 0.05f).sp)
            Text(time, color = Color.White, fontSize = (w.value * 0.24f).sp, fontWeight = FontWeight.Light)
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = w * 0.10f).padding(bottom = w * 0.20f),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(Modifier.size(w * 0.13f).clip(CircleShape).background(Color(0x66000000)))
            Box(Modifier.size(w * 0.13f).clip(CircleShape).background(Color(0x66000000)))
        }
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = w * 0.04f)
                .size(width = w * 0.32f, height = 3.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.8f))
        )
    }
}

// ------------------------------------------------------------------ KONTROLLER

@Composable
private fun BlockPicker(state: StudioState) {
    Label("Düzenlenen yazı (önizlemede dokunarak da seçebilirsiniz)")
    Chips(listOf("Arapça", "Türkçe + kaynak"), state.selected) { state.selected = it }
}

@Composable
private fun TextSection(state: StudioState) {
    BlockPicker(state)
    val b = state.block
    val fonts = if (state.selected == 0) StudioFonts.arabicNames else StudioFonts.turkishNames

    Label("Yazı tipi")
    Chips(fonts, b.font.coerceIn(fonts.indices)) { i -> state.edit { blk -> blk.copy(font = i) } }

    Label("Yazı boyutu: ${(b.size * 100).roundToInt()}%")
    Slider(
        value = b.size.coerceIn(0.5f, 2f),
        onValueChange = { v -> state.edit { blk -> blk.copy(size = v) } },
        valueRange = 0.5f..2f,
    )

    Label("Hizalama")
    Chips(listOf("Sol", "Orta", "Sağ"), b.align) { i -> state.edit { blk -> blk.copy(align = i) } }

    Label("Renk")
    ColorPicker(state)
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ColorPicker(state: StudioState) {
    val b = state.block
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        FilterChip(
            selected = b.color == 0,
            onClick = { state.edit { blk -> blk.copy(color = 0) } },
            label = { Text("Otomatik") },
        )
        StudioFonts.palette.forEach { c ->
            val on = b.color == c
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(Color(c))
                    .border(if (on) 3.dp else 1.dp, if (on) Gold else Color(0x66FFFFFF), CircleShape)
                    .clickable { state.edit { blk -> blk.copy(color = c) } }
            )
        }
    }
    var hue by remember(state.selected) { mutableStateOf(hueOf(b.color)) }
    Text("Özel renk tonu", color = Color.White, fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
    Slider(
        value = hue,
        onValueChange = { v ->
            hue = v
            val c = android.graphics.Color.HSVToColor(floatArrayOf(v, 0.75f, 1f))
            state.edit { blk -> blk.copy(color = c) }
        },
        valueRange = 0f..360f,
    )
}

private fun hueOf(argb: Int): Float {
    if (argb == 0) return 40f
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(argb, hsv)
    return hsv[0]
}

@Composable
private fun PositionSection(state: StudioState) {
    Label("Hazır konum")
    Chips(listOf("Üst", "Orta", "Alt"), state.position) { state.applyPreset(it) }
    Text(
        "Hazır konum yazıları yerine oturtur. Sonra önizlemede Arapça ve Türkçe yazıyı parmağınızla " +
            "ayrı ayrı sürükleyip istediğiniz yere taşıyabilirsiniz.",
        color = Dim, fontSize = 12.sp,
    )
    BlockPicker(state)
    OutlinedButton(
        onClick = { state.edit { blk -> blk.copy(dx = 0f, dy = 0f) } },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Seçili yazıyı hazır konumuna geri al") }
}

@Composable
private fun BackgroundSection(state: StudioState) {
    val st = state.studio
    Label("Arka plan parlaklığı: ${st.brightness}%")
    Slider(
        value = st.brightness.toFloat(),
        onValueChange = { v -> state.studio = state.studio.copy(brightness = v.roundToInt()) },
        valueRange = StudioStyle.MIN_BRIGHTNESS.toFloat()..StudioStyle.MAX_BRIGHTNESS.toFloat(),
    )
    Label("Bulanıklık: ${st.blur}%")
    Slider(
        value = st.blur.toFloat(),
        onValueChange = { v -> state.studio = state.studio.copy(blur = v.roundToInt()) },
        valueRange = 0f..100f,
    )
    Text(
        "Parlaklık ve bulanıklık yalnızca arka plana uygulanır, yazılara değil. " +
            "Fotoğraf karartması Arka plan sekmesinde ayrıca ayarlanır.",
        color = Dim, fontSize = 12.sp,
    )
}
