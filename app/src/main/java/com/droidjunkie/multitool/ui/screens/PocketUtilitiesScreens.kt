package com.droidjunkie.multitool.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.core.TorchMorseController
import com.droidjunkie.multitool.data.IntervalTimerEntity
import com.droidjunkie.multitool.data.LedgerEntryEntity
import com.droidjunkie.multitool.data.MultiToolDatabase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.TimeUnit

// =================================================================================================
// 1. INTERVALS & BENCH (Sub-Tabs: Intervals | Pocket Bench)
// =================================================================================================

@Composable
fun IntervalsBenchScreen(
    database: MultiToolDatabase,
    keepScreenOn: Boolean,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf("Intervals", "Pocket Bench"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        when (selectedTab) {
            0 -> IntervalsTab(database = database, onShowMessage = onShowMessage)
            else -> PocketBenchTab(
                keepScreenOn = keepScreenOn,
                onToggleKeepScreenOn = onToggleKeepScreenOn
            )
        }
    }
}

@Composable
private fun IntervalsTab(
    database: MultiToolDatabase,
    onShowMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val dao = remember(database) { database.intervalTimerDao() }
    val timers by dao.observeAll().collectAsStateWithLifecycle(emptyList())

    var title by rememberSaveable { mutableStateOf("") }
    var daysText by rememberSaveable { mutableStateOf("90") }
    var notes by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Maintenance Interval Timers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task (e.g. HVAC Filter, Oil Change, Backup)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = daysText,
                        onValueChange = { daysText = it.filter { c -> c.isDigit() } },
                        label = { Text("Interval (days)") },
                        modifier = Modifier.width(140.dp),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes / Part #") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Button(
                    onClick = {
                        val days = (daysText.toIntOrNull() ?: 30).coerceAtLeast(1)
                        scope.launch {
                            dao.insert(
                                IntervalTimerEntity(
                                    title = title.trim(),
                                    intervalDays = days,
                                    notes = notes.trim()
                                )
                            )
                            title = ""
                            notes = ""
                            onShowMessage("Added $days-day interval")
                        }
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Interval")
                }
            }
        }

        item {
            SectionHeader(
                title = "Active Intervals (${timers.size})",
                showClear = timers.isNotEmpty(),
                onClear = { scope.launch { dao.clearAll() } }
            )
        }

        if (timers.isEmpty()) {
            item { EmptyStateCard("Track recurring offline maintenance intervals with progress bars and one-tap resets.") }
        } else {
            items(timers, key = { it.id }) { timer ->
                val elapsedDays = TimeUnit.MILLISECONDS.toDays(
                    (System.currentTimeMillis() - timer.lastResetMillis).coerceAtLeast(0L)
                ).toInt()
                val remaining = timer.intervalDays - elapsedDays
                val progress = (elapsedDays.toFloat() / timer.intervalDays.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(timer.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (remaining >= 0) "$remaining of ${timer.intervalDays} days remaining"
                                    else "Overdue by ${-remaining} day(s)!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (remaining <= 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(onClick = {
                                scope.launch {
                                    dao.update(timer.copy(lastResetMillis = System.currentTimeMillis()))
                                    onShowMessage("Reset '${timer.title}' to Day 0")
                                }
                            }) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Reset")
                            }
                            IconButton(onClick = { scope.launch { dao.deleteById(timer.id) } }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete")
                            }
                        }
                        AccentProgressBar(progress = progress)
                        if (timer.notes.isNotBlank()) {
                            Text(timer.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

private enum class ConverterCategory(val label: String) {
    LENGTH("Length"),
    MASS("Mass"),
    TEMP("Temp"),
    DATA("Data"),
    RATIO("Ratio")
}

@Composable
private fun PocketBenchTab(
    keepScreenOn: Boolean,
    onToggleKeepScreenOn: (Boolean) -> Unit
) {
    // Stopwatch state
    var running by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var laps by remember { mutableStateOf<List<Long>>(emptyList()) }

    LaunchedEffect(running) {
        var lastTick = System.currentTimeMillis()
        while (running && isActive) {
            delay(33L)
            val now = System.currentTimeMillis()
            elapsedMs += (now - lastTick)
            lastTick = now
        }
    }

    // Converter state
    var convCat by rememberSaveable { mutableStateOf(ConverterCategory.LENGTH) }
    var convInput by rememberSaveable { mutableStateOf("10") }
    var ratioA by rememberSaveable { mutableStateOf("16") }
    var ratioB by rememberSaveable { mutableStateOf("9") }
    var ratioTargetA by rememberSaveable { mutableStateOf("1920") }

    val inputVal = convInput.toDoubleOrNull() ?: 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Keep Screen Awake (Wake-Lock)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Applies FLAG_KEEP_SCREEN_ON while working on the bench.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = keepScreenOn, onCheckedChange = onToggleKeepScreenOn)
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Lap Stopwatch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = formatStopwatch(elapsedMs),
                        style = MaterialTheme.typography.displaySmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { running = !running }, modifier = Modifier.weight(1f)) {
                            Icon(if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (running) "Pause" else "Start")
                        }
                        FilledTonalButton(
                            onClick = { laps = listOf(elapsedMs) + laps },
                            enabled = elapsedMs > 0L
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Lap")
                        }
                        OutlinedButton(
                            onClick = {
                                running = false
                                elapsedMs = 0L
                                laps = emptyList()
                            }
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Reset")
                        }
                    }

                    if (laps.isNotEmpty()) {
                        HorizontalDivider()
                        laps.take(8).forEachIndexed { idx, lapMs ->
                            val lapNumber = laps.size - idx
                            val prev = laps.getOrNull(idx + 1) ?: 0L
                            KeyValueRow(
                                label = "Lap $lapNumber",
                                value = "${formatStopwatch(lapMs)}  (+${formatStopwatch(lapMs - prev)})"
                            )
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Offline Unit & Ratio Converter", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ConverterCategory.entries.forEach { cat ->
                            FilterChip(selected = convCat == cat, onClick = { convCat = cat }, label = { Text(cat.label) })
                        }
                    }

                    if (convCat == ConverterCategory.RATIO) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = ratioA, onValueChange = { ratioA = it }, label = { Text("A") }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(value = ratioB, onValueChange = { ratioB = it }, label = { Text("B") }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(value = ratioTargetA, onValueChange = { ratioTargetA = it }, label = { Text("New A") }, modifier = Modifier.weight(1f), singleLine = true)
                        }
                        val a = ratioA.toDoubleOrNull() ?: 0.0
                        val b = ratioB.toDoubleOrNull() ?: 0.0
                        val target = ratioTargetA.toDoubleOrNull() ?: 0.0
                        val solvedB = if (a != 0.0) (target * b) / a else 0.0
                        KeyValueRow("Scaled Result (New B)", String.format(Locale.US, "%.2f", solvedB))
                    } else {
                        OutlinedTextField(
                            value = convInput,
                            onValueChange = { convInput = it },
                            label = { Text("Input Value") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        HorizontalDivider()
                        when (convCat) {
                            ConverterCategory.LENGTH -> {
                                KeyValueRow("Meters -> Feet", String.format(Locale.US, "%.3f ft", inputVal * 3.28084))
                                KeyValueRow("Feet -> Meters", String.format(Locale.US, "%.3f m", inputVal / 3.28084))
                                KeyValueRow("Kilometers -> Miles", String.format(Locale.US, "%.3f mi", inputVal * 0.621371))
                                KeyValueRow("Inches -> Millimeters", String.format(Locale.US, "%.2f mm", inputVal * 25.4))
                            }
                            ConverterCategory.MASS -> {
                                KeyValueRow("Kilograms -> Pounds", String.format(Locale.US, "%.3f lb", inputVal * 2.20462))
                                KeyValueRow("Pounds -> Kilograms", String.format(Locale.US, "%.3f kg", inputVal / 2.20462))
                                KeyValueRow("Grams -> Ounces", String.format(Locale.US, "%.3f oz", inputVal * 0.035274))
                            }
                            ConverterCategory.TEMP -> {
                                KeyValueRow("°C -> °F", String.format(Locale.US, "%.2f °F", inputVal * 9.0 / 5.0 + 32.0))
                                KeyValueRow("°F -> °C", String.format(Locale.US, "%.2f °C", (inputVal - 32.0) * 5.0 / 9.0))
                                KeyValueRow("°C -> Kelvin", String.format(Locale.US, "%.2f K", inputVal + 273.15))
                            }
                            ConverterCategory.DATA -> {
                                KeyValueRow("MB -> MiB", String.format(Locale.US, "%.3f MiB", inputVal * 1_000_000.0 / 1_048_576.0))
                                KeyValueRow("GB -> GiB", String.format(Locale.US, "%.3f GiB", inputVal * 1_000_000_000.0 / 1_073_741_824.0))
                                KeyValueRow("Mbps -> MB/s", String.format(Locale.US, "%.3f MB/s", inputVal / 8.0))
                            }
                            ConverterCategory.RATIO -> Unit
                        }
                    }
                }
            }
        }
    }
}

