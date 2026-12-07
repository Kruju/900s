# Keep the app's own classes unobfuscated: readable crash traces, and enum names
# (stored in DataStore) stay stable. Libraries are still shrunk.
-keep class app.ninehundreds.** { *; }
