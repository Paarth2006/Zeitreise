# Ktor, kotlinx.serialization, Coil, Koin and Compose bring their own rules, and the app itself uses no
# reflection. Supabase and Gemini are called through Ktor, so they need none either.

# Keeps line numbers, so a crash report can be read with the mapping.txt of its release.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
