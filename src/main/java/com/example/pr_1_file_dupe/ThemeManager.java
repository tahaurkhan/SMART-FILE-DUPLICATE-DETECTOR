package com.example.pr_1_file_dupe;

import javafx.scene.Scene;

import java.net.URL;

/**
 * Manages switching between Light Mode (application.css) and Dark Mode (dark-theme.css).
 */
public final class ThemeManager {

    public static final String LIGHT_THEME = "/com/example/pr_1_file_dupe/CSS/application.css";
    public static final String DARK_THEME  = "/com/example/pr_1_file_dupe/CSS/dark-theme.css";

    private ThemeManager() {
    }

    /**
     * Applies the persisted theme from DataStore to the given Scene.
     */
    public static void apply(Scene scene) {
        if (scene == null) return;
        boolean dark = new DataStore().isDarkTheme();
        apply(scene, dark);
    }

    /**
     * Applies either dark or light stylesheet to the given Scene.
     */
    public static void apply(Scene scene, boolean dark) {
        if (scene == null) return;
        String path = dark ? DARK_THEME : LIGHT_THEME;
        URL resource = ThemeManager.class.getResource(path);
        if (resource == null) return;

        scene.getStylesheets().clear();
        scene.getStylesheets().add(resource.toExternalForm());
    }

    /**
     * Toggles the theme, persists the choice in DataStore, and applies it to the Scene.
     *
     * @return true if dark mode is now active, false if light mode is active
     */
    public static boolean toggle(Scene scene) {
        DataStore store = new DataStore();
        boolean nextDark = !store.isDarkTheme();
        store.setDarkTheme(nextDark);
        apply(scene, nextDark);
        return nextDark;
    }
}
