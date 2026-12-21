# Keep Room entities, DAOs, and database classes
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Keep zip4j model reflection cleanly
-keep class net.lingala.zip4j.model.** { *; }
-dontwarn net.lingala.zip4j.**

# Strip verbose debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
    public static int i(...);
}
