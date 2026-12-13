# Keep NextLib FFmpeg JNI entry points
-keep class io.github.anilbeesetti.nextlib.** { *; }
-dontwarn io.github.anilbeesetti.nextlib.**

# Keep Media3 / ExoPlayer reflection & renderer constructors
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**