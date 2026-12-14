# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.moneymanager.app.core.model.**$$serializer { *; }
-keep,includedescriptorclasses class com.moneymanager.app.core.security.**$$serializer { *; }
-keep,includedescriptorclasses class com.moneymanager.app.core.storage.**$$serializer { *; }
-keepclassmembers class com.moneymanager.app.core.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.moneymanager.app.core.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.moneymanager.app.core.security.** {
    *** Companion;
}
-keepclasseswithmembers class com.moneymanager.app.core.security.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.moneymanager.app.core.storage.** {
    *** Companion;
}
-keepclasseswithmembers class com.moneymanager.app.core.storage.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Remove debug/verbose logging in release builds if any inadvertently exist
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
    public static int i(...);
}
