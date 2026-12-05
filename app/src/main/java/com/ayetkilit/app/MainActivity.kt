package com.ayetkilit.app

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val Gold = Color(0xFFE0B65A)
private val Navy = Color(0xFF0B1B34)
internal val Dim = Color.White.copy(alpha = 0.65f)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Gold, onPrimary = Navy, background = Navy, surface = Color(0xFF142F57),
                    onBackground = Color.White, onSurface = Color.White,
                    secondaryContainer = Color(0xFF24456F), onSecondaryContainer = Color.White,
                )
            ) {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    AppRoot()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot() {
    var tab by remember { mutableStateOf(0) }
    var rev by remember { mutableStateOf(0) }
    val bump: () -> Unit = { rev++ }
    val ctx = LocalContext.current
    // Stüdyo taslağı sekmeler arasında geçince kaybolmasın diye burada tutulur
    val studioState = remember { StudioState(Prefs(ctx)) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF0F2342)) {
                listOf("Ana" to "☪", "Arka plan" to "▣", "Stüdyo" to "✎", "Ayarlar" to "⚙").forEachIndexed { i, (label, ic) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Text(ic, fontSize = 18.sp) }, label = { Text(label) },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> HomeTab(rev, bump)
                1 -> BackgroundTab(rev, bump)
                2 -> StudioTab(studioState, rev, bump)
                else -> SettingsTab(bump)
            }
        }
    }
}

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
internal fun Label(text: String) =
    Text(text, color = Gold, fontSize = 14.sp, modifier = Modifier.fillMaxWidth())

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun Chips(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, s ->
            FilterChip(selected = selected == i, onClick = { onSelect(i) }, label = { Text(s) })
        }
    }
}

@Composable
private fun ToggleRow(title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White)
            if (sub != null) Text(sub, color = Dim, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

// ------------------------------------------------------------------ ANA SAYFA

@Composable
private fun HomeTab(rev: Int, bump: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val scope = rememberCoroutineScope()
    val ayah = remember(rev) { Selector.current(ctx) }
    val preview = remember(rev) { WallpaperRenderer.bitmap(ctx, 540, 1170).asImageBitmap() }
    val isFav = remember(rev) { prefs.favorites.contains(ayah.key) }
    var target by remember { mutableStateOf(prefs.target) }
    var busy by remember { mutableStateOf(false) }

    Page {
        Text("Ayetify", fontSize = 28.sp, color = Gold, style = MaterialTheme.typography.headlineMedium)
        Image(
            bitmap = preview, contentDescription = "Önizleme", contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth(0.6f).aspectRatio(540f / 1170f).clip(RoundedCornerShape(28.dp)),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { Selector.advance(ctx, manual = true); Backgrounds.advance(ctx); bump() },
                modifier = Modifier.weight(1f),
            ) { Text("Sonraki") }
            OutlinedButton(
                onClick = { prefs.toggleFav(ayah.key); bump() },
                modifier = Modifier.weight(1f),
            ) { Text(if (isFav) "♥ Favori" else "♡ Favori") }
            OutlinedButton(
                onClick = {
                    val i = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, ayah.shareText)
                    }
                    ctx.startActivity(Intent.createChooser(i, "Paylaş"))
                },
                modifier = Modifier.weight(1f),
            ) { Text("Paylaş") }
        }

        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val i = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    ComponentName(ctx, AyahWallpaperService::class.java)
                )
                try { ctx.startActivity(i) } catch (e: Exception) {
                    try { ctx.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)) }
                    catch (e2: Exception) { Toast.makeText(ctx, "Bu cihaz canlı duvar kağıdını desteklemiyor", Toast.LENGTH_LONG).show() }
                }
            },
        ) { Text("Canlı duvar kağıdı olarak ayarla (önerilen)") }
        Text(
            "Açılan ekranda \"Kilit ekranı\" (veya \"Kilit ve ana ekran\") seçeneğini seçin. " +
                "Ekran her açıldığında yeni ayet ve arka plan gelir.",
            color = Dim, fontSize = 12.sp,
        )

        Label("Sabit duvar kağıdı (alternatif)")
        Chips(listOf("Kilit ekranı", "Ana ekran", "İkisi"), target) { target = it; prefs.target = it }
        OutlinedButton(
            enabled = !busy, modifier = Modifier.fillMaxWidth(),
            onClick = {
                busy = true
                scope.launch {
                    val ok = withContext(Dispatchers.Default) { runCatching { WallpaperApplier.apply(ctx) }.isSuccess }
                    busy = false
                    Toast.makeText(ctx, if (ok) "Duvar kağıdı ayarlandı" else "Ayarlanamadı", Toast.LENGTH_SHORT).show()
                }
            },
        ) { Text(if (busy) "Uygulanıyor…" else "Şimdiki görseli sabit olarak uygula") }

        Text(
            "Widget: ana ekranda boş yere uzun basın → Widget'lar → Ayetify. " +
                "Widget'a dokununca sonraki ayet gelir.",
            color = Dim, fontSize = 12.sp,
        )
    }
}

