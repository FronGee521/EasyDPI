package dev.easydpi.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.easydpi.app.R

import dev.easydpi.app.data.*
import dev.easydpi.app.network.ByeDpiHevEngine
import dev.easydpi.app.network.EngineRuntime
import dev.easydpi.app.network.EngineStatus
import dev.easydpi.app.network.ScanRuntime
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class Screen { HOME, SETTINGS, PLATFORMS, HOSTS, PROFILES, SCAN, LOGS, ABOUT }

private data class Item(
    val icon: Int?,
    val title: String,
    val desc: String,
    val value: String? = null,
    val chevron: Boolean = true,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

@Composable
fun EasyDpiApp(vm: EasyDpiViewModel, onStart: () -> Unit, onStop: () -> Unit, onExit: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val enabled by vm.enabledPlatforms.collectAsState()
    val hosts by vm.hosts.collectAsState()
    val profiles by vm.profiles.collectAsState()
    val logs by EngineRuntime.logs.collectAsState()
    val status by EngineRuntime.status.collectAsState()
    val scan by ScanRuntime.state.collectAsState()
    val context = LocalContext.current
    val t = Tr(settings.language == "RU")

    var screen by remember { mutableStateOf(Screen.HOME) }
    // Keep an independent selection for each menu. This prevents recompositions caused by
    // settings/data updates from resetting the highlighted row to the first item.
    val selectedByScreen = remember { mutableStateMapOf<Screen, Int>() }
    val selected = selectedByScreen[screen] ?: 0
    var typing by remember { mutableStateOf(false) }
    var hostInput by remember { mutableStateOf("") }
    var profileName by remember { mutableStateOf("") }
    var profileArgs by remember { mutableStateOf(DEFAULT_BYEDPI_ARGS) }
    val scroll = rememberScrollState()
    val panelScroll = rememberScrollState()

    BackHandler(enabled = screen != Screen.HOME) {
        screen = if (screen == Screen.PLATFORMS || screen == Screen.HOSTS || screen == Screen.PROFILES || screen == Screen.SCAN)
            Screen.SETTINGS else Screen.HOME
    }

    val running = status == EngineStatus.Running
    val busy = status == EngineStatus.Starting || status == EngineStatus.Stopping
    val items: List<Item> = when (screen) {
        Screen.HOME -> listOf(
            Item(if (running || status == EngineStatus.Stopping) R.drawable.ic_stop else R.drawable.ic_play,
                if (running || status == EngineStatus.Stopping) t.s("Stop", "Остановить") else t.s("Start", "Запустить"),
                if (running) t.s("Turn off this connection.", "Выключить это подключение.")
                else t.s("Turn on the connection using the selected settings.", "Включить подключение с выбранными параметрами."),
                enabled = !busy) { if (running) onStop() else onStart() },
            Item(R.drawable.ic_settings, t.s("Settings", "Настройки"),
                t.s("Language and connection preferences.", "Язык и параметры подключения.")) { screen = Screen.SETTINGS },
            Item(R.drawable.ic_logs, t.s("Activity", "События"),
                t.s("Connection events and network checks.", "История подключения и проверка интернета.")) { screen = Screen.LOGS },
            Item(R.drawable.ic_info, t.s("About", "О программе"),
                t.s("Version, components and licenses.", "Версия, компоненты и лицензии.")) { screen = Screen.ABOUT },
            Item(R.drawable.ic_exit, t.s("Exit", "Выход"),
                t.s("Close the application.", "Закрыть приложение.")) { onExit() }
        )
        Screen.SETTINGS -> listOf(
            Item(null, t.s("Language", "Язык"), t.s("Switch the interface language.", "Сменить язык интерфейса."),
                value = settings.language) {
                vm.updateSettings { it.copy(language = if (it.language == "RU") "EN" else "RU") }
            },
            Item(null, t.s("Traffic mode", "Какие сайты обрабатывать"),
                t.s("All sites: use the selected settings everywhere. Selected sites: use them only for sites in your lists. Automatic: apply them after a connection problem is detected.",
                    "Все сайты: применять выбранные настройки ко всем сайтам. Выбранные сайты: только к адресам из ваших списков. Автоматически: применять после сбоя соединения."),
                value = when (settings.scope) { "LISTS" -> t.s("Selected", "Выбранные"); "AUTO" -> t.s("Automatic", "Автоматически"); else -> t.s("All", "Все") }) {
                vm.updateSettings { it.copy(scope = when (it.scope) { "ALL" -> "LISTS"; "LISTS" -> "AUTO"; else -> "ALL" }) }
            },
            Item(null, t.s("Fast connection mode", "Быстрые соединения"),
                t.s("Disable: some apps switch to the usual connection method. Allow: leave this traffic unchanged. Alternate: use an additional processing method.",
                    "Отключить: некоторые приложения перейдут на обычный способ соединения. Разрешить: не менять такие соединения. Альтернативный: использовать дополнительную обработку."),
                value = when (settings.quic) { "PASS" -> t.s("Allow", "Разрешить"); "FAKE" -> t.s("Alternate", "Альтернативный"); else -> t.s("Disable", "Отключить") }) {
                vm.updateSettings { it.copy(quic = when (it.quic) { "BLOCK" -> "PASS"; "PASS" -> "FAKE"; else -> "BLOCK" }) }
            },
            Item(null, t.s("Presets", "Наборы настроек"), t.s("Saved sets of connection settings.", "Сохранённые наборы параметров подключения.")) { screen = Screen.PROFILES },
            Item(null, t.s("Find suitable settings", "Подобрать настройки"), t.s("Check available presets and save the one with the best test result.",
                "Проверить варианты настроек и сохранить вариант с лучшим результатом теста.")) { screen = Screen.SCAN },
            Item(null, t.s("Site lists", "Список сайтов"), t.s("Choose which popular sites should be included in your list.",
                "Выберите популярные сайты, которые нужно добавить в список.")) { screen = Screen.PLATFORMS },
            Item(null, t.s("Site addresses", "Адреса сайтов"), t.s("Add or remove website addresses.",
                "Добавляйте и удаляйте адреса сайтов.")) { screen = Screen.HOSTS }
        )
        Screen.PLATFORMS -> defaultPlatforms.map { p ->
            val on = p.id in enabled
            Item(null, p.displayName, t.s("Select to turn this item on or off.", "Нажмите, чтобы включить или выключить."),
                value = if (on) "ON" else "OFF", chevron = false) { vm.setPlatform(p.id, !on) }
        }
        Screen.HOSTS -> listOf(
            Item(null, t.s("Add website", "Добавить сайт"), t.s("Save the website address entered above.", "Сохранить адрес сайта, введённый выше.")) {
                val host = hostInput.trim().lowercase().removePrefix("https://").removePrefix("http://").substringBefore("/")
                val valid = host.length in 1..253 && host.split(".").all {
                    it.isNotBlank() && it.length <= 63 && it.first().isLetterOrDigit() && it.last().isLetterOrDigit() &&
                        it.all { c -> c.isLetterOrDigit() || c == '-' }
                }
                if (valid) { vm.addHost(host); hostInput = "" }
                else EngineRuntime.log("hosts: invalid hostname")
            }
        ) + hosts.map { h ->
            Item(null, h.hostname, t.s("Select to remove this address.", "Нажмите, чтобы удалить этот адрес."),
                value = t.s("remove", "удалить"), chevron = false) { vm.removeHost(h.hostname) }
        }
        Screen.PROFILES -> listOf(
            Item(null, t.s("Save preset", "Сохранить набор"),
                t.s("Save the name and optional advanced parameters.", "Сохранить название и дополнительные параметры.")) {
                val name = profileName.trim().replace("|", " ")
                val readableId = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
                val id = readableId.ifBlank { "profile-${name.hashCode().toString(16).replace("-", "m")}" }
                if (name.isNotEmpty() && name.length <= 32 && profileArgs.isNotBlank()) {
                    vm.saveProfile(StrategyProfile(id, name, profileArgs.trim())); profileName = ""
                }
            }
        ) + profiles.map { p ->
            Item(null, p.name, p.args, value = if (p.id == settings.defaultProfileId) "●" else null, chevron = false) {
                vm.updateSettings { it.copy(defaultProfileId = p.id) }
            }
        } + (if (settings.defaultProfileId != "default") listOf(
            Item(null, t.s("Delete selected preset", "Удалить выбранный набор"),
                t.s("Delete this preset and use the standard settings.", "Удалить этот набор и вернуться к обычным настройкам.")) {
                vm.removeProfile(settings.defaultProfileId)
            }) else emptyList())
        Screen.SCAN -> listOf(
            Item(null, if (scan.running) t.s("Stop scan", "Остановить подбор") else t.s("Start scan", "Начать подбор"),
                t.s("Checks the available settings using the sites in your list.", "Проверяет варианты настроек на сайтах из вашего списка.")) {
                if (scan.running) vm.stopScan() else vm.startScan()
            }
        ) + scan.results.map { r ->
            Item(null, "${r.ok}/${r.total}", r.error ?: r.args.ifBlank { t.s("(no bypass)", "(без обхода)") },
                value = if (r.error != null) "err" else "${r.ms} ms", chevron = false) {
                if (r.error == null && r.args.isNotBlank()) {
                    val id = "scan-" + r.args.hashCode().toString(16).replace("-", "m")
                    vm.saveProfile(StrategyProfile(id, "Scan ${r.ok}of${r.total}", r.args))
                    vm.updateSettings { it.copy(defaultProfileId = id) }
                    EngineRuntime.log("scan: saved profile $id: ${r.args}")
                }
            }
        }
        Screen.LOGS -> listOf(
            Item(null, t.s("Run network check", "Проверить сеть"), t.s("Check whether the internet connection and site lookup work.", "Проверить, работает ли интернет и открываются ли адреса сайтов.")) { vm.runDiagnostics() },
            Item(null, t.s("Copy log", "Копировать журнал"), t.s("Copy all lines to the clipboard.", "Скопировать все строки в буфер обмена.")) {
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("EasyDPI log", logs.joinToString("\n")))
            },
            Item(null, t.s("Clear log", "Очистить журнал"), t.s("Remove all log lines.", "Удалить все строки журнала.")) { vm.clearLogs() }
        )
        Screen.ABOUT -> listOf(
            Item(R.drawable.ic_back, t.s("Back", "Назад"),
                t.s("Return to the main menu.", "Вернуться в главное меню.")) { screen = Screen.HOME }
        )
    }
    val sel = selected.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val desc = when (screen) {
        Screen.ABOUT -> t.s("Open source components keep their own licenses.", "Открытые компоненты сохраняют свои лицензии.")
        else -> items.getOrNull(sel)?.desc ?: ""
    }

    LaunchedEffect(logs.size, screen) { if (screen == Screen.LOGS) { scroll.scrollTo(scroll.maxValue); panelScroll.scrollTo(panelScroll.maxValue) } }

    val extra: (@Composable () -> Unit)? = when (screen) {
        Screen.HOSTS -> ({
            Field(hostInput, { hostInput = it }, "example.org") { typing = it }
            Spacer(Modifier.height(8.dp))
        })
        Screen.PROFILES -> ({
            Field(profileName, { profileName = it }, t.s("Preset name", "Название набора")) { typing = it }
            Spacer(Modifier.height(6.dp))
            Field(profileArgs, { profileArgs = it }, t.s("Advanced options (usually leave unchanged)", "Дополнительные параметры (обычно менять не нужно)")) { typing = it }
            Spacer(Modifier.height(8.dp))
        })
        else -> null
    }
    val panel: (@Composable () -> Unit)? = when (screen) {
        Screen.SCAN -> ({
            val line = if (scan.running) "${scan.done + 1}/${scan.total}: ${scan.current}"
                else if (scan.results.isEmpty()) t.s("Press Start. Takes a few minutes.", "Нажмите «Начать». Займёт несколько минут.")
                else t.s("Done. The best strategy was selected automatically. OK on a row selects it instead.", "Готово. Лучшая стратегия выбрана автоматически. OK на строке выбирает другую.")
            Text(line, color = Ui.DIM, fontFamily = Ui.MONO, fontSize = 12.sp, lineHeight = 17.sp)
        })
        Screen.LOGS -> ({
            if (logs.isEmpty()) Text(t.s("No events yet.", "Пока нет событий."), color = Ui.DIM, fontFamily = Ui.MONO, fontSize = 12.sp)
            logs.forEach { Text(it, color = Ui.FG, fontFamily = Ui.MONO, fontSize = 11.sp, lineHeight = 15.sp) }
        })
        Screen.ABOUT -> ({
            val missing = ByeDpiHevEngine.missingComponents(context)
            val lines = listOf(
                "EasyDPI ${vm.version}",
                t.s("Proxy: ByeDPI (MIT)", "Прокси: ByeDPI (MIT)"),
                t.s("Tunnel: hev-socks5-tunnel (MIT)", "Туннель: hev-socks5-tunnel (MIT)"),
                if (missing.isEmpty()) t.s("Required files: available", "Необходимые файлы: найдены")
                else t.s("Required files are missing: ", "Не найдены необходимые файлы: ") + missing.joinToString()
            )
            lines.forEach { Text(it, color = Ui.FG, fontFamily = Ui.MONO, fontSize = 13.sp, modifier = Modifier.padding(vertical = 3.dp)) }
        })
        else -> null
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(screen) { runCatching { focus.requestFocus() } }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(Ui.BG).windowInsetsPadding(WindowInsets.safeDrawing)
            .onKeyEvent { e ->
                if (typing || e.type != KeyEventType.KeyDown || items.isEmpty()) false
                else when (e.key) {
                    Key.DirectionDown -> { selectedByScreen[screen] = (sel + 1).coerceAtMost(items.lastIndex); true }
                    Key.DirectionUp -> { selectedByScreen[screen] = (sel - 1).coerceAtLeast(0); true }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        items[sel].takeIf { it.enabled }?.onClick?.invoke(); true
                    }
                    else -> false
                }
            }
            .focusRequester(focus).focusable()
    ) {
        Shell(
            tv = maxWidth >= 700.dp, t = t, status = status, version = vm.version,
            items = items, selected = sel, desc = desc,
            onTap = { i -> selectedByScreen[screen] = i; if (items[i].enabled) items[i].onClick() },
            extra = extra, panel = panel, showGlobe = panel == null,
            scroll = scroll, panelScroll = panelScroll
        )
    }
}

