# myai-adapter-out-plugin-loader

File-system adapter for plugins: reads plugin JARs (identity from the manifest attributes in `PluginManifest`) from the bundled and the installed plugin directory, seeds and updates the installed directory (`.initialized` marker, `.automatic-update`), and loads each plugin through `ServiceLoader` in its own class loader that sees only the JDK and `com.linkintersystems.myai.plugin.api`. JDK only.