// ------------------------------------------------------------------ ARKA PLAN

@Composable
private fun BackgroundTab(rev: Int, bump: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf(prefs.bgSource) }
    var scene by remember { mutableStateOf(prefs.scene) }
    var theme by remember { mutableStateOf(prefs.themeIndex) }
    var order by remember { mutableStateOf(prefs.photoOrder) }
    var overlay by remember { mutableStateOf(prefs.overlay.toFloat()) }
    var photos by remember { mutableStateOf(Backgrounds.photos(ctx)) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val added = withContext(Dispatchers.IO) { uris.count { Backgrounds.addPhoto(ctx, it) } }
            photos = Backgrounds.photos(ctx)
            Toast.makeText(ctx, "$added fotoğraf eklendi", Toast.LENGTH_SHORT).show()
            Backgrounds.advance(ctx); bump()
        }
    }

    Page {
        Text("Arka plan", fontSize = 24.sp, color = Gold)

        Label("Kaynak")
        Chips(listOf("Hazır sahneler", "Fotoğraflarım", "Karışık"), source) {
            source = it; prefs.bgSource = it; Backgrounds.advance(ctx); bump()
        }
        if (source != 0 && photos.isEmpty()) {
            Text("Henüz fotoğraf eklemediniz; eklenene kadar hazır sahneler kullanılır.", color = Dim, fontSize = 12.sp)
        }

        Label("Hazır sahne")
        Chips(listOf("Dönüşümlü") + Backgrounds.sceneNames, scene + 1) {
            scene = it - 1; prefs.scene = scene; Backgrounds.advance(ctx); bump()
        }

        Label("Renk teması (sahneler için)")
        Chips(Themes.all.map { it.name }, theme) { theme = it; prefs.themeIndex = it; bump() }

        Label("Fotoğraflarım (cami, doğa, istediğiniz her şey)")
        OutlinedButton(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
            Text("+ Galeriden fotoğraf ekle")
        }
        if (photos.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                items(photos, key = { it.name }) { f ->
                    val thumb = remember(f) {
                        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = 8 })?.asImageBitmap()
                    }
                    Box(Modifier.size(width = 84.dp, height = 130.dp).clip(RoundedCornerShape(14.dp))) {
                        if (thumb != null) Image(thumb, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        Text(
                            "✕", color = Color.White, fontSize = 16.sp,
                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                                .clip(RoundedCornerShape(50)).background(Color(0x99000000)).padding(horizontal = 7.dp, vertical = 2.dp)
                                .clickable {
                                    Backgrounds.delete(f)
                                    photos = Backgrounds.photos(ctx)
                                    Backgrounds.advance(ctx); bump()
                                },
                        )
                    }
                }
            }
            Label("Fotoğraf sırası")
            Chips(listOf("Rastgele", "Sırayla"), order) { order = it; prefs.photoOrder = it }
            Label("Fotoğraf karartma: ${overlay.toInt()}%")
            Slider(
                value = overlay, onValueChange = { overlay = it }, valueRange = 0f..80f,
                onValueChangeFinished = { prefs.overlay = overlay.toInt(); bump() },
            )
        }
        Text("Seçimleriniz canlı önizleme için Ana sekmesinde görünür.", color = Dim, fontSize = 12.sp)
    }
}

