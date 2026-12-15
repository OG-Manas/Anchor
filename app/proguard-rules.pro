# Anchor Release ProGuard / R8 Rules

# Keep Room exported entities/DAOs minimal reflection entries
-keepclassmembers class * extends androidx.room.RoomDatabase {
    void <init>();
}

# Strip verbose debug logs in release builds (Zero-leak privacy hygiene)
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
