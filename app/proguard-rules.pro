# Reglas de R8 para el build release (isMinifyEnabled = true).

# Gson lee y escribe los DTO y la cola de pendientes por reflexión: sus nombres de campo deben conservarse.
-keep class com.mpazpro3.app.data.remote.** { *; }
-keepattributes Signature
-keepattributes *Annotation*

# Gson 2.10 no trae sus propias reglas: sin estas, R8 (modo completo) borra la firma genérica de
# los TypeToken y la app se cierra al abrir ("TypeToken must be created with a type argument").
-keep,allowobfuscation,allowshrinking class com.google.gson.reflect.TypeToken
-keep,allowobfuscation,allowshrinking class * extends com.google.gson.reflect.TypeToken

-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**