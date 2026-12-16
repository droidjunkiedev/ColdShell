package com.droidjunkie.multitool.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidjunkie.multitool.core.FieldReferenceData
import com.droidjunkie.multitool.core.OffGridMeshFieldEngine
import java.util.Locale

@Composable
fun FieldReferenceScreen() {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf("OBD-II Codes", "Morse & NATO", "Resistor Color", "Field Calculators", "12V, Gear & Solar", "Knots, Aid & Radio"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        when (selectedTab) {
            0 -> ObdCodesTab()
            1 -> MorseNatoTab()
            2 -> ResistorColorTab()
            3 -> FieldCalculatorsTab()
            4 -> ElectricalGearSolarTab()
            else -> KnotsAidRadioTab()
        }
    }
}

@Composable
private fun ElectricalGearSolarTab() {
    var ampsText by rememberSaveable { mutableStateOf("15") }
    var feetText by rememberSaveable { mutableStateOf("12") }
    var awgText by rememberSaveable { mutableStateOf("12") }
    var mphText by rememberSaveable { mutableStateOf("65") }
    var gearText by rememberSaveable { mutableStateOf("3.73") }
    var tireText by rememberSaveable { mutableStateOf("31.5") }
    var battWhText by rememberSaveable { mutableStateOf("1024") }
    var loadWText by rememberSaveable { mutableStateOf("85") }
    var solarWText by rememberSaveable { mutableStateOf("200") }

    val vDrop = OffGridMeshFieldEngine.calculate12vVoltageDrop(
        ampsText.toDoubleOrNull() ?: 0.0,
        feetText.toDoubleOrNull() ?: 0.0,
        awgText.toIntOrNull() ?: 12
    )
    val rpm = OffGridMeshFieldEngine.calculateEngineRpm(
        mphText.toDoubleOrNull() ?: 0.0,
        gearText.toDoubleOrNull() ?: 3.73,
        tireText.toDoubleOrNull() ?: 31.5
    )
    val (runHrs, chargeHrs) = OffGridMeshFieldEngine.estimateSolarBatteryHours(
        battWhText.toDoubleOrNull() ?: 0.0,
        loadWText.toDoubleOrNull() ?: 1.0,
        solarWText.toDoubleOrNull() ?: 1.0
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("12V DC Voltage Drop & Fuse Sizing", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = ampsText, onValueChange = { ampsText = it }, label = { Text("Amps") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = feetText, onValueChange = { feetText = it }, label = { Text("1-Way Ft") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = awgText, onValueChange = { awgText = it }, label = { Text("AWG") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    KeyValueRow("Voltage Drop (2-way)", String.format(Locale.US, "%.2f V (%.1f%% of 12V)", vDrop, (vDrop / 12.0) * 100.0))
                    KeyValueRow("Suggested Fuse (125%)", "${((ampsText.toDoubleOrNull() ?: 0.0) * 1.25).toInt()} A")
                }
            }
        }
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Gear Ratio & Tire Size RPM Calculator", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = mphText, onValueChange = { mphText = it }, label = { Text("MPH") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = gearText, onValueChange = { gearText = it }, label = { Text("Ratio") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = tireText, onValueChange = { tireText = it }, label = { Text("Tire in") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    KeyValueRow("Estimated Engine RPM", String.format(Locale.US, "%.0f RPM (1:1 gear)", rpm))
                }
            }
        }
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Solar & LiFePO4 Battery Runtime Estimator", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = battWhText, onValueChange = { battWhText = it }, label = { Text("Batt Wh") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = loadWText, onValueChange = { loadWText = it }, label = { Text("Load W") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = solarWText, onValueChange = { solarWText = it }, label = { Text("Solar W") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    KeyValueRow("Estimated Runtime (80% eff)", String.format(Locale.US, "%.1f hours", runHrs))
                    KeyValueRow("Full Solar Recharge (peak sun)", String.format(Locale.US, "%.1f sun-hours", chargeHrs))
                }
            }
        }
    }
}