private fun formatStopwatch(ms: Long): String {
    val minutes = (ms / 60_000L)
    val seconds = (ms % 60_000L) / 1000L
    val centis = (ms % 1000L) / 10L
    return String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
}

// =================================================================================================
// 2. OFFLINE LEDGER (Split-Bill & Tip + Tax/Discount + Room Scratchpad Expense Tally)
// =================================================================================================

@Composable
fun OfflineLedgerScreen(
    database: MultiToolDatabase,
    onShowMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val dao = remember(database) { database.ledgerEntryDao() }
    val entries by dao.observeAll().collectAsStateWithLifecycle(emptyList())

    // Split & Tip
    var billText by rememberSaveable { mutableStateOf("84.50") }
    var tipPercent by rememberSaveable { mutableFloatStateOf(18f) }
    var splitCount by rememberSaveable { mutableIntStateOf(2) }

    // Tax & Discount
    var listPriceText by rememberSaveable { mutableStateOf("120.00") }
    var discountPctText by rememberSaveable { mutableStateOf("20") }
    var taxPctText by rememberSaveable { mutableStateOf("8.25") }

    // Scratchpad
    var entryTitle by rememberSaveable { mutableStateOf("") }
    var entryAmount by rememberSaveable { mutableStateOf("") }
    var entryCategory by rememberSaveable { mutableStateOf("General") }

    val bill = billText.toDoubleOrNull() ?: 0.0
    val tipAmt = bill * (tipPercent / 100.0)
    val billGrand = bill + tipAmt
    val perPerson = billGrand / splitCount.coerceAtLeast(1)

    val listPrice = listPriceText.toDoubleOrNull() ?: 0.0
    val discPct = discountPctText.toDoubleOrNull() ?: 0.0
    val taxPct = taxPctText.toDoubleOrNull() ?: 0.0
    val savings = listPrice * (discPct / 100.0)
    val afterDisc = (listPrice - savings).coerceAtLeast(0.0)
    val taxAmt = afterDisc * (taxPct / 100.0)
    val finalPrice = afterDisc + taxAmt

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Split-Bill & Tip Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = billText,
                    onValueChange = { billText = it },
                    label = { Text("Bill Amount ($)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Text("Tip: ${tipPercent.toInt()}% (${formatCurrency("$", tipAmt)})", style = MaterialTheme.typography.labelMedium)
                Slider(value = tipPercent, onValueChange = { tipPercent = it }, valueRange = 0f..35f)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 18, 20, 25).forEach { pct ->
                        FilterChip(selected = tipPercent.toInt() == pct, onClick = { tipPercent = pct.toFloat() }, label = { Text("$pct%") })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Split Between: $splitCount", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { if (splitCount > 1) splitCount-- }) { Text("-") }
                        OutlinedButton(onClick = { splitCount++ }) { Text("+") }
                    }
                }
                HorizontalDivider()
                KeyValueRow("Grand Total", formatCurrency("$", billGrand))
                KeyValueRow("Per Person", formatCurrency("$", perPerson))
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tax & Discount Calculator", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = listPriceText, onValueChange = { listPriceText = it }, label = { Text("Price") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = discountPctText, onValueChange = { discountPctText = it }, label = { Text("Disc %") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = taxPctText, onValueChange = { taxPctText = it }, label = { Text("Tax %") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    KeyValueRow("Discount Savings", "-${formatCurrency("$", savings)}")
                    KeyValueRow("Sales Tax", "+${formatCurrency("$", taxAmt)}")
                    KeyValueRow("Final Out-the-Door Price", formatCurrency("$", finalPrice))
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Room Scratchpad Expense Tally", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = entryTitle, onValueChange = { entryTitle = it }, label = { Text("Item") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = entryAmount, onValueChange = { entryAmount = it }, label = { Text("Amount") }, modifier = Modifier.width(116.dp), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("General", "Food", "Parts", "Travel").forEach { cat ->
                            FilterChip(selected = entryCategory == cat, onClick = { entryCategory = cat }, label = { Text(cat) })
                        }
                    }
                    Button(
                        onClick = {
                            val amt = entryAmount.trim().toDoubleOrNull()
                            if (amt == null) {
                                onShowMessage("Enter a valid numeric amount")
                            } else {
                                scope.launch {
                                    dao.insert(
                                        LedgerEntryEntity(
                                            title = entryTitle.trim().ifBlank { entryCategory },
                                            amount = amt,
                                            category = entryCategory
                                        )
                                    )
                                    entryTitle = ""
                                    entryAmount = ""
                                }
                            }
                        },
                        enabled = entryAmount.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add to Tally")
                    }
                }
            }
        }

        item {
            val sum = entries.sumOf { it.amount }
            SectionHeader(
                title = "Ledger Tally (${entries.size} • ${formatCurrency("$", sum)})",
                showClear = entries.isNotEmpty(),
                onClear = { scope.launch { dao.clearAll() } }
            )
        }

        if (entries.isEmpty()) {
            item { EmptyStateCard("Quick offline expense entries are persisted locally in Room.") }
        } else {
            items(entries, key = { it.id }) { e ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(e.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("${e.category} • ${formatTimestamp(e.timestamp)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(formatCurrency("$", e.amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        IconButton(onClick = { scope.launch { dao.deleteById(e.id) } }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 3. TORCH & BEACON (Morse Transmitter + SOS Strobe + Full-Screen Emergency Beacon)
// =================================================================================================

@Composable
fun TorchBeaconScreen(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var torchOn by remember { mutableStateOf(false) }
    var morseText by rememberSaveable { mutableStateOf("SOS COLDSHELL") }
    var unitMs by rememberSaveable { mutableFloatStateOf(160f) }
    var activeSymbol by remember { mutableStateOf("") }
    var transmitJob by remember { mutableStateOf<Job?>(null) }

    var sosSpeedHz by rememberSaveable { mutableFloatStateOf(4f) }
    var strobeActive by remember { mutableStateOf(false) }
    var strobeJob by remember { mutableStateOf<Job?>(null) }

    var showBeaconDialog by remember { mutableStateOf(false) }
    var beaconColorIndex by rememberSaveable { mutableIntStateOf(0) }
    var beaconStrobe by rememberSaveable { mutableStateOf(true) }

    val beaconColors = remember {
        listOf(
            "Emergency Red" to Color(0xFFFF1744),
            "Amber Hazard" to Color(0xFFFFAB00),
            "Pure White" to Color.White,
            "Rescue Blue" to Color(0xFF2979FF),
            "Signal Green" to Color(0xFF00E676)
        )
    }

    fun stopAllTorchJobs() {
        transmitJob?.cancel()
        transmitJob = null
        strobeJob?.cancel()
        strobeJob = null
        strobeActive = false
        torchOn = false
        TorchMorseController.setTorch(context, false)
    }

    DisposableEffect(Unit) {
        onDispose { stopAllTorchJobs() }
    }

    val morsePreview = remember(morseText) { TorchMorseController.textToMorse(morseText) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Hardware Torch Control", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Button(
                    onClick = {
                        val next = !torchOn
                        stopAllTorchJobs()
                        if (TorchMorseController.setTorch(context, next)) {
                            torchOn = next
                        } else {
                            onShowMessage("Camera flash hardware unavailable")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(if (torchOn) Icons.Filled.FlashlightOff else Icons.Filled.FlashlightOn, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (torchOn) "Turn Torch OFF" else "Turn Torch ON")
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Morse Code Flashlight Transmitter", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = morseText,
                        onValueChange = { morseText = it },
                        label = { Text("Message to transmit") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Text(
                        text = morsePreview.ifBlank { "Enter letters or numbers" },
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Dot duration: ${unitMs.toInt()} ms ${if (activeSymbol.isNotEmpty()) "• Sending $activeSymbol" else ""}", style = MaterialTheme.typography.labelMedium)
                    Slider(value = unitMs, onValueChange = { unitMs = it }, valueRange = 80f..350f)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (transmitJob?.isActive == true) {
                                    stopAllTorchJobs()
                                } else {
                                    stopAllTorchJobs()
                                    transmitJob = scope.launch {
                                        TorchMorseController.transmitMorse(
                                            context = context,
                                            text = morseText,
                                            unitMs = unitMs.toLong(),
                                            onProgressSymbol = { activeSymbol = it }
                                        )
                                    }
                                }
                            },
                            enabled = morsePreview.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(if (transmitJob?.isActive == true) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (transmitJob?.isActive == true) "Stop Morse" else "Transmit Morse")
                        }
                        FilledTonalButton(onClick = {
                            stopAllTorchJobs()
                            transmitJob = scope.launch {
                                while (isActive) {
                                    TorchMorseController.transmitMorse(context, "SOS", unitMs = unitMs.toLong()) {
                                        activeSymbol = it
                                    }
                                    delay(unitMs.toLong() * 6)
                                }
                            }
                        }) {
                            Icon(Icons.Filled.Sos, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Loop SOS")
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Hardware Flashlight Strobe", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Speed: ${String.format(Locale.US, "%.1f", sosSpeedHz)} flashes/sec", style = MaterialTheme.typography.labelMedium)
                    Slider(value = sosSpeedHz, onValueChange = { sosSpeedHz = it }, valueRange = 1f..10f)
                    Button(
                        onClick = {
                            if (strobeActive) {
                                stopAllTorchJobs()
                            } else {
                                stopAllTorchJobs()
                                strobeActive = true
                                strobeJob = scope.launch {
                                    try {
                                        var state = false
                                        while (isActive) {
                                            state = !state
                                            TorchMorseController.setTorch(context, state)
                                            val halfPeriod = (500f / sosSpeedHz).toLong().coerceAtLeast(45L)
                                            delay(halfPeriod)
                                        }
                                    } finally {
                                        TorchMorseController.setTorch(context, false)
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(if (strobeActive) Icons.Filled.Stop else Icons.Filled.Warning, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (strobeActive) "Stop Strobe" else "Start Flashlight Strobe")
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Full-Screen Emergency Beacon", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        beaconColors.forEachIndexed { idx, (label, _) ->
                            FilterChip(
                                selected = beaconColorIndex == idx,
                                onClick = { beaconColorIndex = idx },
                                label = { Text(label.substringAfter(' ')) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Flash / Strobe Screen", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = beaconStrobe, onCheckedChange = { beaconStrobe = it })
                    }
                    Button(
                        onClick = { showBeaconDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Launch Full-Screen Beacon")
                    }
                }
            }
        }
    }

    if (showBeaconDialog) {
        val (label, color) = beaconColors[beaconColorIndex]
        FullScreenBeaconDialog(
            label = label,
            beaconColor = color,
            strobe = beaconStrobe,
            speedHz = sosSpeedHz,
            onDismiss = { showBeaconDialog = false }
        )
    }
}

@Composable
private fun FullScreenBeaconDialog(
    label: String,
    beaconColor: Color,
    strobe: Boolean,
    speedHz: Float,
    onDismiss: () -> Unit
) {
    var lit by remember { mutableStateOf(true) }

    LaunchedEffect(strobe, speedHz) {
        if (!strobe) {
            lit = true
        } else {
            while (isActive) {
                lit = !lit
                delay((500f / speedHz).toLong().coerceAtLeast(80L))
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (lit) beaconColor else Color.Black)
                .clickable(onClick = onDismiss)
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("$label — Tap anywhere to exit", color = Color.White, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Filled.Close, contentDescription = "Exit", tint = Color.White)
            }
        }
    }
}
