# kotlinx.serialization ships its own rules; keep our serializable models just in case.
-keep,includedescriptorclasses class dev.orbit.launcher.data.**$$serializer { *; }
-keepclassmembers class dev.orbit.launcher.data.** { *** Companion; }
