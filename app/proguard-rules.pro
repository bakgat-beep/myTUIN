# Preserve line numbers and file names for readable crash stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room entities, DAOs, and generated database classes.
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# MapLibre Native / JNI callbacks and GeoJSON serialization.
-keep class org.maplibre.android.** { *; }
-dontwarn org.maplibre.android.**
-keep class org.maplibre.geojson.** { *; }
-dontwarn org.maplibre.geojson.**

# WorkManager workers instantiated reflectively.
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep @androidx.hilt.work.HiltWorker class * { *; }

# Hilt / Dagger reflective support.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**