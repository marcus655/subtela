# ============================================================
# Subtela — ProGuard / R8 rules
# ============================================================

# ---- ML Kit (OCR, Translation, Language ID) ----
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_** { *; }
-keep class com.google.android.gms.internal.mlkit_translate.** { *; }
-keep class com.google.android.gms.internal.mlkit_langid.** { *; }
-dontwarn com.google.mlkit.**

# ---- Google Play Services (ML Kit runtime) ----
-keep class com.google.android.gms.common.** { *; }
-keep class com.google.android.gms.tasks.** { *; }
-dontwarn com.google.android.gms.**

# ---- Google Play Billing ----
-keep class com.android.vending.billing.** { *; }
-keep class com.android.billingclient.** { *; }
-dontwarn com.android.billingclient.**

# ---- Firebase (analytics + crashlytics, optional) ----
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

# ---- Kotlin Coroutines ----
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn kotlinx.coroutines.**

# ---- Jetpack Compose ----
-dontwarn androidx.compose.**

# ---- DataStore Preferences ----
-keep class androidx.datastore.** { *; }
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite { *; }

# ---- Kotlin Serialization (se usado futuramente) ----
-keepattributes *Annotation*
-keep class kotlin.Metadata { *; }

# ---- Manter nomes de exceções pra stack traces legíveis ----
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ---- App classes que usam reflection (Parcelize) ----
-keep class br.com.tradutela.model.** { *; }
-keep class br.com.tradutela.overlay.OverlayState { *; }
-keep class br.com.tradutela.overlay.OverlayAction { *; }
