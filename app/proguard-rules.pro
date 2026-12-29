-keep class android.app.StatusBarManager { *; }
-keepclassmembers class com.zpic.launcher.data.** { *** Companion; }

# Kotlin's null checks on parameters and on values from Java: never hit in a release, but every function paid for the
# call and the dex carried its name strings. "!!" (checkNotNull) is left alone, as code relies on it throwing.
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkNotNullParameter(java.lang.Object, java.lang.String);
    public static void checkNotNullExpressionValue(java.lang.Object, java.lang.String);
    public static void checkParameterIsNotNull(java.lang.Object, java.lang.String);
    public static void checkExpressionValueIsNotNull(java.lang.Object, java.lang.String);
    public static void checkReturnedValueIsNotNull(java.lang.Object, java.lang.String);
    public static void checkFieldIsNotNull(java.lang.Object, java.lang.String);
}
# Debug and verbose logs are for development only.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

# One flat package and widened access let R8 inline and merge more across classes: a smaller dex that loads faster.
-repackageclasses
-allowaccessmodification
