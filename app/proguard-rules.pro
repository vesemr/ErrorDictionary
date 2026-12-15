# Kotlin Metadata & Coroutines
-keep class kotlin.Metadata { *; }
-dontwarn kotlinx.coroutines.**

# Room Database (AppDatabase_Impl reflection koruması)
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *
-keepclassmembers class * extends androidx.room.RoomDatabase {
    public <init>();
}
-keep class com.example.errordictionary.data.local.** { *; }

# ViewModel & AndroidViewModel yapıcı koruması
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application, ...);
}

# Model & Uygulama Sınıfları
-keep class com.vesemr.errordictionary.ErrorItem { *; }