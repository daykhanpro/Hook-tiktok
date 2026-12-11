package tm.creator.studio

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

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

@Composable
fun PrompterTab(text: String) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var play by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(3f) }
    var size by remember { mutableFloatStateOf(32f) }
    var mirror by remember { mutableStateOf(false) }
    val view = LocalView.current

    DisposableEffect(play) {
        view.keepScreenOn = play
        onDispose { view.keepScreenOn = false }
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

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black)) {
            Text(
                if (text.isBlank()) "Skript tabynda tekst ýaz" else text,
                color = Color.White,
                fontSize = size.sp,
                lineHeight = (size * 1.4f).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer(scaleX = if (mirror) -1f else 1f)
                    .verticalScroll(scroll)
                    .padding(horizontal = 20.dp, vertical = 120.dp)
            )
        }
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { play = !play }) { Text(if (play) "⏸ Duruz" else "▶ Başla") }
                OutlinedButton(onClick = { play = false; scope.launch { scroll.scrollTo(0) } }) { Text("⏮ Başdan") }
                FilterChip(selected = mirror, onClick = { mirror = !mirror }, label = { Text("Aýna") })
            }
            Text("Tizlik")
            Slider(value = speed, onValueChange = { speed = it }, valueRange = 1f..10f)
            Text("Harp ölçegi")
            Slider(value = size, onValueChange = { size = it }, valueRange = 20f..60f)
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
