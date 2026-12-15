# OpenCV 通过 JNI 按类名/方法名访问 Java 层，不能混淆。
-keep class org.opencv.** { *; }
-keepclassmembers class org.opencv.** { *; }

# MediaCodec / CameraX 反射用到的类由各自库规则保留；这里只关闭 OpenCV 的告警。
-dontwarn org.opencv.**
