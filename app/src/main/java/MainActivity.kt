package tm.creator.studio

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { App() }
            }
        }
    }
}

class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("cs", Context.MODE_PRIVATE)
    fun get(k: String, d: String = ""): String = p.getString(k, d) ?: d
    fun put(k: String, v: String) = p.edit().putString(k, v).apply()
}

val HOOKS = listOf(
    "Muny bilmeseň, wagtyňy ýitirýärsiň…",
    "Hemmeler şeýle edýär, emma bu ýalňyş!",
    "Hiç kim saňa muny aýtmady, ýöne…",
    "30 sekuntda öwrenmeli zat:",
    "Dur! Şu ýerde ýalňyşýarsyň.",
    "Muny synap gördüm, netije geň galdyrdy!",
    "3 sany ýalňyşlyk, hemmesi edýär.",
    "Muny saklap goý, soň minnetdar bolarsyň.",
    "1 minutda durmuşyňy ýeňilleşdirjek maslahat.",
    "Bu zady edeniňden soň yza gaýtmarsyň.",
    "Eger sen şeýle bolsaň, muny görmeli.",
    "Hakykaty aýdaýyn: hiç kim muny gürlemeýär."
)

@Composable
fun App() {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    var tab by remember { mutableIntStateOf(0) }
    var hook by remember { mutableStateOf(store.get("hook")) }
    var mid by remember { mutableStateOf(store.get("mid")) }
    var cta by remember { mutableStateOf(store.get("cta")) }
    var dur by remember { mutableIntStateOf(store.get("dur", "30").toInt()) }
    val tabs = listOf("✍️" to "Skript", "🎬" to "Teleprompter", "📋" to "Şotlar")

    Scaffold(bottomBar = {
        NavigationBar {
            tabs.forEachIndexed { i, t ->
                NavigationBarItem(
                    selected = tab == i,
                    onClick = { tab = i },
                    icon = { Text(t.first) },
                    label = { Text(t.second) }
                )
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> ScriptTab(
                    hook, mid, cta, dur,
                    { hook = it; store.put("hook", it) },
                    { mid = it; store.put("mid", it) },
                    { cta = it; store.put("cta", it) },
                    { dur = it; store.put("dur", it.toString()) }
                )
                1 -> PrompterTab(listOf(hook, mid, cta).filter { it.isNotBlank() }.joinToString("\n\n"))
                else -> ShotsTab(store)
            }
        }
    }
}

@Composable
fun ScriptTab(
    hook: String, mid: String, cta: String, dur: Int,
    onHook: (String) -> Unit, onMid: (String) -> Unit, onCta: (String) -> Unit, onDur: (Int) -> Unit
) {
    val words = listOf(hook, mid, cta).sumOf { s -> s.trim().split(Regex("\\s+")).count { it.isNotEmpty() } }
    val secs = words / 2.5f
    val over = secs > dur
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Skript", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 30, 60).forEach { d ->
                FilterChip(selected = dur == d, onClick = { onDur(d) }, label = { Text("$d sek") })
            }
        }
        Text(
            "$words söz ≈ ${secs.toInt()} sek / $dur sek",
            color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        )
        LinearProgressIndicator(progress = { (secs / dur).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(hook, onHook, Modifier.fillMaxWidth(), label = { Text("Hook (ilkinji 3 sek)") })
        TextButton(onClick = { onHook(HOOKS.random()) }) { Text("🎲 Hook ideýasy") }
        OutlinedTextField(mid, onMid, Modifier.fillMaxWidth(), label = { Text("Esasy bölüm") }, minLines = 4)
        OutlinedTextField(cta, onCta, Modifier.fillMaxWidth(), label = { Text("CTA (follow / like / komment)") })
    }
}

@SuppressLint("MissingPermission")
fun startRec(ctx: Context, vc: VideoCapture<Recorder>, onDone: (String) -> Unit): Recording {
    val name = "CS_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val cv = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
        put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/CreatorStudio")
    }
    val opts = MediaStoreOutputOptions.Builder(ctx.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        .setContentValues(cv).build()
    return vc.output.prepareRecording(ctx, opts).withAudioEnabled().start(ctx.mainExecutor) { e ->
        if (e is VideoRecordEvent.Finalize) {
            onDone(if (e.hasError()) "Ýalňyşlyk: ${e.error}" else "✅ Wideo galereýada saklandy")
        }
    }
}

