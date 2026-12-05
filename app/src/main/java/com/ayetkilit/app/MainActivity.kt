package com.ayetkilit.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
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

private val Gold = Color(0xFFE0B65A)
private val Navy = Color(0xFF0B1B34)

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
                    HomeScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen() {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val scope = rememberCoroutineScope()

    var offset by remember { mutableStateOf(prefs.offset) }
    var themeIdx by remember { mutableStateOf(prefs.themeIndex) }
    var target by remember { mutableStateOf(prefs.target) }
    var auto by remember { mutableStateOf(prefs.autoDaily) }
    var busy by remember { mutableStateOf(false) }

    val ayah = remember(offset) { AyahRepository.at(ctx, offset) }
    val preview = remember(ayah, themeIdx) {
        WallpaperRenderer.render(ctx, ayah, Themes.all[themeIdx], 540, 1170).asImageBitmap()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .statusBarsPadding().navigationBarsPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Ayet Kilit", fontSize = 28.sp, color = Gold, style = MaterialTheme.typography.headlineMedium)
        Text("Kilit ekranınızda her gün bir ayet", color = Color.White.copy(alpha = .7f))

        Image(
            bitmap = preview, contentDescription = "Önizleme", contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth(0.62f).aspectRatio(540f / 1170f).clip(RoundedCornerShape(28.dp)),
        )

        Text("Tema", color = Color.White.copy(alpha = .7f), modifier = Modifier.align(Alignment.Start))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Themes.all.forEachIndexed { i, t ->
                FilterChip(selected = themeIdx == i, onClick = { themeIdx = i; prefs.themeIndex = i }, label = { Text(t.name) })
            }
        }

        Text("Uygulanacak yer", color = Color.White.copy(alpha = .7f), modifier = Modifier.align(Alignment.Start))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("Kilit ekranı", "Ana ekran", "İkisi").forEachIndexed { i, label ->
                FilterChip(selected = target == i, onClick = { target = i; prefs.target = i }, label = { Text(label) })
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Her gün otomatik değiştir", color = Color.White)
                Text("Gece yarısı yeni ayet uygulanır", color = Color.White.copy(alpha = .6f), fontSize = 12.sp)
            }
            Switch(checked = auto, onCheckedChange = {
                auto = it; prefs.autoDaily = it
                if (it) Scheduler.schedule(ctx) else Scheduler.cancel(ctx)
            })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { offset += 1; prefs.offset = offset }, modifier = Modifier.weight(1f)) {
                Text("Başka ayet")
            }
            Button(
                enabled = !busy, modifier = Modifier.weight(1f),
                onClick = {
                    busy = true
                    scope.launch {
                        val ok = withContext(Dispatchers.Default) {
                            runCatching { WallpaperApplier.apply(ctx) }.isSuccess
                        }
                        busy = false
                        Toast.makeText(ctx, if (ok) "Duvar kağıdı ayarlandı" else "Ayarlanamadı", Toast.LENGTH_SHORT).show()
                    }
                },
            ) { Text(if (busy) "Uygulanıyor…" else "Uygula") }
        }

        Text(
            "Widget için ana ekranda boş bir yere uzun basıp \"Widget'lar\" → \"Ayet Kilit\" seçin.",
            color = Color.White.copy(alpha = .55f), fontSize = 12.sp,
        )
    }
}
