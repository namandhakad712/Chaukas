# ONNX Runtime JNI
-keep class ai.onnxruntime.** { *; }
# Tokenizers JNI
-keep class org.huggingface.tokenizers.** { *; }

# ── Tink (security-crypto): compile-only annotations missing at runtime ──────
-dontwarn com.google.errorprone.annotations.CanIgnoreReturnValue
-dontwarn com.google.errorprone.annotations.CheckReturnValue
-dontwarn com.google.errorprone.annotations.Immutable
-dontwarn com.google.errorprone.annotations.RestrictedApi
-dontwarn javax.annotation.Nullable
-dontwarn javax.annotation.concurrent.GuardedBy
