package com.musicfree.alice

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val acc = Color(0xFFFFDB4D)
private val bg = Color(0xFF000000)
private val pan = Color(0xFF1A1A1D)
private val txt = Color(0xFFFFFFFF)
private val sub = Color(0xFF93939B)
private val ok = Color(0xFF22C55E)
private val err = Color(0xFFEF4444)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

@Composable
fun App() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("mf", Context.MODE_PRIVATE) }
    val adb = remember { Adb() }
    val scope = rememberCoroutineScope()

    var host by remember { mutableStateOf(prefs.getString("host", "192.168.1.100")!!) }
    var port by remember { mutableStateOf(prefs.getString("port", "5555")!!) }
    var cmdPlay by remember { mutableStateOf(prefs.getString("play", "am start -a android.intent.action.VIEW -d {uri}")!!) }
    var connected by remember { mutableStateOf(false) }
    var logs by remember { mutableStateOf(listOf<String>()) }
    var query by remember { mutableStateOf("") }
    var test by remember { mutableStateOf("echo hi") }
    var tab by remember { mutableStateOf(0) }

    fun log(s: String) { logs = (logs + s).takeLast(150) }
    fun run(s: String) {
        log("→ $s")
        scope.launch {
            try {
                val r = withContext(Dispatchers.IO) { adb.shell(s) }
                log("← ${r.trim().take(200).ifEmpty { "(ok)" }}")
            } catch (e: Exception) { log("✗ ${e.message}") }
        }
    }
    fun save() {
        prefs.edit().putString("host", host).putString("port", port).putString("play", cmdPlay).apply()
        log("✓ сохранено")
    }

    Scaffold(containerColor = bg, bottomBar = {
        Row(Modifier.fillMaxWidth().background(pan).padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("Дом", "Лог", "Настр").forEachIndexed { i, n ->
                Text(n, color = if (tab == i) acc else sub,
                    modifier = Modifier.clickable { tab = i }.padding(12.dp), fontWeight = FontWeight.Bold)
            }
        }
    }) { p ->
        Column(Modifier.padding(p).fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Music Free", color = txt, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Spacer(Modifier.weight(1f))
                Text(
                    if (connected) "● подключено" else "● отключено",
                    color = if (connected) ok else err,
                    modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(pan)
                        .clickable {
                            if (connected) { adb.close(); connected = false; log("отключено") }
                            else scope.launch {
                                log("подключение $host:$port…")
                                try {
                                    withContext(Dispatchers.IO) { adb.connect(host, port.toIntOrNull() ?: 5555) }
                                    connected = true; log("✓ подключено")
                                } catch (e: Exception) { log("✗ ${e.message}") }
                            }
                        }.padding(horizontal = 10.dp, vertical = 6.dp),
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(16.dp))

            when (tab) {
                0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Comp(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text("Что включить?", color = txt, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(10.dp))
                                Inp(query, { query = it }, "Кино — Группа крови")
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Btn("▶ Включить", Modifier.weight(1f), true) {
                                        if (query.isNotBlank()) run(cmdPlay.replace("{uri}", "'" + query.replace("'", "'\\''") + "'"))
                                    }
                                    Btn("⏸", Modifier.weight(1f), false) { run("input keyevent 127") }
                                    Btn("⏭", Modifier.weight(1f), false) { run("input keyevent 87") }
                                    Btn("⏮", Modifier.weight(1f), false) { run("input keyevent 88") }
                                }
                            }
                        }
                    }
                    item {
                        Comp(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text("Громкость", color = txt, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(20, 40, 60, 80, 100).forEach { v ->
                                        Btn("$v", Modifier.weight(1f), false) { run("media volume --stream 3 --set $v") }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> Column {
                    Comp(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Inp(test, { test = it }, "shell команда")
                            Spacer(Modifier.height(8.dp))
                            Btn("Выполнить", Modifier.fillMaxWidth(), true) { run(test) }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Comp(Modifier.fillMaxSize()) {
                        LazyColumn(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            items(logs.reversed()) { l ->
                                Text(l, color = when {
                                    l.startsWith("✗") -> err
                                    l.startsWith("✓") || l.startsWith("←") -> ok
                                    else -> sub
                                }, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
                2 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { Lbl("IP колонки"); Inp(host, { host = it }, "192.168.1.100") }
                    item { Lbl("ADB порт"); Inp(port, { port = it }, "5555") }
                    item { Lbl("Шаблон play (используй {uri})"); Inp(cmdPlay, { cmdPlay = it }, "") }
                    item { Btn("💾 Сохранить", Modifier.fillMaxWidth(), true) { save() } }
                }
            }
        }
    }
}

@Composable fun Comp(m: Modifier, c: @Composable () -> Unit) {
    Box(m.clip(RoundedCornerShape(14.dp)).background(pan)) { c() }
}
@Composable fun Lbl(s: String) { Text(s, color = sub, fontSize = 12.sp) }
@Composable fun Inp(v: String, on: (String) -> Unit, ph: String) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(bg).padding(12.dp)) {
        if (v.isEmpty()) Text(ph, color = Color(0xFF66666E), fontSize = 14.sp)
        BasicTextField(v, on, textStyle = TextStyle(color = txt, fontSize = 14.sp), singleLine = true, modifier = Modifier.fillMaxWidth())
    }
}
@Composable fun Btn(t: String, m: Modifier, primary: Boolean, on: () -> Unit) {
    Box(m.clip(RoundedCornerShape(10.dp)).background(if (primary) acc else Color(0xFF26262A)).clickable { on() }.padding(vertical = 12.dp),
        contentAlignment = Alignment.Center) {
        Text(t, color = if (primary) Color.Black else txt, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}