@Composable
private fun KnotsAidRadioTab() {
    var query by rememberSaveable { mutableStateOf("") }
    val allItems = remember {
        OffGridMeshFieldEngine.knotsGuide +
            OffGridMeshFieldEngine.firstAidGuide +
            OffGridMeshFieldEngine.radioFrequencies
    }
    val filtered = remember(query) {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) allItems
        else allItems.filter {
            it.title.lowercase(Locale.US).contains(q) ||
                it.category.lowercase(Locale.US).contains(q) ||
                it.details.lowercase(Locale.US).contains(q)
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search Knots, First Aid, FRS/GMRS/NOAA/Ham…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(filtered, key = { it.title }) { card ->
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(card.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(card.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(card.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ObdCodesTab() {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) FieldReferenceData.obdCodes
        else FieldReferenceData.obdCodes.filter {
            it.code.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.system.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            InlineFeatureGuideNote(
                "Offline OBD-II lookup covers standard powertrain P0xxx trouble codes (misfires, O2 sensors, fuel trim, EVAP). You can also type any P0xxx code directly in Command Center search."
            )
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search OBD-II P0xxx codes or symptoms") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        items(filtered, key = { it.code }) { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.code, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontFamily = FontFamily.Monospace)
                        Text(item.system, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(item.description, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun MorseNatoTab() {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(FieldReferenceData.natoMorseChart, key = { it.first }) { (ch, nato, morse) ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(ch, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(36.dp))
                    Text(nato, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(morse, style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ResistorColorTab() {
    var band1 by rememberSaveable { mutableIntStateOf(1) } // Brown
    var band2 by rememberSaveable { mutableIntStateOf(0) } // Black
    var mult by rememberSaveable { mutableIntStateOf(2) }  // Red (x100 -> 1k)

    val bands = FieldReferenceData.resistorBands
    val ohms = (bands[band1].digit * 10 + bands[band2].digit) * bands[mult].multiplier

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("4-Band Resistor Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    FieldReferenceData.formatOhms(ohms),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "${bands[band1].name} • ${bands[band2].name} • ${bands[mult].name} (±5% Gold)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            BandPickerCard("Band 1 (Tens)", band1) { band1 = it }
        }
        item {
            BandPickerCard("Band 2 (Ones)", band2) { band2 = it }
        }
        item {
            BandPickerCard("Band 3 (Multiplier)", mult) { mult = it }
        }
    }
}

@Composable
private fun BandPickerCard(label: String, selected: Int, onSelect: (Int) -> Unit) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FieldReferenceData.resistorBands.forEachIndexed { idx, band ->
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(band.argbHex))
                            .border(
                                width = if (idx == selected) 3.dp else 1.dp,
                                color = if (idx == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable { onSelect(idx) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldCalculatorsTab() {
    var voltsText by rememberSaveable { mutableStateOf("12") }
    var ohmsText by rememberSaveable { mutableStateOf("470") }
    var torqueFtLb by rememberSaveable { mutableStateOf("80") }
    var dilutionTotalMl by rememberSaveable { mutableStateOf("1000") }
    var dilutionRatio by rememberSaveable { mutableStateOf("10") }

    val v = voltsText.toDoubleOrNull() ?: 0.0
    val r = ohmsText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.0
    val amps = v / r
    val watts = v * amps

    val ftLb = torqueFtLb.toDoubleOrNull() ?: 0.0
    val nm = ftLb * 1.355818
    val inLb = ftLb * 12.0

    val totalMl = dilutionTotalMl.toDoubleOrNull() ?: 0.0
    val ratio = (dilutionRatio.toDoubleOrNull() ?: 1.0).coerceAtLeast(1.0)
    val concentrateMl = totalMl / (ratio + 1.0)
    val waterMl = totalMl - concentrateMl

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ohm's Law (V = I × R)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = voltsText, onValueChange = { voltsText = it }, label = { Text("Volts (V)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = ohmsText, onValueChange = { ohmsText = it }, label = { Text("Ohms (Ω)") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    HorizontalDivider()
                    KeyValueRow("Current (I)", String.format(Locale.US, "%.4f A (%.1f mA)", amps, amps * 1000.0))
                    KeyValueRow("Power (P)", String.format(Locale.US, "%.3f W", watts))
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Torque Converter", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(value = torqueFtLb, onValueChange = { torqueFtLb = it }, label = { Text("Torque (ft-lb)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    KeyValueRow("Newton-meters (N·m)", String.format(Locale.US, "%.2f N·m", nm))
                    KeyValueRow("Inch-pounds (in-lb)", String.format(Locale.US, "%.1f in-lb", inLb))
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Dilution / Mix Ratio (1 : N)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = dilutionTotalMl, onValueChange = { dilutionTotalMl = it }, label = { Text("Bottle (mL)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = dilutionRatio, onValueChange = { dilutionRatio = it }, label = { Text("Parts Water (N)") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Spacer(Modifier.height(2.dp))
                    KeyValueRow("Concentrate", String.format(Locale.US, "%.1f mL", concentrateMl))
                    KeyValueRow("Water", String.format(Locale.US, "%.1f mL", waterMl))
                }
            }
        }
    }
}
