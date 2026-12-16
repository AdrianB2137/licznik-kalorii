# Reguły R8 dla wersji release. Room, Retrofit, kotlinx.serialization,
# Navigation i CameraX dostarczają własne reguły.

# ML Kit (skaner kodów) znajduje swoje komponenty po nazwach klas z manifestu
# i tworzy je refleksją. Pełny tryb R8 przerabiał jego wnętrze tak, że
# BarcodeScanning.getClient() kończył się NullPointerException, więc ML Kit
# zostaje nietknięty.
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_barcode.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_barcode_bundled.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_common.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