@Composable
private fun Shell(
    tv: Boolean, t: Tr, status: EngineStatus, version: String,
    items: List<Item>, selected: Int, desc: String, onTap: (Int) -> Unit,
    extra: (@Composable () -> Unit)?, panel: (@Composable () -> Unit)?, showGlobe: Boolean,
    scroll: ScrollState, panelScroll: ScrollState
) {
    val statusText = when (status) {
        EngineStatus.Stopped -> t.s("Stopped", "Остановлен")
        EngineStatus.Starting -> t.s("Connecting", "Подключение")
        EngineStatus.Running -> t.s("Tunnel is on", "Подключение включено")
        EngineStatus.Stopping -> t.s("Disconnecting", "Отключение")
        is EngineStatus.Failed -> t.s("Could not connect", "Не удалось подключиться")
    }
    if (tv) {
        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Clock(); Spacer(Modifier.width(10.dp)); Glyph(R.drawable.ic_wifi, 22.dp, Ui.FG)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Brand(true)
                Spacer(Modifier.weight(1f))
                VRule(86.dp); Spacer(Modifier.width(28.dp))
                Column(Modifier.width(300.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t.s("Status:", "Статус:"), Modifier.width(112.dp), color = Ui.FG, fontFamily = Ui.MONO, fontSize = 18.sp)
                        Chip(statusText, 18)
                    }
                    Spacer(Modifier.height(6.dp)); KV(t.s("Mode:", "Режим:"), t.s("Local", "Локальный"), 112.dp, 18)
                    Spacer(Modifier.height(6.dp)); KV(t.s("Version:", "Версия:"), version, 112.dp, 18)
                }
            }
            Spacer(Modifier.height(16.dp)); HRule()
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.weight(1.15f).fillMaxHeight().verticalScroll(scroll).padding(vertical = 10.dp)) {
                    extra?.invoke(); MenuList(items, selected, true, onTap)
                }
                Box(Modifier.weight(1f).fillMaxHeight().padding(start = 24.dp), contentAlignment = Alignment.Center) {
                    if (panel != null) Column(Modifier.fillMaxSize().verticalScroll(panelScroll).padding(vertical = 10.dp)) { panel() }
                    else if (showGlobe) Icon(painterResource(R.drawable.globe_ascii), null, Modifier.size(300.dp, 262.dp), tint = Ui.FG)
                }
            }
            HRule(); Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.Top) {
                Text(desc, Modifier.weight(1f).padding(end = 24.dp), color = Ui.DIM, fontFamily = Ui.MONO, fontSize = 18.sp, lineHeight = 26.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KeyCap { Text("OK", color = Ui.BG, fontFamily = Ui.MONO, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                    Spacer(Modifier.width(10.dp)); Text(t.s("Select", "Выбор"), color = Ui.DIM, fontFamily = Ui.MONO, fontSize = 16.sp)
                    Spacer(Modifier.width(28.dp))
                    KeyCap { Glyph(R.drawable.ic_back, 18.dp, Ui.BG) }
                    Spacer(Modifier.width(10.dp)); Text(t.s("Back", "Назад"), color = Ui.DIM, fontFamily = Ui.MONO, fontSize = 16.sp)
                }
            }
        }
    } else {
        Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
            Spacer(Modifier.height(36.dp))
            Brand(false)
            Spacer(Modifier.height(22.dp))
            Column(Modifier.fillMaxWidth().border(1.5.dp, Ui.RULE, RectangleShape).padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Glyph(R.drawable.ic_dot, 16.dp, Ui.FG)
                    Spacer(Modifier.width(2.dp))
                    Text(t.s("Status:", "Статус:"), color = Ui.FG, fontFamily = Ui.MONO, fontSize = 14.sp)
                    Spacer(Modifier.weight(1f)); Chip(statusText, 14)
                }
                Spacer(Modifier.height(6.dp)); KV(t.s("Mode:", "Режим:"), t.s("Local", "Локальный"), 108.dp, 14)
                Spacer(Modifier.height(6.dp)); KV(t.s("Version:", "Версия:"), version, 108.dp, 14)
            }
            Spacer(Modifier.height(18.dp))
            Column(Modifier.weight(1f).verticalScroll(scroll)) {
                extra?.invoke(); MenuList(items, selected, false, onTap)
                if (panel != null) { Spacer(Modifier.height(8.dp)); panel() }
            }
            Spacer(Modifier.height(10.dp)); HRule(); Spacer(Modifier.height(10.dp))
            Text(desc, Modifier.fillMaxWidth().heightIn(min = 34.dp), color = Ui.DIM, fontFamily = Ui.MONO, fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(10.dp))
            Text("↑↓ ${t.s("Select", "Выбор")} • OK ${t.s("Confirm", "Подтвердить")}", Modifier.fillMaxWidth(),
                color = Ui.DIM, fontFamily = Ui.MONO, fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun MenuList(items: List<Item>, selected: Int, tv: Boolean, onTap: (Int) -> Unit) {
    items.forEachIndexed { i, item ->
        val on = i == selected
        val fg = when { on -> Ui.BG; item.enabled -> Ui.FG; else -> Ui.DIM }
        Row(
            Modifier.fillMaxWidth().height(if (tv) 44.dp else 38.dp)
                .background(if (on) Ui.SEL else Color.Transparent)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTap(i) }
                .padding(horizontal = if (tv) 16.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(if (tv) 56.dp else 40.dp)) {
                item.icon?.let { Glyph(it, if (tv) 24.dp else 20.dp, fg) }
            }
            Text(item.title, Modifier.weight(1f), color = fg, fontFamily = Ui.MONO, fontSize = if (tv) 20.sp else 15.sp, maxLines = 1)
            item.value?.let {
                Text(it, color = fg, fontFamily = Ui.MONO, fontSize = if (tv) 16.sp else 12.sp)
                Spacer(Modifier.width(10.dp))
            }
            if (item.chevron) Glyph(R.drawable.ic_chevron, if (tv) 22.dp else 18.dp, fg)
        }
    }
}

