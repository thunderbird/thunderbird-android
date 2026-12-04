# Add project specific ProGuard rules here.

# Preserve the line number information for debugging stack traces.
-keepattributes SourceFile,LineNumberTable

# Exception names are frequently used in logging
-keepnames class * extends java.lang.Throwable

# This prevents class merging but allows other obfuscations.
# Necessary as Koin keys definitions by class.
-keep,allowobfuscation,allowshrinking class net.thunderbird.**
-keep,allowobfuscation,allowshrinking class com.fsck.k9.**
-keep,allowobfuscation,allowshrinking class app.k9mail.**

# Type-safe navigation looks up enum route arguments by class name
# and these enums don't appear in any consistent package
-keepnames enum net.thunderbird.**
-keepnames enum com.fsck.k9.**
-keepnames enum app.k9mail.**

# Glide
-keep public class * extends com.bumptech.glide.module.LibraryGlideModule

# OkHttp loads a resource relative to this class, so its package must be preserved
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# Project specific rules
-assumevalues class * extends android.view.View {
    boolean isInEditMode() return false;
}

-keep public class org.openintents.openpgp.**

-keep class com.fsck.k9.mail.oauth.XOAuth2Response { *; }

-keep,allowshrinking class com.tokenautocomplete.TokenCompleteTextView

# Moshi's EnumJsonAdapter uses Class.getField() to map JSON strings to enum constants.
# R8's enum optimization rewrites switch statements to use ordinals, making enum fields
# appear unused, which causes R8 to strip them. This rule preserves all enum constants
# so Moshi can deserialize them at runtime (e.g. via PendingCommandSerializer).
-keep class net.thunderbird.core.common.mail.Flag { *; }

# Moshi uses reflection to read field types. R8 can rewrite List/Map to ArrayList/HashMap,
# which breaks Moshi's collection interface requirement.
-keep class com.fsck.k9.controller.MessagingControllerCommands$* { *; }
