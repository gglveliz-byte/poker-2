# Modelos/DTOs de las respuestas IA (Gson los instancia por reflexión)
-keep class com.pokescan.ai.ai.** { *; }
# UserConfig: Firestore toObject() usa reflexión
-keep class com.pokescan.ai.data.** { *; }
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# Retrofit
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