// ------------------------------------------------------------------ AYARLAR

@Composable
private fun SettingsTab(bump: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var onWake by remember { mutableStateOf(prefs.refreshOnWake) }
    var interval by remember { mutableStateOf(prefs.intervalSec) }
    var order by remember { mutableStateOf(prefs.order) }
    var onlyFav by remember { mutableStateOf(prefs.onlyFav) }
    var scale by remember { mutableStateOf(prefs.textScale) }
    var position by remember { mutableStateOf(prefs.position) }
    var showTr by remember { mutableStateOf(prefs.showTurkish) }
    var tap by remember { mutableStateOf(prefs.tapToChange) }
    var auto by remember { mutableStateOf(prefs.autoDaily) }
    val intervals = listOf(0, 60, 300, 900)

    Page {
        Text("Ayarlar", fontSize = 24.sp, color = Gold)

        Label("Yenileme (canlı duvar kağıdı)")
        ToggleRow("Ekran her açıldığında yenile", "Yeni ayet ve arka plan", onWake) { onWake = it; prefs.refreshOnWake = it }
        Text("Ek olarak belirli aralıkla yenile", color = Color.White, modifier = Modifier.fillMaxWidth())
        Chips(listOf("Kapalı", "Her 1 dk", "Her 5 dk", "Her 15 dk"), intervals.indexOf(interval).coerceAtLeast(0)) {
            interval = intervals[it]; prefs.intervalSec = interval
        }
        Text("Aralıklı yenileme yalnızca ekran açıkken çalışır, pili çok etkilemez.", color = Dim, fontSize = 12.sp)
        ToggleRow("Dokunarak ayet değiştir", "Ana ekranda duvar kağıdına dokunun (kilit ekranı dokunmayı iletmez)", tap) {
            tap = it; prefs.tapToChange = it
        }

        Label("Ayetler")
        Chips(listOf("Rastgele", "Sırayla", "Günün ayeti"), order) { order = it; prefs.order = it; bump() }
        ToggleRow("Sadece favorilerimden göster", "Ana sekmede ♡ ile favori ekleyin", onlyFav) {
            onlyFav = it; prefs.onlyFav = it; bump()
        }

        Label("Görünüm")
        Text("Yazı boyutu", color = Color.White, modifier = Modifier.fillMaxWidth())
        Slider(
            value = scale, onValueChange = { scale = it }, valueRange = 0.7f..1.3f,
            onValueChangeFinished = { prefs.textScale = scale; bump() },
        )
        Text("Yazının konumu", color = Color.White, modifier = Modifier.fillMaxWidth())
        Chips(listOf("Üst", "Orta", "Alt"), position) { position = it; prefs.position = it; bump() }
        ToggleRow("Türkçe meali göster", null, showTr) { showTr = it; prefs.showTurkish = it; bump() }

        Label("Sabit duvar kağıdı")
        ToggleRow("Her gece otomatik yenile", "Sadece \"sabit duvar kağıdı\" kullanıyorsanız", auto) {
            auto = it; prefs.autoDaily = it
            if (it) Scheduler.schedule(ctx) else Scheduler.cancel(ctx)
        }

        Spacer(Modifier.height(12.dp))
        Label("Hakkında")
        Text("Ayetify 2.0", color = Color.White, fontSize = 16.sp, modifier = Modifier.fillMaxWidth())
        Text("Yapımcı: @enessftc · Lunarian Studios", color = Dim, fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
    }
}
