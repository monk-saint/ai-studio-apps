# ProGuard / R8 rules for Nonogram: Logic Pic Puzzle

# Keep Room database, DAOs, and entities
-keep class com.nonogram.logicpuzzle.data.NonogramDatabase { *; }
-keep class com.nonogram.logicpuzzle.data.NonogramDatabase_Impl { *; }
-keep class com.nonogram.logicpuzzle.data.PuzzleProgressEntity { *; }
-keep interface com.nonogram.logicpuzzle.data.PuzzleProgressDao { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Keep Google Mobile Ads SDK classes and callbacks safely
-keep public class com.google.android.gms.ads.** { public *; }
-keep public class com.google.ads.** { public *; }
-dontwarn com.google.android.gms.ads.**

# Keep Compose ViewModel constructors
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
