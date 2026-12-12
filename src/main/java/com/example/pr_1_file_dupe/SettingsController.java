package com.example.pr_1_file_dupe;

import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.Duration;
import com.example.pr_1_file_dupe.HashDatabase;

public class SettingsController {

    @FXML private ComboBox<String> algoDropdown;
    @FXML private CheckBox         skipHiddenCheckbox;
    @FXML private CheckBox         skipSystemFilesCheckbox; 
    @FXML private TextField        minSizeInput;
    @FXML private Label            statusLabel;
    @FXML private ToggleButton     safeModeToggle;
    @FXML private Label            safeModeDesc;
    @FXML private ToggleButton     soundToggle;
    @FXML private Slider           volumeSlider;
    @FXML private ToggleButton     darkModeToggle;
    @FXML private Label            darkModeDesc;

    private DataStore store;
    private PauseTransition saveIndicator; // Used to hide the "Saved ✓" text after a few seconds

    @FXML
    public void initialize() {
        store = new DataStore();

        // Setup the fading "Saved" indicator timer
        saveIndicator = new PauseTransition(Duration.seconds(2));
        saveIndicator.setOnFinished(e -> statusLabel.setText(""));

        // 1. LOAD INITIAL VALUES FROM DATASTORE
        algoDropdown.setValue(store.getHashAlgorithm());
        skipHiddenCheckbox.setSelected(store.isSkipHidden());
        minSizeInput.setText(String.valueOf(store.getMinFileSizeKB()));
        
        // Load Sound
        soundToggle.setSelected(store.isSoundEnabled());
        soundToggle.setText(store.isSoundEnabled() ? "ON" : "OFF");
        volumeSlider.setValue(store.getSoundVolume());

        // Load Dark Mode
        syncThemeUI();

        // Load Safe Mode
        boolean initialSafe = store.isSafeMode();
        safeModeToggle.setSelected(initialSafe);
        updateSafeModeUI(initialSafe);

        // ---------------------------------------------------------
        // 2. ATTACH AUTO-SAVE LISTENERS
        // ---------------------------------------------------------

        algoDropdown.valueProperty().addListener((obs, oldVal, newVal) -> {
            store.setHashAlgorithm(newVal);
            showSaved();
        });

        skipHiddenCheckbox.selectedProperty().addListener((obs, oldVal, newVal) -> {
            store.setSkipHidden(newVal);
            showSaved();
        });

        // Smart text listener: Forces numeric input only, saves instantly
        minSizeInput.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal.matches("\\d*")) {
                minSizeInput.setText(newVal.replaceAll("[^\\d]", ""));
            } else if (!newVal.isEmpty()) {
                try {
                    store.setMinFileSizeKB(Long.parseLong(newVal));
                    showSaved();
                } catch (NumberFormatException ignored) {}
            }
        });

        soundToggle.selectedProperty().addListener((obs, oldVal, newVal) -> {
            store.setSoundEnabled(newVal);
            soundToggle.setText(newVal ? "ON" : "OFF");
            com.example.pr_1_file_dupe.utils.SoundManager.setSoundEnabled(newVal);
            showSaved();
        });

        volumeSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            double vol = newVal.doubleValue();
            store.setSoundVolume(vol);
            com.example.pr_1_file_dupe.utils.SoundManager.setVolume(vol);
            showSaved();
        });

        safeModeToggle.selectedProperty().addListener((obs, oldVal, newVal) -> {
            store.setSafeMode(newVal);
            updateSafeModeUI(newVal);

            if (!newVal) {
                Alert warn = new Alert(Alert.AlertType.WARNING);
                warn.setTitle("Safe Mode Disabled");
                warn.setHeaderText("⚠ Permanent deletion enabled");
                warn.setContentText("Safe mode is OFF.\nFiles will be PERMANENTLY deleted.\nAre you sure?");
                warn.showAndWait();
            }
            showSaved();
        });

        if (darkModeToggle != null) {
            darkModeToggle.selectedProperty().addListener((obs, oldVal, newVal) -> {
                if (store.isDarkTheme() != newVal) {
                    store.setDarkTheme(newVal);
                    ThemeManager.apply(darkModeToggle.getScene(), newVal);
                    showSaved();
                }
                updateDarkModeUI(newVal);
            });
        }
    }

    /**
     * Syncs the Dark Mode toggle with the persisted DataStore value (e.g. after Ctrl+T).
     */
    public void syncThemeUI() {
        if (darkModeToggle == null) return;
        boolean dark = new DataStore().isDarkTheme();
        darkModeToggle.setSelected(dark);
        updateDarkModeUI(dark);
    }

    private void updateDarkModeUI(boolean dark) {
        if (darkModeToggle != null) {
            darkModeToggle.setText(dark ? "DARK" : "LIGHT");
            darkModeToggle.setStyle(dark
                    ? "-fx-background-color: #00BFA5; -fx-text-fill: #121212; -fx-background-radius: 20; -fx-padding: 5 18; -fx-font-weight: bold; -fx-cursor: hand;"
                    : "-fx-background-color: #e0f4f4; -fx-text-fill: #006565; -fx-background-radius: 20; -fx-padding: 5 18; -fx-font-weight: bold; -fx-cursor: hand;"
            );
        }
        if (darkModeDesc != null) {
            darkModeDesc.setText(dark ? "Dark mode active — easier on the eyes at night" : "Light mode active — bright, clean workspace");
        }
    }

    // Helper to update Safe Mode colors
    private void updateSafeModeUI(boolean safe) {
        safeModeToggle.setText(safe ? "ON" : "OFF");
        safeModeToggle.setStyle(safe
                ? "-fx-background-color: #27ae60; -fx-text-fill: white; -fx-background-radius: 20; -fx-padding: 5 18; -fx-font-weight: bold;"
                : "-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-background-radius: 20; -fx-padding: 5 18; -fx-font-weight: bold;"
        );
        safeModeDesc.setText(safe ? "ON — Files moved to Trash (recoverable)" : "OFF — Files permanently deleted ⚠");
        safeModeDesc.setStyle(safe ? "-fx-text-fill: #27ae60; -fx-font-size: 12px;" : "-fx-text-fill: #e74c3c; -fx-font-size: 12px; -fx-font-weight: bold;");
    }

    // Displays the "Auto-saved" text and fades it out after 2 seconds
    private void showSaved() {
        statusLabel.setStyle("-fx-text-fill: #2ecc71; -fx-font-style: italic;");
        statusLabel.setText("Settings auto-saved ✓");
        saveIndicator.playFromStart(); // Reset timer
    }

    // Button to manually clear the database cache
    @FXML
    public void clearHashCache() {
        new HashDatabase().clearDatabase();
        statusLabel.setStyle("-fx-text-fill: #e67e22; -fx-font-weight: bold;");
        statusLabel.setText("Database Cache Cleared!");
        saveIndicator.playFromStart();
    }
}
