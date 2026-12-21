# Room and Compose ship their own consumer rules.

# Belt and braces: strip any android.util.Log call from release builds so numbers / call data can
# never reach logcat, even if a log line slips into the code (SourceHygieneTest also forbids them).
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
    public static boolean isLoggable(...);
}
