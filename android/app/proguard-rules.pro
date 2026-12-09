# Keep MediaSessionCompat and AudioTrack classes clean under R8 minification.
-keep class androidx.media.** { *; }
-keep class android.support.v4.media.** { *; }
