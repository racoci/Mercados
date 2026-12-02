# Proguard rules for Room, Retrofit, OkHttp, Jsoup, ZXing
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class * extends androidx.room.RoomDatabase
-dontwarn org.jsoup.**
