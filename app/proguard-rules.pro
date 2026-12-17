# ---------------------------------------------------------------------------
# Betculator Release R8 Obfuscation & Keep Rules
# ---------------------------------------------------------------------------

# Flatten package hierarchy in release builds to hinder static reverse engineering
-repackageclasses 'o'
-allowaccessmodification

# Keep line numbers & source attribute minimal for Play Console mapping deobfuscation
-keepattributes LineNumberTable
-renamesourcefileattribute SourceFile

# Strip verbose/debug/info logs from release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}

# Keep Android entry points (Activity, AppWidgetProvider, WorkManager Worker)
-keep public class com.bibiniitech.betcalculator.MainActivity
-keep public class com.bibiniitech.betcalculator.widget.BetculatorWidgetProvider
-keep public class com.bibiniitech.betcalculator.data.sync.FeedSyncWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep AndroidViewModel constructor used by Compose viewModel() factory
-keep class com.bibiniitech.betcalculator.ui.BetculatorViewModel {
    public <init>(android.app.Application);
}

# Keep Room Database, DAOs, and Entity fields used by generated Room implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Keep enums parsed via Enum.valueOf(String) from Room / SharedPreferences / JSON feed
-keepclassmembers enum com.bibiniitech.betcalculator.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
