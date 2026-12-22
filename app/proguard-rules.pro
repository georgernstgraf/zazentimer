# Project-specific R8/ProGuard rules.
# The defaults come from getDefaultProguardFile("proguard-android-optimize.txt")
# (in AGP 9.1.1: proguard-header/common/optimizations from the AGP jar) and the
# consumer rules of the libraries.

# Stack trace source attributes: AGP 9.1.1's proguard-android-optimize.txt does
# not include SourceFile/LineNumberTable nor -renamesourcefileattribute, so keep
# them explicitly. Line numbers also make mapping.txt carry line ranges
# (:start:end), which Play relies on for deobfuscated crash/ANR reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Navigation Fragments are instantiated by class name from
# res/navigation/nav_graph.xml. androidx.navigation ships empty consumer rules,
# so keep the fragments (and their constructors) explicitly.
-keep class at.priv.graf.zazentimer.fragments.* extends androidx.fragment.app.Fragment { <init>(); }

# Hilt-generated base classes: keep them as separate classes. R8 vertical class
# merging into the concrete @AndroidEntryPoint class rewrote the generated
# super.onCreate() call to androidx.activity.ComponentActivity.onCreate, skipping
# AppCompatActivity/FragmentActivity.onCreate. ART on API 23 resolves such a
# rewritten invoke-super to the named class, so FragmentActivity.onCreate (and
# with it FragmentManager.dispatchCreate()) never ran on API 23. Keeping the
# generated class intact avoids the rewrite and preserves the normal super chain.
-keep class at.priv.graf.zazentimer.Hilt_* { *; }

# The remaining reflection is covered by library consumer rules:
# - androidx.preference:1.2.1 (Preference inflation; preferences.xml only uses
#   standard Preference classes)
# - androidx.room:room-runtime:2.8.4 (-keep class * extends
#   androidx.room.RoomDatabase { void <init>(); } for AppDatabase_Impl)
# - com.google.dagger:hilt-android:2.59.2 (EntryPoint rules)
# Manifest components (ZazenTimerApplication, ZazenTimerActivity, CrashActivity,
# MeditationService, SectionEndReceiver) are kept automatically by AAPT2/AGP.