@Composable
fun PrompterTab(text: String) {
    val ctx = LocalContext.current
    val owner = ctx as ComponentActivity
    val view = LocalView.current
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    val perms = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
    var granted by remember { mutableStateOf(perms.all { ctx.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        granted = r.values.all { it }
    }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(perms) }

    var play by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(3f) }
    var size by remember { mutableFloatStateOf(30f) }
    var front by remember { mutableStateOf(true) }
    var isRec by remember { mutableStateOf(false) }
    var count by remember { mutableIntStateOf(0) }
    var secs by remember { mutableIntStateOf(0) }
    var msg by remember { mutableStateOf("") }
    var vc by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    val recRef = remember { arrayOfNulls<Recording>(1) }
    val previewView = remember { PreviewView(ctx) }

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    DisposableEffect(granted, front) {
        var alive = true
        val f = ProcessCameraProvider.getInstance(ctx)
        if (granted) {
            f.addListener({
                if (alive) {
                    val provider = f.get()
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    val recorder = Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(Quality.FHD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
                        .build()
                    val v = VideoCapture.withOutput(recorder)
                    provider.unbindAll()
                    provider.bindToLifecycle(
                        owner,
                        if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA,
                        preview, v
                    )
                    vc = v
                }
            }, ctx.mainExecutor)
        }
        onDispose {
            alive = false
            recRef[0]?.stop()
            recRef[0] = null
            if (f.isDone) f.get().unbindAll()
        }
    }

    LaunchedEffect(isRec) {
        secs = 0
        while (isRec) { delay(1000); secs++ }
    }

    LaunchedEffect(play, speed) {
        if (play) {
            var last = withFrameNanos { it }
            while (scroll.value < scroll.maxValue) {
                val now = withFrameNanos { it }
                scroll.scrollBy(speed * 25f * (now - last) / 1_000_000_000f)
                last = now
            }
            play = false
        }
    }

    if (!granted) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Wideo ýazmak üçin kamera we mikrofon ygtyýarlygy gerek", textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Button(onClick = { launcher.launch(perms) }) { Text("Ygtyýarlyk ber") }
        }
    } else {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            // Kamera (wideo diňe şu ýerden ýazylýar, tekst wideo girmeýär)
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

            Column(Modifier.fillMaxSize()) {
                // Teleprompter tekst (diňe ekranda, wideoda ýok)
                Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black.copy(alpha = 0.45f))) {
                    Text(
                        if (text.isBlank()) "Skript tabynda tekst ýaz" else text,
                        color = Color.White,
                        fontSize = size.sp,
                        lineHeight = (size * 1.4f).sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(scroll)
                            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 240.dp)
                    )
                    if (count > 0) {
                        Text("$count", color = Color.White, fontSize = 96.sp, modifier = Modifier.align(Alignment.Center))
                    }
                }
                // Dolandyryş
                Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.6f)).padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = vc != null && count == 0,
                            colors = ButtonDefaults.buttonColors(containerColor = if (isRec) Color.Red else MaterialTheme.colorScheme.primary),
                            onClick = {
                                val v = vc
                                if (isRec) {
                                    recRef[0]?.stop()
                                    recRef[0] = null
                                    isRec = false
                                    play = false
                                } else if (v != null) {
                                    scope.launch {
                                        msg = ""
                                        for (i in 3 downTo 1) { count = i; delay(1000) }
                                        count = 0
                                        scroll.scrollTo(0)
                                        recRef[0] = startRec(ctx, v) { msg = it }
                                        isRec = true
                                        play = true
                                    }
                                }
                            }
                        ) { Text(if (isRec) "⏹ Toktat ${secs}s" else "⏺ Wideo ýaz") }
                        OutlinedButton(enabled = !isRec && count == 0, onClick = { front = !front }) { Text("🔄") }
                        OutlinedButton(onClick = { play = !play }) { Text(if (play) "⏸" else "▶") }
                        OutlinedButton(onClick = { play = false; scope.launch { scroll.scrollTo(0) } }) { Text("⏮") }
                    }
                    if (msg.isNotEmpty()) Text(msg, color = Color.White)
                    Text("Tizlik", color = Color.White)
                    Slider(value = speed, onValueChange = { speed = it }, valueRange = 1f..10f)
                    Text("Harp ölçegi", color = Color.White)
                    Slider(value = size, onValueChange = { size = it }, valueRange = 20f..60f)
                }
            }
        }
    }
}

data class Shot(val text: String, val done: Boolean)

@Composable
fun ShotsTab(store: Store) {
    val shots = remember {
        mutableStateListOf<Shot>().apply {
            store.get("shots").lines().filter { it.length > 2 }.forEach { add(Shot(it.substring(2), it[0] == '1')) }
        }
    }
    var input by remember { mutableStateOf("") }
    fun save() = store.put("shots", shots.joinToString("\n") { (if (it.done) "1|" else "0|") + it.text.replace("\n", " ") })

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Şot list", style = MaterialTheme.typography.headlineMedium)
        Text("${shots.count { it.done }}/${shots.size} surata düşdi")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), label = { Text("Täze sahna") }, singleLine = true)
            Button(onClick = {
                if (input.isNotBlank()) { shots.add(Shot(input.trim(), false)); input = ""; save() }
            }) { Text("+") }
        }
        TextButton(onClick = {
            for (i in shots.indices) shots[i] = shots[i].copy(done = false)
            save()
        }) { Text("Belgileri arassala") }
        LazyColumn {
            itemsIndexed(shots) { i, s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = s.done, onCheckedChange = { shots[i] = s.copy(done = it); save() })
                    Text(s.text, Modifier.weight(1f))
                    TextButton(onClick = { shots.removeAt(i); save() }) { Text("✕") }
                }
            }
        }
    }
}
