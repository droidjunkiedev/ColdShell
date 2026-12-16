package com.droidjunkie.multitool.core

data class ObdCode(val code: String, val description: String, val system: String)

data class ResistorBand(val name: String, val digit: Int, val multiplier: Double, val argbHex: Long)

object FieldReferenceData {
    val obdCodes: List<ObdCode> = listOf(
        ObdCode("P0100", "Mass or Volume Air Flow (MAF) Circuit Malfunction", "Fuel & Air"),
        ObdCode("P0101", "MAF Sensor Circuit Range/Performance", "Fuel & Air"),
        ObdCode("P0102", "MAF Sensor Circuit Low Input", "Fuel & Air"),
        ObdCode("P0113", "Intake Air Temperature (IAT) Sensor High Input", "Fuel & Air"),
        ObdCode("P0117", "Engine Coolant Temp (ECT) Sensor Low Input", "Cooling"),
        ObdCode("P0118", "Engine Coolant Temp (ECT) Sensor High Input", "Cooling"),
        ObdCode("P0121", "Throttle Position Sensor (TPS) Range/Performance", "Fuel & Air"),
        ObdCode("P0128", "Coolant Thermostat Below Regulating Temperature", "Cooling"),
        ObdCode("P0131", "O2 Sensor Circuit Low Voltage (Bank 1 Sensor 1)", "Emissions"),
        ObdCode("P0133", "O2 Sensor Slow Response (Bank 1 Sensor 1)", "Emissions"),
        ObdCode("P0135", "O2 Sensor Heater Circuit Malfunction (B1S1)", "Emissions"),
        ObdCode("P0171", "System Too Lean (Bank 1)", "Fuel Trim"),
        ObdCode("P0172", "System Too Rich (Bank 1)", "Fuel Trim"),
        ObdCode("P0174", "System Too Lean (Bank 2)", "Fuel Trim"),
        ObdCode("P0175", "System Too Rich (Bank 2)", "Fuel Trim"),
        ObdCode("P0300", "Random / Multiple Cylinder Misfire Detected", "Ignition"),
        ObdCode("P0301", "Cylinder 1 Misfire Detected", "Ignition"),
        ObdCode("P0302", "Cylinder 2 Misfire Detected", "Ignition"),
        ObdCode("P0303", "Cylinder 3 Misfire Detected", "Ignition"),
        ObdCode("P0304", "Cylinder 4 Misfire Detected", "Ignition"),
        ObdCode("P0305", "Cylinder 5 Misfire Detected", "Ignition"),
        ObdCode("P0306", "Cylinder 6 Misfire Detected", "Ignition"),
        ObdCode("P0325", "Knock Sensor 1 Circuit Malfunction", "Ignition"),
        ObdCode("P0335", "Crankshaft Position Sensor 'A' Circuit", "Timing"),
        ObdCode("P0340", "Camshaft Position Sensor 'A' Circuit (Bank 1)", "Timing"),
        ObdCode("P0401", "Exhaust Gas Recirculation (EGR) Insufficient Flow", "Emissions"),
        ObdCode("P0420", "Catalyst System Efficiency Below Threshold (Bank 1)", "Emissions"),
        ObdCode("P0430", "Catalyst System Efficiency Below Threshold (Bank 2)", "Emissions"),
        ObdCode("P0440", "Evaporative Emission (EVAP) System Malfunction", "EVAP"),
        ObdCode("P0442", "EVAP System Small Leak Detected", "EVAP"),
        ObdCode("P0455", "EVAP System Large Leak / Loose Gas Cap", "EVAP"),
        ObdCode("P0456", "EVAP System Very Small Leak Detected", "EVAP"),
        ObdCode("P0500", "Vehicle Speed Sensor (VSS) Malfunction", "Speed/Idle"),
        ObdCode("P0505", "Idle Air Control System Malfunction", "Speed/Idle"),
        ObdCode("P0562", "System Voltage Low (Alternator / Battery)", "Electrical"),
        ObdCode("P0606", "PCM / ECM Processor Fault", "Computer"),
        ObdCode("P0700", "Transmission Control System Malfunction", "Transmission"),
        ObdCode("P0715", "Input / Turbine Speed Sensor Circuit", "Transmission"),
        ObdCode("P0741", "Torque Converter Clutch Solenoid Stuck Off", "Transmission"),
        ObdCode("P0750", "Shift Solenoid 'A' Malfunction", "Transmission")
    )

    val natoMorseChart: List<Triple<String, String, String>> = listOf(
        Triple("A", "Alfa", ".-"), Triple("B", "Bravo", "-..."), Triple("C", "Charlie", "-.-."),
        Triple("D", "Delta", "-.."), Triple("E", "Echo", "."), Triple("F", "Foxtrot", "..-."),
        Triple("G", "Golf", "--."), Triple("H", "Hotel", "...."), Triple("I", "India", ".."),
        Triple("J", "Juliett", ".---"), Triple("K", "Kilo", "-.-"), Triple("L", "Lima", ".-.."),
        Triple("M", "Mike", "--"), Triple("N", "November", "-."), Triple("O", "Oscar", "---"),
        Triple("P", "Papa", ".--."), Triple("Q", "Quebec", "--.-"), Triple("R", "Romeo", ".-."),
        Triple("S", "Sierra", "..."), Triple("T", "Tango", "-"), Triple("U", "Uniform", "..-"),
        Triple("V", "Victor", "...-"), Triple("W", "Whiskey", ".--"), Triple("X", "X-ray", "-..-"),
        Triple("Y", "Yankee", "-.--"), Triple("Z", "Zulu", "--.."),
        Triple("0", "Zero", "-----"), Triple("1", "One", ".----"), Triple("2", "Two", "..---"),
        Triple("3", "Three", "...--"), Triple("4", "Four", "....-"), Triple("5", "Five", "....."),
        Triple("6", "Six", "-...."), Triple("7", "Seven", "--..."), Triple("8", "Eight", "---.."),
        Triple("9", "Nine", "----.")
    )

    val resistorBands: List<ResistorBand> = listOf(
        ResistorBand("Black", 0, 1.0, 0xFF1A1A1A),
        ResistorBand("Brown", 1, 10.0, 0xFF6D4C41),
        ResistorBand("Red", 2, 100.0, 0xFFE53935),
        ResistorBand("Orange", 3, 1_000.0, 0xFFFB8C00),
        ResistorBand("Yellow", 4, 10_000.0, 0xFFFDD835),
        ResistorBand("Green", 5, 100_000.0, 0xFF43A047),
        ResistorBand("Blue", 6, 1_000_000.0, 0xFF1E88E5),
        ResistorBand("Violet", 7, 10_000_000.0, 0xFF8E24AA),
        ResistorBand("Grey", 8, 100_000_000.0, 0xFF757575),
        ResistorBand("White", 9, 1_000_000_000.0, 0xFFFAFAFA)
    )

    fun formatOhms(ohms: Double): String = when {
        ohms >= 1_000_000.0 -> String.format("%.2f MΩ", ohms / 1_000_000.0)
        ohms >= 1_000.0 -> String.format("%.2f kΩ", ohms / 1_000.0)
        else -> String.format("%.0f Ω", ohms)
    }
}
