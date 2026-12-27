# Required by the location SDK's reflective service and internal models.
-keep class com.amap.api.location.** { *; }
-keep class com.amap.api.fence.** { *; }
-keep class com.loc.** { *; }
-keep class com.autonavi.aps.amapapi.model.** { *; }
# libapssdk.so looks these up by name; if one is renamed or loses a member the
# whole native library fails to load. AMap's published rules leave them out.
-keep class com.autonavi.jni.location.security.NativeCore { *; }
-keep class com.amap.location.support.security.gnssrtk.** { *; }
-keep class com.amap.location.support.bean.gnss.** { *; }
-keep class com.amap.location.support.bean.location.AmapLocation { *; }
-keep class com.amap.location.support.log.ALLog { *; }
# Present only in AMap's combined SDK. The standalone location artifact keeps
# the branch disabled but still contains the bytecode reference.
-dontwarn com.amap.ams.gnss.GnssSoftLocator
