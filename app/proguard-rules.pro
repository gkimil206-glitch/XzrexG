# Xzrex - aturan R8 untuk build release.
# Tujuan: R8 tidak gagal karena class yang di-inject builder (classes/enc/*),
# dan semua class Xzrex tetap utuh.
-ignorewarnings
-dontwarn **
-keep class com.xzrex.c.** { *; }
-keep class com.xzrex.c.enc.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
