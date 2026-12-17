package com.droidjunkie.multitool

import com.droidjunkie.multitool.core.FileHasher
import com.droidjunkie.multitool.core.LinkSanitizer
import com.droidjunkie.multitool.core.PasswordGenerator
import com.droidjunkie.multitool.core.QrGenerator
import com.droidjunkie.multitool.core.ReceiptParser
import com.droidjunkie.multitool.core.SanitizeOptions
import com.droidjunkie.multitool.core.TorchMorseController
import com.droidjunkie.multitool.core.VaultBackupManager
import com.droidjunkie.multitool.core.WifiSecurity
import com.droidjunkie.multitool.data.RgbColor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class MultiToolUtilitiesTest {

    @Test
    fun linkSanitizer_stripsDefaultAndCustomTrackingAndRewritesDomain() {
        val input = "https://x.com/android/status/12345?utm_source=x&custom_tag=99&s=20"
        val result = LinkSanitizer.sanitize(
            input,
            SanitizeOptions(
                customTrackingParams = setOf("custom_tag"),
                rewriteTwitterDomain = true
            )
        )

        assertEquals("https://xcancel.com/android/status/12345", result.cleanedUrl)
        assertTrue(result.domainRewritten)
        assertEquals(listOf("utm_source", "custom_tag", "s"), result.removedParams)
    }

    @Test
    fun linkSanitizer_unwrapsGoogleRedirectAndStripsAmazonRef() {
        val input = "https://www.google.com/url?q=https%3A%2F%2Fwww.amazon.com%2Fdp%2FB012345678%2Fref%3Dsr_1_1%3Ftag%3Daff-20%26qid%3D999"
        val result = LinkSanitizer.sanitize(input)

        assertTrue(result.unwrappedRedirect)
        assertEquals("https://www.amazon.com/dp/B012345678", result.cleanedUrl)
        assertFalse(result.cleanedUrl.contains("tag="))
    }

    @Test
    fun receiptParser_extractsMerchantDateItemsTaxAndTotal() {
        val sample = """
            BLUE BOTTLE COFFEE
            12/14/2026 09:41 AM
            Cappuccino          5.50
            Almond Croissant    4.75
            Subtotal           10.25
            Sales Tax           0.82
            TOTAL             $11.07
            VISA **** 1234     11.07
        """.trimIndent()

        val parsed = ReceiptParser.parseText(sample)

        assertEquals("BLUE BOTTLE COFFEE", parsed.merchant)
        assertEquals("12/14/2026", parsed.date)
        assertEquals("$", parsed.currency)
        assertEquals(2, parsed.lineItems.size)
        assertEquals(11.07, parsed.total, 0.001)
    }

    @Test
    fun qrGenerator_buildsEscapedWifiPayload() {
        val payload = QrGenerator.buildWifiPayload(
            ssid = "Cafe;Guest",
            password = "p@ss:word",
            security = WifiSecurity.WPA,
            hidden = true
        )

        assertEquals("WIFI:T:WPA;S:Cafe\\;Guest;P:p@ss\\:word;H:true;;", payload)
    }

    @Test
    fun vaultBackupManager_encryptsAndDecryptsRoundTripAndRejectsWrongPassphrase() {
        val plaintext = """{"receipts":[{"merchant":"Test Store","total":42.5}]}""".toByteArray()
        val encrypted = VaultBackupManager.encryptPayload(plaintext, "correct-horse-battery")
        val decrypted = VaultBackupManager.decryptPayload(encrypted, "correct-horse-battery")
        assertArrayEquals(plaintext, decrypted)

        try {
            VaultBackupManager.decryptPayload(encrypted, "wrong-passphrase")
            fail("Expected IOException for wrong passphrase")
        } catch (_: IOException) {
            // expected
        }
    }

    @Test
    fun fileHasher_computesKnownSha256AndMatchesComparison() {
        val report = FileHasher.computeHashesForBytes("hello.txt", "hello".toByteArray())
        val expectedSha256 = "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824"
        assertEquals(expectedSha256, report.sha256)
        assertEquals("SHA-256", report.matchingAlgorithm(expectedSha256.uppercase()))
        assertNull(report.matchingAlgorithm("deadbeef"))
    }

    @Test
    fun passwordGenerator_andMorseAndRgbHexWorkCorrectly() {
        val pw = PasswordGenerator.generatePassword(length = 24)
        assertEquals(24, pw.length)

        val phrase = PasswordGenerator.generateDicewarePassphrase(wordCount = 5, separator = "-")
        assertEquals(5, phrase.split("-").size)

        assertEquals("... --- ...", TorchMorseController.textToMorse("SOS"))

        val rgb = RgbColor.parseHexOrNull("#00BCD4")
        assertEquals(RgbColor(0, 188, 212), rgb)
        assertEquals("#00BCD4", rgb?.toHexString())
    }

    @Test
    fun crashLogger_truncatesOversizedEmailBodyUnder20kChars() {
        val huge = "A".repeat(25_000)
        val formatted = com.droidjunkie.multitool.core.CrashLogger.formatBodyForEmail(huge)
        assertTrue(formatted.length < 20_000)
        assertTrue(formatted.contains("truncated"))
        assertEquals("supportdroidjunkie@gmail.com", com.droidjunkie.multitool.core.CrashLogger.SUPPORT_EMAIL)
    }

    @Test
    fun toolDestination_defaultsToHome() {
        assertEquals(
            com.droidjunkie.multitool.data.ToolDestination.HOME,
            com.droidjunkie.multitool.data.ToolDestination.fromIdOrDefault(null)
        )
        assertEquals(
            com.droidjunkie.multitool.data.ToolDestination.HOME,
            com.droidjunkie.multitool.data.ToolDestination.fromIdOrDefault("home")
        )
    }

    @Test
    fun stegoCodec_embedsAndExtractsExactBytesInPixels() {
        val pixels = IntArray(256) { 0xFF336699.toInt() }
        val payload = "AndroidJunkie-LSB-Test-Payload".toByteArray()
        com.droidjunkie.multitool.core.StegoCodec.embedBytesInPixels(pixels, payload)
        val extracted = com.droidjunkie.multitool.core.StegoCodec.extractBytesFromPixels(pixels, payload.size)
        assertArrayEquals(payload, extracted)
    }

    @Test
    fun textLabTools_andGeoMathWorkOffline() {
        val encoded = com.droidjunkie.multitool.core.TextLabTools.base64Encode("offline-sandbox")
        assertEquals("offline-sandbox", com.droidjunkie.multitool.core.TextLabTools.base64Decode(encoded))

        val diff = com.droidjunkie.multitool.core.TextLabTools.diffLines("a\nb", "a\nc")
        assertEquals(3, diff.size)

        val dist = com.droidjunkie.multitool.core.GeoMath.distanceMeters(37.7749, -122.4194, 37.7749, -122.4194)
        assertEquals(0.0, dist, 0.01)
        assertEquals("N", com.droidjunkie.multitool.core.GeoMath.cardinalDirection(2f))
    }

    @Test
    fun deviceProfileManager_classifiesSocFamiliesAccurately() {
        val tensor = com.droidjunkie.multitool.core.DeviceProfileManager.classifySocFamily(
            manufacturer = "Google",
            model = "Pixel 9 Pro",
            hardware = "caiman",
            socManufacturer = "Google",
            socModel = "Tensor G4",
            boardPlatform = "zumapro"
        )
        assertEquals(com.droidjunkie.multitool.core.SocFamily.TENSOR, tensor)

        val snapdragon = com.droidjunkie.multitool.core.DeviceProfileManager.classifySocFamily(
            manufacturer = "Samsung",
            model = "SM-S928U",
            hardware = "qcom",
            socManufacturer = "Qualcomm",
            socModel = "SM8650",
            boardPlatform = "pineapple"
        )
        assertEquals(com.droidjunkie.multitool.core.SocFamily.SNAPDRAGON, snapdragon)

        val mediatek = com.droidjunkie.multitool.core.DeviceProfileManager.classifySocFamily(
            manufacturer = "OnePlus",
            model = "Nord",
            hardware = "mt6989",
            socManufacturer = "MediaTek",
            socModel = "Dimensity 9300",
            boardPlatform = "mt6989"
        )
        assertEquals(com.droidjunkie.multitool.core.SocFamily.MEDIATEK, mediatek)

        val exynos = com.droidjunkie.multitool.core.DeviceProfileManager.classifySocFamily(
            manufacturer = "Samsung",
            model = "SM-S921B",
            hardware = "s5e9945",
            socManufacturer = "Samsung",
            socModel = "Exynos 2400",
            boardPlatform = "s5e9945"
        )
        assertEquals(com.droidjunkie.multitool.core.SocFamily.EXYNOS, exynos)
    }

    @Test
    fun totpCryptoEngine_matchesRfc6238AndParsesUriAndSignsMessages() {
        // RFC 6238 SHA1 test vector: secret ASCII "12345678901234567890" -> Base32 "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
        val rfcSecret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
        val code = com.droidjunkie.multitool.core.TotpCryptoEngine.generateTotpCode(
            secretBase32 = rfcSecret,
            epochSeconds = 59L,
            periodSeconds = 30,
            digits = 8,
            algorithm = "SHA1"
        )
        assertEquals("94287082", code)

        val parsed = com.droidjunkie.multitool.core.TotpCryptoEngine.parseOtpAuthUri(
            "otpauth://totp/AndroidJunkie:vault%40local?secret=JBSWY3DPEHPK3PXP&issuer=AndroidJunkie&digits=6&period=30"
        )
        assertEquals("AndroidJunkie", parsed.issuer)
        assertEquals("vault@local", parsed.accountName)
        assertEquals("JBSWY3DPEHPK3PXP", parsed.secretBase32)

        val kp = com.droidjunkie.multitool.core.TotpCryptoEngine.generateKeyPair(useEd25519 = true)
        val message = "offline-signed-payload"
        val signature = com.droidjunkie.multitool.core.TotpCryptoEngine.signMessage(kp.algorithm, kp.privateKeyBase64, message)
        assertTrue(com.droidjunkie.multitool.core.TotpCryptoEngine.verifySignature(kp.algorithm, kp.publicKeyBase64, message, signature))
        assertFalse(com.droidjunkie.multitool.core.TotpCryptoEngine.verifySignature(kp.algorithm, kp.publicKeyBase64, "tampered", signature))
    }

    @Test
    fun cpuMemoryLab_computesNormalizedFftSpectrumAndPinHashesConsistently() {
        val sampleRate = 8000.0
        val pcm = ShortArray(512) { i ->
            (kotlin.math.sin(2.0 * kotlin.math.PI * 440.0 * i / sampleRate) * 16000.0).toInt().toShort()
        }
        val bins = com.droidjunkie.multitool.core.CpuMemoryLab.computeMagnitudeSpectrum(pcm, binCount = 24)
        assertEquals(24, bins.size)
        assertTrue(bins.any { it > 0.5f })
        assertTrue(bins.all { it in 0f..1f })

        val h1 = com.droidjunkie.multitool.data.AppPreferences.hashPin("1337")
        val h2 = com.droidjunkie.multitool.data.AppPreferences.hashPin("1337")
        assertEquals(h1, h2)
        assertEquals(64, h1.length)
    }

    @Test
    fun vaultSemanticIndexer_resolvesInlineMathUnitsHexEpochAndObd() {
        val mathHit = com.droidjunkie.multitool.core.VaultSemanticIndexer.resolveInlineQuery("14.7 * 1.25")
        assertTrue(mathHit != null && mathHit.title.contains("18.375"))

        val tempHit = com.droidjunkie.multitool.core.VaultSemanticIndexer.resolveInlineQuery("68F to C")
        assertTrue(tempHit != null && tempHit.title.contains("20"))

        val obdHit = com.droidjunkie.multitool.core.VaultSemanticIndexer.resolveInlineQuery("P0300")
        assertTrue(obdHit != null && obdHit.title.contains("Misfire"))

        val hexHit = com.droidjunkie.multitool.core.VaultSemanticIndexer.resolveInlineQuery("0xFF")
        assertTrue(hexHit != null && hexHit.title.contains("255"))

        val entities = com.droidjunkie.multitool.core.VaultSemanticIndexer.extractEntities(
            "Oil filter & brake pads $89.99 on 2026-08-14 VIN 1HGCM82633A004352",
            "AutoZone"
        )
        assertEquals("Automotive", entities.category)
        assertTrue(entities.vinsOrSerials.contains("1HGCM82633A004352"))
    }

    @Test
    fun acousticStudioEngine_fskModemRoundTripAndPitchDetectionWork() {
        val pcm = com.droidjunkie.multitool.core.AcousticStudioEngine.encodeTextToFskPcm("AIRGAP-05", ultrasonic = false)
        val decoded = com.droidjunkie.multitool.core.AcousticStudioEngine.decodeFskPcmToText(pcm, ultrasonic = false)
        assertEquals("AIRGAP-05", decoded)

        val pitch = com.droidjunkie.multitool.core.AcousticStudioEngine.frequencyToPitch(440f)
        assertEquals("A4", pitch.noteName)
        assertEquals(0f, pitch.centsOff, 0.5f)

        val pink = com.droidjunkie.multitool.core.AcousticStudioEngine.generateNoiseBlock(
            com.droidjunkie.multitool.core.NoiseColor.PINK,
            1024
        )
        assertEquals(1024, pink.size)
    }

    @Test
    fun offGridMeshFieldEngine_encryptsDecryptsAndComputesFieldMath() {
        val packet = com.droidjunkie.multitool.core.OffGridMeshFieldEngine.encryptMeshPacket("Camp @ 37.77,-122.41", "SQUAD-KEY")
        assertTrue(packet.startsWith("DJMESH1:"))
        assertEquals("Camp @ 37.77,-122.41", com.droidjunkie.multitool.core.OffGridMeshFieldEngine.decryptMeshPacket(packet, "SQUAD-KEY"))
        assertNull(com.droidjunkie.multitool.core.OffGridMeshFieldEngine.decryptMeshPacket(packet, "WRONG-KEY"))

        val vDrop = com.droidjunkie.multitool.core.OffGridMeshFieldEngine.calculate12vVoltageDrop(10.0, 10.0, 12)
        assertTrue(vDrop > 0.25 && vDrop < 0.40)

        val celestial = com.droidjunkie.multitool.core.OffGridMeshFieldEngine.computeCelestialBearings(37.7749, -122.4194, 1700000000000L)
        assertTrue(celestial.sunAzimuthDeg in 0.0..360.0)
        assertTrue(celestial.moonIlluminationPct in 0..100)
    }

    @Test
    fun networkDevInspector_detectsUsbAndWirelessAdbAndDevOptionsFallbacks() {
        val usbOnly = com.droidjunkie.multitool.core.NetworkDevInspector.resolveAdbAndDevLabels(
            devGlobal = 0, devSecure = 0, adbGlobal = 1, adbSecure = 0,
            wifiAdbGlobal = 0, wifiAdbSecure = 0, winScale = 1f, transScale = 1f, animScale = 1f
        )
        assertTrue(usbOnly.devOptionsEnabled)
        assertEquals("Enabled (USB)", usbOnly.adbLabel)

        val wirelessOnly = com.droidjunkie.multitool.core.NetworkDevInspector.resolveAdbAndDevLabels(
            devGlobal = 0, devSecure = 0, adbGlobal = 0, adbSecure = 0,
            wifiAdbGlobal = 1, wifiAdbSecure = 0, winScale = 1f, transScale = 1f, animScale = 1f
        )
        assertTrue(wirelessOnly.devOptionsEnabled)
        assertEquals("Enabled (Wireless)", wirelessOnly.adbLabel)

        val both = com.droidjunkie.multitool.core.NetworkDevInspector.resolveAdbAndDevLabels(
            devGlobal = 1, devSecure = 0, adbGlobal = 1, adbSecure = 0,
            wifiAdbGlobal = 0, wifiAdbSecure = 1, winScale = 0.5f, transScale = 1f, animScale = 1f
        )
        assertEquals("Enabled (USB + Wireless)", both.adbLabel)

        val scaleOnly = com.droidjunkie.multitool.core.NetworkDevInspector.resolveAdbAndDevLabels(
            devGlobal = 0, devSecure = 0, adbGlobal = 0, adbSecure = 0,
            wifiAdbGlobal = 0, wifiAdbSecure = 0, winScale = 1f, transScale = 0.5f, animScale = 1f
        )
        assertTrue(scaleOnly.devOptionsEnabled)
        assertEquals("Disabled", scaleOnly.adbLabel)
    }

    @Test
    fun commandPaletteRegistry_surfacesMatchingQuickLaunchTools() {
        val adbHits = com.droidjunkie.multitool.ui.screens.CommandPaletteRegistry.match("adb", isTensor = true)
        assertTrue(adbHits.any { it.destination == com.droidjunkie.multitool.data.ToolDestination.NETWORK_DEV_LAB })

        val exifHits = com.droidjunkie.multitool.ui.screens.CommandPaletteRegistry.match("exif", isTensor = false)
        assertTrue(exifHits.any { it.destination == com.droidjunkie.multitool.data.ToolDestination.MEDIA_SCRUBBER })

        val tensorHidden = com.droidjunkie.multitool.ui.screens.CommandPaletteRegistry.match("tensor", isTensor = false)
        assertTrue(tensorHidden.none { it.destination == com.droidjunkie.multitool.data.ToolDestination.PIXEL_TENSOR_LAB })

        val tensorShown = com.droidjunkie.multitool.ui.screens.CommandPaletteRegistry.match("tensor", isTensor = true)
        assertTrue(tensorShown.any { it.destination == com.droidjunkie.multitool.data.ToolDestination.PIXEL_TENSOR_LAB })
    }

    @Test
    fun deviceProfileManager_detectsGrapheneOsViaBuildOrPackages() {
        assertTrue(
            com.droidjunkie.multitool.core.DeviceProfileManager.classifyGrapheneOsSignals(
                display = "TQ3A.230901.001.2026040100",
                fingerprint = "google/caiman/caiman:15/AP3A/grapheneos:user/release-keys",
                propDisplayId = "",
                propFlavor = "",
                presentPackages = emptySet()
            )
        )
        assertTrue(
            com.droidjunkie.multitool.core.DeviceProfileManager.classifyGrapheneOsSignals(
                display = "BP1A.260205.002",
                fingerprint = "google/caiman/caiman:16/BP1A:user/release-keys",
                propDisplayId = "",
                propFlavor = "",
                presentPackages = setOf("app.grapheneos.apps")
            )
        )
        assertFalse(
            com.droidjunkie.multitool.core.DeviceProfileManager.classifyGrapheneOsSignals(
                display = "BP1A.260205.002",
                fingerprint = "google/caiman/caiman:16/BP1A:user/release-keys",
                propDisplayId = "BP1A",
                propFlavor = "caiman-user",
                presentPackages = emptySet()
            )
        )
    }

    @Test
    fun amtBackupManager_encryptsDecryptsAndRejectsWrongPassphraseOrBadMagic() {
        val sample = "PK\u0003\u0004dummy-zip-payload-content".toByteArray()
        val encrypted = com.droidjunkie.multitool.core.AmtBackupManager.encryptAmtArchive(sample, "graphene-vault-key")
        val decrypted = com.droidjunkie.multitool.core.AmtBackupManager.decryptAmtArchive(encrypted, "graphene-vault-key")
        assertArrayEquals(sample, decrypted)

        try {
            com.droidjunkie.multitool.core.AmtBackupManager.decryptAmtArchive(encrypted, "wrong-passphrase")
            fail("Expected IOException on wrong passphrase")
        } catch (e: IOException) {
            assertEquals("Incorrect passphrase or corrupted archive", e.message)
        }

        try {
            com.droidjunkie.multitool.core.AmtBackupManager.decryptAmtArchive("BADMAGIC_SHORT".toByteArray(), "graphene-vault-key")
            fail("Expected IOException on corrupted header")
        } catch (e: IOException) {
            assertEquals("Incorrect passphrase or corrupted archive", e.message)
        }
    }

    @Test
    fun storageManager_purgesOnlyFilesOlderThanCutoff() {
        val tempRoot = java.nio.file.Files.createTempDirectory("amt_cache_test").toFile()
        try {
            val oldFile = java.io.File(tempRoot, "old_render.png").apply {
                writeBytes(ByteArray(2048) { 1 })
                setLastModified(System.currentTimeMillis() - 48L * 60L * 60L * 1000L)
            }
            val freshFile = java.io.File(tempRoot, "fresh_render.png").apply {
                writeBytes(ByteArray(1024) { 2 })
                setLastModified(System.currentTimeMillis())
            }
            val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
            val freed = com.droidjunkie.multitool.core.StorageManager.purgeOldFilesInDir(tempRoot, cutoff)
            assertEquals(2048L, freed)
            assertFalse(oldFile.exists())
            assertTrue(freshFile.exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun featureGuideRegistry_providesCompletePlainEnglishGuidesForAllDestinations() {
        for (dest in com.droidjunkie.multitool.data.ToolDestination.entries) {
            val guide = com.droidjunkie.multitool.ui.screens.FeatureGuideRegistry.guideFor(dest)
            assertTrue("Missing title for ${dest.id}", guide.title.isNotBlank())
            assertTrue("Missing whatItDoes for ${dest.id}", guide.whatItDoes.isNotBlank())
            assertTrue("Missing steps for ${dest.id}", guide.howToUseSteps.isNotEmpty())
            assertTrue("Missing permissionBadge for ${dest.id}", guide.permissionBadge.isNotBlank())
            assertTrue("Missing permissionDetails for ${dest.id}", guide.permissionDetails.isNotBlank())
        }
    }

    @Test
    fun rootEnvironmentManager_classifiesProvidersAndParsesModulePropAndSqlite() {
        val (magiskProv, magiskVer) = com.droidjunkie.multitool.root.RootEnvironmentManager.classifyProvider(
            magiskVer = "27.0:MAGISK", ksuVer = "", apatchVer = "", suVer = "27.0:MAGISKSU"
        )
        assertEquals(com.droidjunkie.multitool.root.RootProvider.MAGISK, magiskProv)
        assertEquals("27.0:MAGISK", magiskVer)

        val (ksuProv, _) = com.droidjunkie.multitool.root.RootEnvironmentManager.classifyProvider(
            magiskVer = "", ksuVer = "ksud 1.0.2", apatchVer = "", suVer = ""
        )
        assertEquals(com.droidjunkie.multitool.root.RootProvider.KERNELSU, ksuProv)

        val (apatchProv, _) = com.droidjunkie.multitool.root.RootEnvironmentManager.classifyProvider(
            magiskVer = "", ksuVer = "", apatchVer = "apd 10912", suVer = ""
        )
        assertEquals(com.droidjunkie.multitool.root.RootProvider.APATCH, apatchProv)

        val mod = com.droidjunkie.multitool.root.RootEnvironmentManager.parseModuleProp(
            fallbackId = "playintegrityfix",
            propText = """
                id=playintegrityfix
                name=Play Integrity Fix
                version=v17.9
                author=chiteroman
                description=Local module test description
            """.trimIndent(),
            isDisabled = true,
            isPendingRemoval = false,
            isPendingUpdate = true
        )
        assertEquals("Play Integrity Fix", mod.name)
        assertEquals("v17.9", mod.version)
        assertEquals("chiteroman", mod.author)
        assertTrue(mod.isDisabled)
        assertTrue(mod.isPendingUpdate)
        assertFalse(mod.isPendingRemoval)

        assertEquals(1, com.droidjunkie.multitool.root.RootEnvironmentManager.parseSqliteInt("value=1"))
        assertEquals(0, com.droidjunkie.multitool.root.RootEnvironmentManager.parseSqliteInt("0"))
        assertNull(com.droidjunkie.multitool.root.RootEnvironmentManager.parseSqliteInt(""))
    }

    @Test
    fun phase2Engines_detectZygiskVariantsParseBracketedZramAndDecodeProcNetTcp() {
        assertEquals(
            "ReZygisk",
            com.droidjunkie.multitool.root.RootEnvironmentManager.detectZygiskEngine(
                builtInEnabled = true, hasZygiskNext = false, hasReZygisk = true
            )
        )
        assertEquals(
            "Zygisk Next",
            com.droidjunkie.multitool.root.RootEnvironmentManager.detectZygiskEngine(
                builtInEnabled = false, hasZygiskNext = true, hasReZygisk = false
            )
        )
        assertEquals(
            "Built-in",
            com.droidjunkie.multitool.root.RootEnvironmentManager.detectZygiskEngine(
                builtInEnabled = true, hasZygiskNext = false, hasReZygisk = false
            )
        )
        assertEquals(
            "Off",
            com.droidjunkie.multitool.root.RootEnvironmentManager.detectZygiskEngine(
                builtInEnabled = false, hasZygiskNext = false, hasReZygisk = false
            )
        )

        val (activeAlg, availAlgs) = com.droidjunkie.multitool.root.HardwareAndThermalController.parseBracketedOptions(
            "lzo lz4 [zstd] deflate"
        )
        assertEquals("zstd", activeAlg)
        assertEquals(listOf("lzo", "lz4", "zstd", "deflate"), availAlgs)

        // 0100007F:1F90 -> 127.0.0.1:8080
        assertEquals(
            "127.0.0.1:8080",
            com.droidjunkie.multitool.root.PrivacyAndIntegrityManager.decodeHexIpPort("0100007F:1F90")
        )
        val sockets = com.droidjunkie.multitool.root.PrivacyAndIntegrityManager.parseProcNetTcp(
            listOf(
                "sl local_address rem_address st tx_queue rx_queue tr tm->when retrnsmt uid timeout inode",
                "0: 0100007F:1F90 00000000:0000 0A 00000000:00000000 00:00000000 00000000 10123 0 12345"
            )
        )
        assertEquals(1, sockets.size)
        assertEquals("127.0.0.1:8080", sockets[0].localEndpoint)
        assertEquals("LISTEN", sockets[0].stateLabel)
        assertEquals(10123, sockets[0].uid)
    }

    @Test
    fun phase3And4Engines_parseBinaryHeadersWolPacketRadioBandsAndAutomationRules() {
        // 5G/LTE & Wi-Fi 6E/7 band classification
        assertEquals("Excellent", com.droidjunkie.multitool.diagnostics.DeepDiagnosticsEngine.classifyRsrpQuality(-80))
        assertEquals("Weak", com.droidjunkie.multitool.diagnostics.DeepDiagnosticsEngine.classifyRsrpQuality(-120))
        val (band6, ch6) = com.droidjunkie.multitool.diagnostics.DeepDiagnosticsEngine.frequencyToBandAndChannel(6175)
        assertTrue(band6.contains("6 GHz"))
        assertEquals(45, ch6)

        // Binary header parser: ANDROID! boot image & CrAU payload.bin & AVB0
        val bootHeader = ByteArray(64)
        "ANDROID!".toByteArray().copyInto(bootHeader, 0)
        val parsedBoot = com.droidjunkie.multitool.tools.BundleInstallerAndAuditor.parseBinaryHeader("init_boot.img", bootHeader)
        assertTrue(parsedBoot.formatLabel.contains("Boot Image"))

        val payloadHeader = ByteArray(32)
        "CrAU".toByteArray().copyInto(payloadHeader, 0)
        val parsedPayload = com.droidjunkie.multitool.tools.BundleInstallerAndAuditor.parseBinaryHeader("payload.bin", payloadHeader)
        assertTrue(parsedPayload.formatLabel.contains("payload.bin"))

        val avbHeader = ByteArray(140)
        "AVB0".toByteArray().copyInto(avbHeader, 0)
        val parsedAvb = com.droidjunkie.multitool.tools.BundleInstallerAndAuditor.parseBinaryHeader("vbmeta.img", avbHeader)
        assertTrue(parsedAvb.formatLabel.contains("AVB"))

        // Wake-on-LAN 102-byte magic packet
        val wol = com.droidjunkie.multitool.tools.BundleInstallerAndAuditor.buildWakeOnLanMagicPacket("AA:BB:CC:DD:EE:FF")
        assertTrue(wol != null)
        assertEquals(102, wol!!.size)
        assertEquals(0xFF.toByte(), wol[0])
        assertEquals(0xFF.toByte(), wol[5])
        assertEquals(0xAA.toByte(), wol[6])
        assertEquals(0xFF.toByte(), wol[101])
        assertNull(com.droidjunkie.multitool.tools.BundleInstallerAndAuditor.buildWakeOnLanMagicPacket("INVALID"))

        // Event-driven local rule evaluation
        val rules = listOf(
            com.droidjunkie.multitool.automation.LocalAutomationRule(
                id = "r1", title = "Charge Stop",
                triggerType = com.droidjunkie.multitool.automation.RuleTriggerType.BATTERY_CHARGE_STOP,
                thresholdValue = 80, actionSummary = "Stop", enabled = true
            ),
            com.droidjunkie.multitool.automation.LocalAutomationRule(
                id = "r2", title = "Thermal Guard",
                triggerType = com.droidjunkie.multitool.automation.RuleTriggerType.THERMAL_CPU_THROTTLE,
                thresholdValue = 42, actionSummary = "Throttle", enabled = true
            ),
            com.droidjunkie.multitool.automation.LocalAutomationRule(
                id = "r3", title = "Wi-Fi Disconnect",
                triggerType = com.droidjunkie.multitool.automation.RuleTriggerType.WIFI_DISCONNECT_PRIVACY,
                thresholdValue = 0, actionSummary = "Lock", enabled = true
            )
        )
        val triggered = com.droidjunkie.multitool.automation.LocalRuleEngine.evaluateRules(
            snapshot = com.droidjunkie.multitool.automation.RuleDeviceSnapshot(
                batteryPercent = 85,
                isCharging = true,
                tempCelsius = 43.5f,
                wifiConnected = false
            ),
            rules = rules
        )
        assertEquals(3, triggered.size)
    }

    @Test
    fun version070Engines_riskGuardSkinGatingSnapshotRollbackAndLocalAdbParsing() {
        // 4-tier SystemRiskGuard assessment (PROTECTED / CRITICAL / CAUTION / SAFE)
        assertEquals(
            com.droidjunkie.multitool.core.RiskLevel.PROTECTED,
            com.droidjunkie.multitool.core.SystemRiskGuard.assessPackageAction("com.android.systemui").level
        )
        assertEquals(
            com.droidjunkie.multitool.core.RiskLevel.CRITICAL,
            com.droidjunkie.multitool.core.SystemRiskGuard.assessPackageAction("com.android.providers.settings").level
        )
        assertEquals(
            com.droidjunkie.multitool.core.RiskLevel.CAUTION,
            com.droidjunkie.multitool.core.SystemRiskGuard.assessPackageAction("com.google.android.aicore").level
        )
        assertEquals(
            com.droidjunkie.multitool.core.RiskLevel.CAUTION,
            com.droidjunkie.multitool.core.SystemRiskGuard.assessPackageAction("com.samsung.android.game.gos").level
        )
        assertEquals(
            com.droidjunkie.multitool.core.RiskLevel.SAFE,
            com.droidjunkie.multitool.core.SystemRiskGuard.assessPackageAction("com.google.android.youtube").level
        )

        // OEM & Skin classification
        assertEquals(
            com.droidjunkie.multitool.core.DeviceSkin.GRAPHENE_OS,
            com.droidjunkie.multitool.core.DeviceProfileManager.classifyDeviceSkin(true, "Google", "google", "", "")
        )
        assertEquals(
            com.droidjunkie.multitool.core.DeviceSkin.PIXEL_UI,
            com.droidjunkie.multitool.core.DeviceProfileManager.classifyDeviceSkin(false, "Google", "google", "", "")
        )
        assertEquals(
            com.droidjunkie.multitool.core.DeviceSkin.SAMSUNG_ONE_UI,
            com.droidjunkie.multitool.core.DeviceProfileManager.classifyDeviceSkin(false, "samsung", "samsung", "60100", "")
        )
        assertEquals(
            com.droidjunkie.multitool.core.DeviceSkin.ONEPLUS_OXYGEN_OS,
            com.droidjunkie.multitool.core.DeviceProfileManager.classifyDeviceSkin(false, "OnePlus", "OnePlus", "", "15.0")
        )

        // Strict skin gating for OEM debloat profiles
        val pixelProfiles = com.droidjunkie.multitool.debloat.OemDebloatManager.profilesForSkin(com.droidjunkie.multitool.core.DeviceSkin.PIXEL_UI)
        assertTrue(pixelProfiles.isNotEmpty() && pixelProfiles.all { it.targetSkin == com.droidjunkie.multitool.core.DeviceSkin.PIXEL_UI })
        val grapheneProfiles = com.droidjunkie.multitool.debloat.OemDebloatManager.profilesForSkin(com.droidjunkie.multitool.core.DeviceSkin.GRAPHENE_OS)
        assertTrue(grapheneProfiles.isEmpty())

        // Pre-flight snapshot JSON round-trip
        val json = com.droidjunkie.multitool.debloat.OemDebloatManager.serializeSnapshotJson(
            profileTitle = "Pixel Bloat & Demo Strip",
            timestamp = 1700000000000L,
            removed = listOf("com.google.android.youtube", "com.google.android.apps.tips"),
            disabled = listOf("com.google.android.feedback")
        )
        val parsedSnap = com.droidjunkie.multitool.debloat.OemDebloatManager.parseSnapshotJson("snapshot.json", json)
        assertTrue(parsedSnap != null)
        assertEquals("Pixel Bloat & Demo Strip", parsedSnap!!.profileTitle)
        assertEquals(2, parsedSnap.packagesRemoved.size)
        assertEquals(1, parsedSnap.packagesDisabled.size)

        // LocalAdbClient inline pairing reply parser & FastRootEngine KEY=VALUE parser
        assertEquals(37123 to "482910", com.droidjunkie.multitool.adb.LocalAdbClient.parseInlinePairingReply("37123:482910", 0))
        assertEquals(41234 to "123456", com.droidjunkie.multitool.adb.LocalAdbClient.parseInlinePairingReply("123456", 41234))
        assertNull(com.droidjunkie.multitool.adb.LocalAdbClient.parseInlinePairingReply("bad", 41234))

        val kv = com.droidjunkie.multitool.root.FastRootEngine.parseKeyValueLines(
            listOf("SLOT=_a", "SELINUX=Enforcing", "MODS=4")
        )
        assertEquals("_a", kv["SLOT"])
        assertEquals("Enforcing", kv["SELINUX"])
        assertEquals("4", kv["MODS"])
    }

    @Test
    fun version071Engines_amtProfilePackEncyclopediaNaturalSearchAndShowcaseMasker() {
        // Screenshots enabled by default on fresh & migrated preferences
        val defaults = com.droidjunkie.multitool.data.AppPreferences()
        assertTrue(defaults.allowScreenshots)
        assertFalse(defaults.engineerMode)
        assertFalse(defaults.showcaseDemoMode)

        // Natural-language intent search
        val drainHits = com.droidjunkie.multitool.core.GoalBundlesAndHealthEngine.searchNaturalIntents("stop battery drain")
        assertTrue(drainHits.any { it.destination == com.droidjunkie.multitool.data.ToolDestination.NON_ROOT_WORKBENCH })
        val animHits = com.droidjunkie.multitool.core.GoalBundlesAndHealthEngine.searchNaturalIntents("faster animations")
        assertTrue(animHits.any { it.id == "intent_faster_anim" })
        val bloatHits = com.droidjunkie.multitool.core.GoalBundlesAndHealthEngine.searchNaturalIntents("remove bloat")
        assertTrue(bloatHits.any { it.id == "intent_remove_bloat" })

        // Showcase / Demo Mode masking
        assertEquals("Pixel 10 Pro (Demo)", com.droidjunkie.multitool.core.ShowcaseMasker.maskDeviceName("My Real Phone", true))
        assertEquals("My Real Phone", com.droidjunkie.multitool.core.ShowcaseMasker.maskDeviceName("My Real Phone", false))
        assertEquals("192.168.10.42", com.droidjunkie.multitool.core.ShowcaseMasker.maskIpAddress("10.0.0.55", true))

        // .amtprofile JSON pack serialization, parsing, and Dry-Run command generation
        val pack = com.droidjunkie.multitool.core.AmtProfilePack(
            schemaVersion = 1,
            name = "Pixel Clean 0.75x",
            author = "DroidJunkie",
            targetSkin = "PIXEL_UI",
            animationScale = 0.75f,
            densityDpi = 411,
            debloatPackages = listOf("com.google.android.youtube", "com.google.android.apps.tips"),
            chargeStopThresholdPct = 80
        )
        val serialized = com.droidjunkie.multitool.core.ProfilePackAndEncyclopedia.serializePack(pack)
        val parsed = com.droidjunkie.multitool.core.ProfilePackAndEncyclopedia.parsePack(serialized)
        assertTrue(parsed != null)
        assertEquals("Pixel Clean 0.75x", parsed!!.name)
        assertEquals(0.75f, parsed.animationScale, 0.01f)
        assertEquals(411, parsed.densityDpi)
        assertEquals(2, parsed.debloatPackages.size)

        val dryCmds = com.droidjunkie.multitool.core.ProfilePackAndEncyclopedia.buildDryRunCommands(parsed)
        assertTrue(dryCmds.any { it.contains("window_animation_scale 0.75") })
        assertTrue(dryCmds.any { it.contains("wm density 411") })
        assertTrue(dryCmds.any { it.contains("pm uninstall -k --user 0 com.google.android.youtube") })

        // Offline Tweak Encyclopedia search
        assertTrue(com.droidjunkie.multitool.core.ProfilePackAndEncyclopedia.searchEncyclopedia("schedutil").isNotEmpty())
        assertTrue(com.droidjunkie.multitool.core.ProfilePackAndEncyclopedia.searchEncyclopedia("RUN_ANY_IN_BACKGROUND").isNotEmpty())

        // 0.7.2-beta direct search hits ("EXIF", "YouTube", "0.75x", "DNS")
        assertTrue(com.droidjunkie.multitool.core.GoalBundlesAndHealthEngine.searchNaturalIntents("EXIF").any {
            it.destination == com.droidjunkie.multitool.data.ToolDestination.MEDIA_SCRUBBER
        })
        assertTrue(com.droidjunkie.multitool.core.GoalBundlesAndHealthEngine.searchNaturalIntents("YouTube").any {
            it.destination == com.droidjunkie.multitool.data.ToolDestination.NON_ROOT_WORKBENCH
        })
        assertTrue(com.droidjunkie.multitool.core.GoalBundlesAndHealthEngine.searchNaturalIntents("0.75x").any {
            it.destination == com.droidjunkie.multitool.data.ToolDestination.NON_ROOT_WORKBENCH
        })
        assertTrue(com.droidjunkie.multitool.core.GoalBundlesAndHealthEngine.searchNaturalIntents("DNS").any {
            it.destination == com.droidjunkie.multitool.data.ToolDestination.NON_ROOT_WORKBENCH
        })

        // 0.8.0-beta 3-tier UnifiedShellRouter priority: Root -> Built-In Wireless ADB -> Standard Mode
        assertEquals(
            com.droidjunkie.multitool.shell.ShellBackend.ROOT,
            com.droidjunkie.multitool.shell.UnifiedShellRouter.resolveBackendPriority(rootReady = true, localAdbReady = true)
        )
        assertEquals(
            com.droidjunkie.multitool.shell.ShellBackend.LOCAL_ADB,
            com.droidjunkie.multitool.shell.UnifiedShellRouter.resolveBackendPriority(rootReady = false, localAdbReady = true)
        )
        assertEquals(
            com.droidjunkie.multitool.shell.ShellBackend.UNPRIVILEGED,
            com.droidjunkie.multitool.shell.UnifiedShellRouter.resolveBackendPriority(rootReady = false, localAdbReady = false)
        )

        // Strict 127.0.0.1 loopback validation & persistent shell sentinel parsing
        assertTrue(com.droidjunkie.multitool.adb.LocalAdbClient.isStrictLoopbackHost("127.0.0.1"))
        assertFalse(com.droidjunkie.multitool.adb.LocalAdbClient.isStrictLoopbackHost("192.168.1.50"))
        assertFalse(com.droidjunkie.multitool.adb.LocalAdbClient.isStrictLoopbackHost("example.com"))

        val sentinelOk = com.droidjunkie.multitool.adb.LocalAdbClient.parseSentinelOutput(
            "uid=2000(shell)\n__AMT_EXIT_7_0__\n",
            "__AMT_EXIT_7_"
        )
        assertEquals("uid=2000(shell)" to 0, sentinelOk)
        val sentinelErr = com.droidjunkie.multitool.adb.LocalAdbClient.parseSentinelOutput(
            "Permission denied\n__AMT_EXIT_8_1__",
            "__AMT_EXIT_8_"
        )
        assertEquals("Permission denied" to 1, sentinelErr)
        assertEquals(
            null,
            com.droidjunkie.multitool.adb.LocalAdbClient.parseSentinelOutput("partial output...", "__AMT_EXIT_9_")
        )
    }

    @Test
    fun commandSnapshotAndFeatureFlagsEngineWorkOffline() {
        val specs = com.droidjunkie.multitool.core.CommandSnapshotStore.extractSnapshotSpecs(
            "settings put global window_animation_scale 0.75 && cmd appops set com.example.app WAKE_LOCK ignore && cmd device_config put systemui enable_test true"
        )
        assertEquals(3, specs.size)
        assertEquals("settings get global window_animation_scale", specs[0].readCommand)
        assertEquals("cmd appops get com.example.app WAKE_LOCK", specs[1].readCommand)
        assertEquals("cmd device_config get systemui enable_test", specs[2].readCommand)

        val settingsRevert = com.droidjunkie.multitool.core.CommandSnapshotStore.buildRevertCommand(
            com.droidjunkie.multitool.core.CommandSnapshotEntry(
                snapshotKey = "settings:global:window_animation_scale",
                kind = com.droidjunkie.multitool.core.SnapshotKind.SETTINGS,
                namespaceOrPackage = "global",
                targetKeyOrOp = "window_animation_scale",
                priorValue = "1.0"
            )
        )
        assertEquals("settings put global window_animation_scale 1.0", settingsRevert)

        val unsetDelete = com.droidjunkie.multitool.core.CommandSnapshotStore.buildRevertCommand(
            com.droidjunkie.multitool.core.CommandSnapshotEntry(
                snapshotKey = "device_config:systemui:enable_test",
                kind = com.droidjunkie.multitool.core.SnapshotKind.DEVICE_CONFIG,
                namespaceOrPackage = "systemui",
                targetKeyOrOp = "enable_test",
                priorValue = "null"
            )
        )
        assertEquals("cmd device_config delete systemui enable_test", unsetDelete)

        // DeviceConfig output parsing across namespaces
        val sampleConfig = """
            systemui/enable_clock_seconds=true
            privacy/location_indicators_enabled=false
            window_manager/freeform_caption=1
        """.trimIndent()
        val allFlags = com.droidjunkie.multitool.core.FeatureFlagsAndDeviceConfigEngine.parseDeviceConfigOutput(sampleConfig)
        assertEquals(3, allFlags.size)
        val sysUiOnly = com.droidjunkie.multitool.core.FeatureFlagsAndDeviceConfigEngine.parseDeviceConfigOutput(sampleConfig, "systemui")
        assertEquals(1, sysUiOnly.size)
        assertEquals("enable_clock_seconds", sysUiOnly.first().key)

        // Exported OEM diagnostic activity parser
        val sampleDumpsys = """
            Activity Resolver Table:
              com.android.systemui/.tuner.TunerActivity filter 1234
              com.android.phone/.settings.RadioInfo filter 5678
              com.example.hidden/.DiagnosticActivity exported=false
        """.trimIndent()
        val activities = com.droidjunkie.multitool.core.FeatureFlagsAndDeviceConfigEngine.parseDiagnosticActivities(sampleDumpsys)
        assertEquals(2, activities.size)
        assertTrue(activities.any { it.componentName == "com.android.systemui/.tuner.TunerActivity" })
        assertTrue(activities.any { it.componentName == "com.android.phone/.settings.RadioInfo" })

        // .amtprofile flags + macros JSON roundtrip
        val json = com.droidjunkie.multitool.core.FeatureFlagsAndDeviceConfigEngine.serializeFlagsAndMacrosProfile(
            name = "Pixel Lab Pack",
            flags = sysUiOnly,
            macroCommands = listOf("dumpsys deviceidle force-idle", "pm trim-caches 999999999999")
        )
        val (parsedFlags, parsedMacros) = com.droidjunkie.multitool.core.FeatureFlagsAndDeviceConfigEngine.parseFlagsAndMacrosProfile(json)
        assertEquals(1, parsedFlags.size)
        assertEquals("true", parsedFlags.first().value)
        assertEquals(2, parsedMacros.size)
    }

    @Test
    fun v101GlobalSearchReconnectGuidanceAndFlightRecorderHeaderWork() {
        // Global Search Registry resolves key System & Lab + Daily & Field tools
        val dnsHits = com.droidjunkie.multitool.ui.components.GlobalToolSearchRegistry.search("DNS")
        assertTrue(dnsHits.any { it.id == "privacy_dns" && it.nonRootSubTab == 3 })

        val cacheHits = com.droidjunkie.multitool.ui.components.GlobalToolSearchRegistry.search("cache")
        assertTrue(cacheHits.any { it.id == "apps_debloat" && it.nonRootSubTab == 1 })

        val exifHits = com.droidjunkie.multitool.ui.components.GlobalToolSearchRegistry.search("EXIF")
        assertTrue(exifHits.any { it.id == "exif_strip" })

        // OEM & Android 10-13 reconnect diagnostics
        val android10Msg = com.droidjunkie.multitool.adb.LocalAdbClient.buildReconnectGuidance(sdkInt = 29, manufacturer = "Google")
        assertTrue(android10Msg.contains("Android 10"))
        val samsungMsg = com.droidjunkie.multitool.adb.LocalAdbClient.buildReconnectGuidance(sdkInt = 34, manufacturer = "samsung")
        assertTrue(samsungMsg.contains("Samsung"))
        val onePlusMsg = com.droidjunkie.multitool.adb.LocalAdbClient.buildReconnectGuidance(sdkInt = 34, manufacturer = "OnePlus")
        assertTrue(onePlusMsg.contains("OxygenOS"))

        // Flight Recorder device header format
        val header = com.droidjunkie.multitool.core.CrashLogger.buildDeviceHeader(modeLabel = "ADB")
        assertTrue(header.startsWith("ColdShell v"))
        assertTrue(header.contains("| Mode: ADB"))
    }
}
