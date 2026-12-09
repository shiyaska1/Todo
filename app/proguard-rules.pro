# Room generates its DAO implementations at compile time via kapt; nothing
# extra is needed here for it. Kept broad for the data/model classes anyway,
# since minification is currently off (see app/build.gradle.kts).
-keep class com.quicknet.mytodo.data.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
