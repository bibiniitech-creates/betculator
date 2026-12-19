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
-keep public class com.bibiniitech.betculator.MainActivity
-keep public class com.bibiniitech.betculator.widget.BetculatorWidgetProvider
-keep public class com.bibiniitech.betculator.data.sync.FeedSyncWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep AndroidViewModel constructor used by Compose viewModel() factory
-keep class com.bibiniitech.betculator.ui.BetculatorViewModel {
    public <init>(android.app.Application);
}

# Keep Room Database implementations (both app & WorkManager WorkDatabase_Impl) and their default constructors
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Keep enums parsed via Enum.valueOf(String) from Room / SharedPreferences / JSON feed
-keepclassmembers enum com.bibiniitech.betculator.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
