# The zygisk hooker reaches the manager entirely by reflection: it loads
# "<managerPackage>.Constants" out of the injected dex and invokes the static
# setBinder(IBinder) on it. Neither the class nor the method has a call site inside
# this APK, so R8 would otherwise remove or rename both and the binder handshake
# would fail silently at runtime.
-keep class cn.nanoturtle.rootmys9280.manager.Constants {
    public static boolean setBinder(android.os.IBinder);
}

# ParasiticManagerHooker redirects the resolved activity to this class by name.
-keep class cn.nanoturtle.rootmys9280.manager.ui.MainActivity { <init>(); }

# Shizuku UserServices are instantiated reflectively via (Context) constructor.
-keep class cn.nanoturtle.rootmys9280.manager.rootmy.SamTimerUserService { *; }
-keep class cn.nanoturtle.rootmys9280.manager.rootmy.WacomHid99491UserService { *; }

# AIDL stubs and the parcelables crossing the daemon boundary.
-keep class cn.nanoturtle.rootmys9280.ipc.** { *; }
-keep class rikka.parcelablelist.** { *; }

# libadb.so（提取自 Shizuku 13.6.0）的 JNI_OnLoad 用**硬编码类名**
# FindClass("moe/shizuku/manager/adb/PairingContext") 来 RegisterNatives。
# Kotlin 侧虽有引用，但不足以让 R8 保住原始类名：一旦被重命名，
# FindClass 返回 null，RegisterNatives 立刻触发
#   JNI DETECTED ERROR IN APPLICATION: java_class == null
# 进程直接 SIGABRT（tombstone 里可见），用户看到的是「输入配对码后 App 闪退」。
# 凡「native 按字符串找类」的类都必须显式 keep 原名。
-keep class moe.shizuku.manager.adb.** { *; }

# JNI 按「类名 + 方法名」查找 native 实现（Java_<包>_<类>_<方法>），
# 一旦这两个名字被 R8 改写，第一次调用 native 方法就抛 UnsatisfiedLinkError
# —— 库本身其实 loadLibrary 成功了，报错信息会极具误导性。
# 这类「按字符串跨语言解析」的符号必须保名。
-keepclasseswithmembernames class cn.nanoturtle.rootmys9280.manager.rootmy.dirtyfrag.DirtyFragNative {
    native <methods>;
}
-keepnames class cn.nanoturtle.rootmys9280.manager.rootmy.dirtyfrag.DirtyFragNative

# kotlinx.serialization keeps generated serializers reachable from the companion.
-keepclassmembers class **$$serializer { *** descriptor; }
-keepclasseswithmembers class ** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Gson models are constructed reflectively from field names.
-keepclassmembers class cn.nanoturtle.rootmys9280.manager.data.model.** { <fields>; }

# An enum's constants are reached reflectively: Enum.valueOf asks the class for its values()
# method by name. Kotlin no longer calls that method itself — `entries` compiles to its own
# synthetic field — so the last call site is usually gone and R8 shrinks values() away, which
# leaves every enum in the APK undeserializable. Compose saved instance state is what reaches it
# here: Parcel has no enum case and java.lang.Enum is Serializable, so a saved enum is written
# as VAL_SERIALIZABLE, and restoring the activity after its process died threw
# NoSuchMethodException on the navigation suite's own state value (#871). AGP's
# proguard-android-optimize.txt carries this stanza, but that file has not been on the
# proguardFiles list since #263, so it has to be written out here.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# The same restore path reaches Parcelables, and finds their CREATOR by a reflective field lookup
# that R8 cannot see either, so it drops the field from every class that does not otherwise
# reference it. Compose keeps its own state in one: a `mutableStateOf` that survives process death
# is a ParcelableSnapshotMutableState, and reading it back threw BadParcelableException. The legacy
# manager carried this rule by hand; the rewrite in #796 did not bring it across.
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# OkHttp / Okio ship analysis-only references to optional platform classes.
-dontwarn okhttp3.internal.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# androidx.window compiles against the OEM window extensions and the older sidecar
# interface. Neither ships in the SDK — they are provided by the device at runtime, and
# on a device that has neither the library falls back — so R8 sees the references as
# unresolvable and refuses to complete. The navigation suite scaffold pulls the library
# in, so the manager inherits them whether or not it ever asks about a folding screen.
-dontwarn androidx.window.extensions.**
-dontwarn androidx.window.sidecar.**
