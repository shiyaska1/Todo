# Keep data model classes (Retrofit/Gson reflection relies on field names).
-keep class com.quicknet.mytodo.data.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn okhttp3.**
-dontwarn retrofit2.**
