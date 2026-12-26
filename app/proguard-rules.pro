-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep class kotlinx.serialization.** { *; }
-keep class com.regain.clone.data.model.** { *; }
-keep class com.regain.clone.data.db.** { *; }
-keep class com.regain.clone.util.** { *; }
