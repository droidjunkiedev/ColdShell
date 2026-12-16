# ColdShell — R8 / ProGuard Keep Rules (v1.0.0)

# Room Entities, DAOs & Database
-keep class com.droidjunkie.multitool.data.** { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class * extends androidx.room.RoomDatabase

# .amtprofile, Snapshot, Feature Flags, Security & DeviceConfig Models
-keep class com.droidjunkie.multitool.core.AmtProfilePack { *; }
-keep class com.droidjunkie.multitool.core.CommandSnapshotEntry { *; }
-keep class com.droidjunkie.multitool.core.DeviceConfigFlagEntry { *; }
-keep class com.droidjunkie.multitool.core.HiddenFeatureItem { *; }
-keep class com.droidjunkie.multitool.core.ExportedDiagnosticActivity { *; }
-keep class com.droidjunkie.multitool.core.ShellMacroItem { *; }
-keep class com.droidjunkie.multitool.debloat.DebloatSnapshotRecord { *; }
-keep class com.droidjunkie.multitool.core.DeviceHardwareProfile { *; }
-keep class com.droidjunkie.multitool.security.** { *; }

# Built-In Pure-JVM Local Wireless ADB (TLS / Conscrypt / Keystore / NsdManager) & Shell Router
-keep class com.droidjunkie.multitool.adb.** { *; }
-keep class com.droidjunkie.multitool.shell.** { *; }
-keep class javax.net.ssl.** { *; }
-keep class java.security.** { *; }
-keep class com.android.org.conscrypt.** { *; }
-dontwarn com.android.org.conscrypt.**
-keep class org.conscrypt.** { *; }
-dontwarn org.conscrypt.**
-keep class android.net.nsd.** { *; }
-keep class * implements android.net.nsd.NsdManager$DiscoveryListener { *; }
-keep class * implements android.net.nsd.NsdManager$ResolveListener { *; }
-keep class * implements android.net.nsd.NsdManager$ServiceInfoCallback { *; }

# Kotlin Coroutines & Serialization Runtime Support
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-dontwarn kotlinx.serialization.**

# Quick Settings TileService Implementations
-keep class com.droidjunkie.multitool.tiles.** { *; }
-keep class * extends android.service.quicksettings.TileService { *; }

# libsu RootService & FileSystemManager Binder IPC
-keep class com.topjohnwu.superuser.** { *; }
-keep class com.droidjunkie.multitool.root.AmtRootFileService { *; }
