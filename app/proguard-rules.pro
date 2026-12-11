# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.basicfit.pplu.domain.model.**$$serializer { *; }
-keepclassmembers class com.basicfit.pplu.domain.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.basicfit.pplu.domain.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.basicfit.pplu.domain.model.FlexibleStringSerializer { *; }

# Keep Service & BroadcastReceiver
-keep class com.basicfit.pplu.platform.timer.RestTimerService { *; }
-keep class com.basicfit.pplu.platform.timer.RestTimerService$AlarmReceiver { *; }

# Keep Glance Widgets & Health Connect Rationale
-keep class com.basicfit.pplu.platform.widget.** { *; }
-keep class com.basicfit.pplu.platform.health.** { *; }
