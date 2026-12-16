package com.droidjunkie.multitool.core

import java.util.Base64
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class CelestialBearing(
    val sunAzimuthDeg: Double,
    val sunElevationDeg: Double,
    val shadowAzimuthDeg: Double,
    val moonPhaseName: String,
    val moonIlluminationPct: Int
)

data class FieldCardItem(
    val title: String,
    val category: String,
    val details: String
)

object OffGridMeshFieldEngine {

    /**
     * Offline astronomical calculator for Sun azimuth/elevation, shadow direction, and Moon phase.
     */
    fun computeCelestialBearings(
        latitudeDeg: Double,
        longitudeDeg: Double,
        epochMillis: Long = System.currentTimeMillis()
    ): CelestialBearing {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = epochMillis }
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val utcHours = cal.get(Calendar.HOUR_OF_DAY) +
            cal.get(Calendar.MINUTE) / 60.0 +
            cal.get(Calendar.SECOND) / 3600.0

        val gamma = 2.0 * PI / 365.0 * (dayOfYear - 1 + (utcHours - 12.0) / 24.0)
        val decl = 0.006918 -
            0.399912 * cos(gamma) + 0.070257 * sin(gamma) -
            0.006758 * cos(2 * gamma) + 0.000907 * sin(2 * gamma)
        val eqTimeMin = 229.18 * (0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma) -
            0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma))

        val solarTimeMin = (utcHours * 60.0 + eqTimeMin + 4.0 * longitudeDeg) % 1440.0
        val hourAngleDeg = solarTimeMin / 4.0 - 180.0
        val haRad = Math.toRadians(hourAngleDeg)
        val latRad = Math.toRadians(latitudeDeg)

        val sinElev = (sin(latRad) * sin(decl) + cos(latRad) * cos(decl) * cos(haRad)).coerceIn(-1.0, 1.0)
        val elevRad = asin(sinElev)
        val elevDeg = Math.toDegrees(elevRad)

        val azRad = atan2(
            -sin(haRad),
            cos(latRad) * kotlin.math.tan(decl) - sin(latRad) * cos(haRad)
        )
        val sunAz = (Math.toDegrees(azRad) + 360.0) % 360.0
        val shadowAz = (sunAz + 180.0) % 360.0

        // Synodic lunar cycle reference: 2000-01-06 18:14 UTC (known New Moon)
        val daysSinceRef = (epochMillis / 86_400_000.0) - 10962.76
        val synodic = 29.53058867
        val cyclePos = ((daysSinceRef % synodic) + synodic) % synodic
        val illum = ((1.0 - cos(2.0 * PI * cyclePos / synodic)) * 50.0).toInt().coerceIn(0, 100)
        val phaseName = when {
            cyclePos < 1.85 || cyclePos > 27.68 -> "New Moon"
            cyclePos < 5.54 -> "Waxing Crescent"
            cyclePos < 9.23 -> "First Quarter"
            cyclePos < 12.91 -> "Waxing Gibbous"
            cyclePos < 16.61 -> "Full Moon"
            cyclePos < 20.30 -> "Waning Gibbous"
            cyclePos < 23.99 -> "Last Quarter"
            else -> "Waning Crescent"
        }

        return CelestialBearing(sunAz, elevDeg, shadowAz, phaseName, illum)
    }

    /**
     * Encrypts an off-grid mesh payload using AES-256-GCM (via VaultBackupManager's PBKDF2+GCM)
     * into a compact Base64 string ready for BLE/Wi-Fi Direct/Optical QR/Acoustic transmission.
     */
    fun encryptMeshPacket(plainText: String, channelKey: String): String {
        val enc = VaultBackupManager.encryptPayload(plainText.toByteArray(Charsets.UTF_8), channelKey)
        return "DJMESH1:" + Base64.getEncoder().encodeToString(enc)
    }

    fun decryptMeshPacket(envelope: String, channelKey: String): String? = runCatching {
        val b64 = envelope.trim().removePrefix("DJMESH1:")
        val bytes = Base64.getDecoder().decode(b64)
        String(VaultBackupManager.decryptPayload(bytes, channelKey), Charsets.UTF_8)
    }.getOrNull()

    // 12V Automotive / Off-Grid Voltage Drop (2-way copper wire length in feet, current in Amps)
    fun calculate12vVoltageDrop(amps: Double, oneWayFeet: Double, awg: Int): Double {
        val ohmsPer1000Ft = when (awg) {
            4 -> 0.2485
            6 -> 0.3951
            8 -> 0.6282
            10 -> 0.9989
            12 -> 1.588
            14 -> 2.525
            16 -> 4.016
            18 -> 6.385
            else -> 1.588
        }
        return (2.0 * oneWayFeet * amps * ohmsPer1000Ft) / 1000.0
    }

    // Vehicle Engine RPM from MPH, final gear ratio, and tire diameter in inches
    fun calculateEngineRpm(mph: Double, gearRatio: Double, tireDiameterInches: Double): Double {
        if (tireDiameterInches <= 0.0) return 0.0
        return (mph * gearRatio * 336.0) / tireDiameterInches
    }

    // Solar & Battery Runtime Estimator (hours of runtime on battery, and solar recharge hours)
    fun estimateSolarBatteryHours(
        batteryWh: Double,
        loadWatts: Double,
        solarPanelWatts: Double,
        efficiency: Double = 0.80
    ): Pair<Double, Double> {
        val runtimeHrs = if (loadWatts > 0.0) (batteryWh * efficiency) / loadWatts else 0.0
        val chargeHrs = if (solarPanelWatts > 0.0) batteryWh / (solarPanelWatts * 0.72) else 0.0
        return runtimeHrs to chargeHrs
    }

    val knotsGuide: List<FieldCardItem> = listOf(
        FieldCardItem("Bowline", "Loop", "Creates a fixed non-slip loop that stays easy to untie after heavy load. Rabbit out of hole, around tree, back down hole."),
        FieldCardItem("Clove Hitch", "Binding", "Fast adjustable hitch around posts/poles. Two opposing half-hitches; back up with a half-hitch for critical loads."),
        FieldCardItem("Taut-Line Hitch", "Adjustable", "Sliding friction loop for tent guylines and tarp tensioning. Two wraps inside loop, one wrap outside."),
        FieldCardItem("Figure-Eight Follow-Through", "Climbing / Rescue", "High-strength loop retaining ~75-80% rope strength; easy visual inspection."),
        FieldCardItem("Square / Reef Knot", "Joining", "Joins two lines of equal diameter for light binding only (never for life-safety loads)."),
        FieldCardItem("Trucker's Hitch", "Mechanical Advantage", "3:1 pulley cinch for securing cargo on roof racks or trailers.")
    )

    val firstAidGuide: List<FieldCardItem> = listOf(
        FieldCardItem("Severe Bleeding (MARCH)", "Trauma", "Apply firm direct pressure with clean gauze. For life-threatening limb hemorrhage, place tourniquet 2-3 inches above wound (never on joint) and record time."),
        FieldCardItem("CPR (Hands-Only Adult)", "Cardiac", "Check responsiveness & breathing. Call emergency services. Push hard & fast center of chest: 100–120 compressions/min, ~2 inches deep."),
        FieldCardItem("Heat Stroke vs Exhaustion", "Environmental", "Exhaustion: heavy sweating, cool/clammy skin -> shade & electrolytes. Stroke: hot skin, confusion -> rapid aggressive cooling (ice packs neck/armpits/groin)."),
        FieldCardItem("Hypothermia", "Environmental", "Move out of wind/wet, remove wet clothes, insulate from ground, warm core gradually (avoid rubbing extremities)."),
        FieldCardItem("Burns", "Trauma", "Cool with clean lukewarm/cool running water 15–20 min. Do not apply ice, butter, or pop blisters. Cover loosely with sterile non-stick dressing.")
    )

    val radioFrequencies: List<FieldCardItem> = listOf(
        FieldCardItem("FRS / GMRS Ch 1–7", "462.5625 – 462.7125 MHz", "Shared 2W FRS / 5W GMRS channels. Ch 1 (462.5625) & Ch 20 (462.6750) common calling channels."),
        FieldCardItem("FRS Ch 8–14 (Low Power)", "467.5625 – 467.7125 MHz", "0.5W narrowband handheld simplex channels."),
        FieldCardItem("GMRS Ch 15–22 (High Power)", "462.5500 – 462.7250 MHz", "Up to 50W mobile/repeater output; Ch 20 (462.6750) common overland/travel channel."),
        FieldCardItem("NOAA Weather Radio (WX1–WX7)", "162.400 – 162.550 MHz", "WX1 162.550 • WX2 162.400 • WX3 162.475 • WX4 162.425 • WX5 162.450 • WX6 162.500 • WX7 162.525 MHz."),
        FieldCardItem("2m Ham National Calling", "146.520 MHz FM", "Primary VHF amateur radio simplex calling & emergency wilderness frequency."),
        FieldCardItem("70cm Ham National Calling", "446.000 MHz FM", "Primary UHF amateur radio simplex calling frequency."),
        FieldCardItem("CB Channel 9 / 19", "27.065 / 27.185 MHz AM", "Ch 9 Emergency / Motorist Assistance • Ch 19 Highway Traffic.")
    )
}
