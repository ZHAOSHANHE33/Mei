# Please add these rules to your existing keep rules in order to suppress warnings.
# This is generated automatically by the Android Gradle plugin.
-dontwarn java.awt.image.BufferedImage
-dontwarn javax.imageio.ImageIO
-dontwarn javax.imageio.stream.ImageInputStream

-keep,allowobfuscation,allowshrinking @dagger.hilt.EntryPoint class * { void (); }
-keep,allowobfuscation,allowshrinking @dagger.hilt.android.AndroidEntryPoint class * { <init>(); }
-keep class * extends androidx.room.RoomDatabase { <init> (); }
# Please add these rules to your existing keep rules in order to suppress warnings.
# This is generated automatically by the Android Gradle plugin.
-dontwarn coil3.PlatformContext
-dontwarn java.awt.Graphics2D
-dontwarn java.awt.Image
-dontwarn java.awt.geom.AffineTransform
-dontwarn java.awt.image.ImageObserver
-dontwarn java.awt.image.RenderedImage
-dontwarn java.lang.management.ManagementFactory
-dontwarn java.lang.management.RuntimeMXBean
-dontwarn javax.imageio.ImageWriter
-dontwarn javax.imageio.stream.ImageOutputStream
-dontwarn javax.swing.filechooser.FileFilter

# zstd-jni resolves these classes and methods by their original JNI names.
-keep class com.github.luben.zstd.** { *; }

# JNI 桥接：native 侧（libmei_usb / libmei_beatnet）按原类名与方法名查找符号，
# release 开启 R8 混淆后必须保留，否则运行时会 UnsatisfiedLinkError。
-keep class com.ljyh.mei.playback.usb.UsbNativeBridge { *; }
-keep class com.ljyh.mei.playback.transition.BeatNetRuntime { *; }

# quickjs-kt 的 JNI 桥接与回调（JsObjectHandle_jniKt / BindingCallbackContext_jniKt 等），
# 避免 release 混淆后 JS 插件（musicfree 音源等）失效。
-keep class com.dokar.quickjs.** { *; }

# kotlinx.serialization: 保留 @Serializable 生成类，避免 R8 裁掉导致 JSON 解析崩溃
-keepclassmembers class kotlinx.serialization.** { *; }
-if @kotlinx.serialization.Serializable class **
-keep class <1>$$serializer { *; }
