# Targeted ProGuard rules for WhatsFork (no blanket keep rules)
-keep class com.whatsfork.bridge.** { *; }
-keep interface com.whatsfork.bridge.EventCallback { *; }

# Keep Room database implementations and entities
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# Keep AndroidX ProfileInstaller & Biometric reflection hooks
-keep class androidx.profileinstaller.** { *; }
-dontwarn kotlinx.coroutines.debug.**