@Composable
private fun Brand(tv: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.logo_easydpi), null,
            Modifier.size(if (tv) 132.dp else 78.dp, if (tv) 110.dp else 65.dp), tint = Ui.FG)
        Spacer(Modifier.width(if (tv) 24.dp else 14.dp))
        VRule(if (tv) 86.dp else 58.dp)
        Spacer(Modifier.width(if (tv) 28.dp else 14.dp))
        Column {
            Text("EasyDPI", color = Ui.FG, fontFamily = Ui.MONO, fontWeight = FontWeight.Bold, fontSize = if (tv) 44.sp else 30.sp)
            Text("Connection settings", color = Ui.DIM, fontFamily = Ui.MONO, fontSize = if (tv) 22.sp else 13.sp)
        }
    }
}

@Composable private fun HRule() = Box(Modifier.fillMaxWidth().height(1.5.dp).background(Ui.RULE))
@Composable private fun VRule(h: Dp) = Box(Modifier.width(1.5.dp).height(h).background(Ui.RULE))
@Composable private fun Glyph(res: Int, size: Dp, tint: Color) = Icon(painterResource(res), null, Modifier.size(size), tint = tint)

@Composable
private fun Chip(text: String, sp: Int) {
    Box(Modifier.background(Ui.CHIP, RoundedCornerShape(3.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) {
        Text(text, color = Ui.FG, fontFamily = Ui.MONO, fontSize = sp.sp)
    }
}

@Composable
private fun KV(k: String, v: String, keyWidth: Dp, sp: Int) {
    Row {
        Text(k, Modifier.width(keyWidth), color = Ui.FG, fontFamily = Ui.MONO, fontSize = sp.sp)
        Text(v, color = Ui.FG, fontFamily = Ui.MONO, fontSize = sp.sp)
    }
}

@Composable
private fun KeyCap(content: @Composable () -> Unit) {
    Box(Modifier.background(Ui.FG, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 3.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun Clock() {
    fun now() = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    var text by remember { mutableStateOf(now()) }
    LaunchedEffect(Unit) { while (true) { text = now(); delay(60_000 - System.currentTimeMillis() % 60_000) } }
    Text(text, color = Ui.FG, fontFamily = Ui.MONO, fontSize = 16.sp)
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, hint: String, onFocus: (Boolean) -> Unit) {
    BasicTextField(
        value, onChange,
        Modifier.fillMaxWidth().onFocusChanged { onFocus(it.isFocused) }
            .border(1.5.dp, Ui.RULE, RectangleShape).padding(horizontal = 12.dp, vertical = 9.dp),
        textStyle = TextStyle(color = Ui.FG, fontFamily = Ui.MONO, fontSize = 14.sp),
        cursorBrush = SolidColor(Ui.FG), singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onFocus(false) }),
        decorationBox = { inner ->
            if (value.isEmpty()) Text(hint, color = Ui.DIM, fontFamily = Ui.MONO, fontSize = 14.sp)
            inner()
        }
    )
}
