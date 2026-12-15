# Proguard / R8 rules for Saakshi
-keep class com.k2fsa.sherpa.onnx.** { *; }
-keep class com.google.ai.edge.litertlm.** { *; }
-keep class com.google.mlkit.** { *; }
-keep class com.google.zxing.** { *; }
-dontwarn com.k2fsa.sherpa.onnx.**
-dontwarn com.google.ai.edge.litertlm.**
