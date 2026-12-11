# ---------- WebView JS 桥接 ----------
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
# ---------- Room ----------
-keep class * extends androidx.room.RoomDatabase { *; }
-dontwarn androidx.room.paging.**
-keep class com.miduo.accountmanager.domain.model.** { *; }
# ---------- 序列化 / 反射 ----------
-keepclassmembers class com.miduo.accountmanager.domain.model.Account { *; }
# ---------- 去掉日志 ----------
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
}
