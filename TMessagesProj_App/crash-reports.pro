# Crash reports name the type of an exception and the open screen in plain text, which the mapping file does not undo.
-keepnames,allowoptimization class * extends java.lang.Throwable
-keepnames,allowoptimization class * extends org.telegram.ui.ActionBar.BaseFragment
