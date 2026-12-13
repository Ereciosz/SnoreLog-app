# LiteRT (TensorFlow Lite) calls into Java from native code; keep its classes as they are.
-keep class org.tensorflow.lite.** { *; }
-keep class com.google.ai.edge.litert.** { *; }
-dontwarn org.tensorflow.lite.**

# Line numbers in Play Console crash reports (with the uploaded mapping file)
-keepattributes SourceFile,LineNumberTable
