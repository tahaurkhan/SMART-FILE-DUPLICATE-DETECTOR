package com.example.pr_1_file_dupe;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.CheckBoxTreeTableCell;
import javafx.scene.control.cell.TreeItemPropertyValueFactory;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class DuplicatesController {

    @FXML private TreeTableView<FileData>            duplicatesTable;
    @FXML private TreeTableColumn<FileData, Boolean> selectCol;
    @FXML private TreeTableColumn<FileData, String>  nameCol;
    @FXML private TreeTableColumn<FileData, String>  typeCol;
    @FXML private TreeTableColumn<FileData, Long>    sizeCol;
    @FXML private TreeTableColumn<FileData, String>  pathCol;
    @FXML private TreeTableColumn<FileData, Void>    actionCol;

    @FXML private Label  totalGroupsLabel;
    @FXML private Label  wastedSpaceLabel;
    @FXML private Label  totalFilesLabel;
    @FXML private Label  selectedCountLabel;
    @FXML private VBox   noDataPane;

    @FXML private ToggleButton filterAll;
    @FXML private ToggleButton filterImages;
    @FXML private ToggleButton filterVideos;
    @FXML private ToggleButton filterDocs;
    @FXML private ToggleButton filterOthers;
    @FXML private ComboBox<String> sortDropdown;

    private Map<String, List<FileData>> masterData;

    private static final Set<String> IMAGE_TYPES = Set.of("jpg", "jpeg", "png", "gif", "bmp", "webp");
    private static final Set<String> VIDEO_TYPES = Set.of("mp4", "mkv", "avi", "mov", "wmv");
    private static final Set<String> DOC_TYPES = Set.of("pdf", "doc", "docx", "txt", "xlsx", "pptx", "csv");

    @FXML
    public void exportToCSV() {
        if (DashboardController.lastScanResults == null || DashboardController.lastScanResults.isEmpty()) return;

        javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
        fileChooser.setTitle("Save Duplicate Report");
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        fileChooser.setInitialFileName("Duplicate_Scan_Report_" + timestamp + ".csv");
        fileChooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"));
        File file = fileChooser.showSaveDialog(duplicatesTable.getScene().getWindow());

        if (file != null) {
            try (java.io.PrintWriter writer = new java.io.PrintWriter(file)) {
                writer.println("Group,File Name,Size (Bytes),Path");
                int groupNumber = 1;
                for (List<FileData> fileList : DashboardController.lastScanResults.values()) {
                    if (fileList.size() > 1) { 
                        for (FileData data : fileList) {
                            writer.println("Group " + groupNumber + ",\"" + data.getName() + "\"," + data.getSize() + ",\"" + data.getPath() + "\"");
                        }
                        groupNumber++;
                    }
                }
                new Alert(Alert.AlertType.INFORMATION, "Report saved to:\n" + file.getAbsolutePath()).showAndWait();
            } catch (Exception e) { e.printStackTrace(); }
        }
    }

    @FXML
    public void initialize() {
        // 1. Setup Columns
        selectCol.setCellValueFactory(cellData -> {
            TreeItem<FileData> item = cellData.getValue();
            if (item instanceof CheckBoxTreeItem) {
                return ((CheckBoxTreeItem<FileData>) item).selectedProperty();
            }
            return new javafx.beans.property.SimpleBooleanProperty(false);
        });
        selectCol.setCellFactory(CheckBoxTreeTableCell.forTreeTableColumn(selectCol));

        nameCol.setCellValueFactory(new TreeItemPropertyValueFactory<>("name"));
        typeCol.setCellValueFactory(new TreeItemPropertyValueFactory<>("type"));

        sizeCol.setCellValueFactory(new TreeItemPropertyValueFactory<>("size"));
        sizeCol.setCellFactory(col -> new TreeTableCell<>() {
            @Override
            protected void updateItem(Long item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : formatSize(item));
            }
        });

        pathCol.setCellValueFactory(new TreeItemPropertyValueFactory<>("path"));
        pathCol.setCellFactory(col -> new TreeTableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null); setTooltip(null);
                } else {
                    setText(item); setTooltip(new Tooltip(item));
                }
            }
        });

        // 2. Constrain column widths to table viewport and add row interactions (double-click + context menu)
        duplicatesTable.setColumnResizePolicy(TreeTableView.CONSTRAINED_RESIZE_POLICY);
        duplicatesTable.setRowFactory(tv -> {
            TreeTableRow<FileData> row = new TreeTableRow<>();

            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    FileData data = row.getItem();
                    if (data != null && !"Group".equals(data.getType())) {
                        openOrPreviewFile(data);
                    }
                }
            });

            ContextMenu rowMenu = new ContextMenu();

            MenuItem openItem = new MenuItem("Open / Preview");
            openItem.setOnAction(e -> {
                FileData data = row.getItem();
                if (data != null && !"Group".equals(data.getType())) {
                    openOrPreviewFile(data);
                }
            });

            MenuItem openFolderItem = new MenuItem("Open Containing Folder");
            openFolderItem.setOnAction(e -> {
                FileData data = row.getItem();
                if (data != null && !"Group".equals(data.getType())) {
                    File parent = new File(data.getPath()).getParentFile();
                    if (parent != null && parent.exists()) {
                        openWithOS(parent.getAbsolutePath());
                    } else {
                        new Alert(Alert.AlertType.ERROR, "Containing folder not found!").showAndWait();
                    }
                }
            });

            MenuItem keepOnlyThisItem = new MenuItem("Keep Only This (Select Other Copies)");
            keepOnlyThisItem.setOnAction(e -> {
                TreeItem<FileData> clickedItem = row.getTreeItem();
                if (clickedItem != null && clickedItem.getParent() != null) {
                    for (TreeItem<FileData> sibling : clickedItem.getParent().getChildren()) {
                        if (sibling instanceof CheckBoxTreeItem<FileData> cbItem) {
                            cbItem.setSelected(sibling != clickedItem);
                        }
                    }
                    refreshSelectedCount();
                }
            });

            rowMenu.getItems().addAll(openItem, openFolderItem, new SeparatorMenuItem(), keepOnlyThisItem);

            row.itemProperty().addListener((obs, oldItem, newItem) -> {
                if (newItem == null || "Group".equals(newItem.getType())) {
                    row.setContextMenu(null);
                } else {
                    row.setContextMenu(rowMenu);
                }
            });

            return row;
        });

        // 3. Setup Filters and Sorting
        sortDropdown.setValue("Largest First");
        ToggleGroup filterGroup = new ToggleGroup();
        filterAll.setToggleGroup(filterGroup);
        filterImages.setToggleGroup(filterGroup);
        filterVideos.setToggleGroup(filterGroup);
        filterDocs.setToggleGroup(filterGroup);
        filterOthers.setToggleGroup(filterGroup);
        filterAll.setSelected(true);

        filterGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal == null) oldVal.setSelected(true);
        });

        // 4. Load Data
        if (DashboardController.lastScanResults != null && !DashboardController.lastScanResults.isEmpty()) {
            masterData = DashboardController.lastScanResults;
            buildTable(masterData);
        } else {
            showNoData(true);
        }
    }

    private void openOrPreviewFile(FileData data) {
        if (isPreviewable(data.getName())) {
            openFilePreview(data);
        } else {
            openWithOS(data.getPath());
        }
    }

    private boolean isPreviewable(String fileName) {
        if (fileName == null || !fileName.contains(".")) return false;
        String ext = fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase();
        return ext.matches("jpg|jpeg|png|gif|bmp|webp|txt|java|xml|json|csv|log|md|properties");
    }

    private void openFilePreview(FileData data) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/example/pr_1_file_dupe/fxml/file-preview.fxml"));
            Parent root = loader.load();
            
            FilePreviewController controller = loader.getController();
            controller.setFileData(data);

            Stage stage = new Stage();
            stage.setTitle("Preview: " + data.getName());
            stage.setScene(new Scene(root));
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

 // 🔥 FIXED: OS-Specific Opener
    private void openWithOS(String filePath) {
        try {
            File file = new File(filePath);
            if (!file.exists()) {
                new Alert(Alert.AlertType.ERROR, "File not found! It may have been moved or deleted.").showAndWait();
                return;
            }

            String os = System.getProperty("os.name").toLowerCase();

            // Native handling for Linux systems
            if (os.contains("linux")) {
                Runtime.getRuntime().exec(new String[]{"xdg-open", file.getAbsolutePath()});
            } 
            // Fallback for Windows and Mac
            else if (java.awt.Desktop.isDesktopSupported()) {
                java.awt.Desktop.getDesktop().open(file);
            } else {
                new Alert(Alert.AlertType.WARNING, "Cannot open file. Desktop API not supported on this OS.").showAndWait();
            }
            
        } catch (Exception e) {
            System.out.println("Error opening file externally: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    private void buildTable(Map<String, List<FileData>> data) {
        showNoData(data == null || data.isEmpty());
        if (data == null || data.isEmpty()) return;

        CheckBoxTreeItem<FileData> root = new CheckBoxTreeItem<>(new FileData("Root", "", 0, ""));

        long totalWasted = 0;
        int  totalFiles  = 0;
        int  groupNum    = 1;

        List<Map.Entry<String, List<FileData>>> entries = new ArrayList<>(data.entrySet());
        sortEntries(entries);

        for (Map.Entry<String, List<FileData>> entry : entries) {
            List<FileData> files = entry.getValue();
            if (files == null || files.isEmpty()) continue;

            long fileSize    = files.get(0).getSize();
            long wastedBytes = fileSize * (files.size() - 1);
            totalWasted += wastedBytes;
            totalFiles  += files.size();

            FileData newest = files.stream().max(Comparator.comparingLong(f -> new File(f.getPath()).lastModified())).orElse(files.get(0));

            String groupLabel = String.format("Group %d    (%d files)  —  %s  %s", groupNum, files.size(), formatSize(fileSize), files.get(0).getType().toUpperCase());
            FileData header = new FileData(groupLabel, "Group", fileSize, "Wasted: " + formatSize(wastedBytes));

            CheckBoxTreeItem<FileData> groupNode = new CheckBoxTreeItem<>(header);
            groupNode.setExpanded(true);
            groupNode.setIndependent(false);

            for (FileData f : files) {
                CheckBoxTreeItem<FileData> childNode = new CheckBoxTreeItem<>(f);
                childNode.setSelected(!f.getPath().equals(newest.getPath()));
                childNode.selectedProperty().addListener((obs, oldVal, newVal) -> refreshSelectedCount());
                groupNode.getChildren().add(childNode);
            }

            root.getChildren().add(groupNode);
            groupNum++;
        }

        duplicatesTable.setRoot(root);
        duplicatesTable.setShowRoot(false);

        totalGroupsLabel.setText(String.valueOf(data.size()));
        wastedSpaceLabel.setText(formatSize(totalWasted));
        totalFilesLabel.setText(String.valueOf(totalFiles));
        refreshSelectedCount();
        duplicatesTable.scrollTo(0);
    }

    @FXML public void applyFilter() {
        if (masterData == null) return;
        if (filterAll.isSelected()) { buildTable(masterData); return; }

        Map<String, List<FileData>> filtered = new LinkedHashMap<>();
        for (Map.Entry<String, List<FileData>> entry : masterData.entrySet()) {
            String type = entry.getValue().get(0).getType().toLowerCase();
            boolean keep = false;

            if (filterImages.isSelected() && IMAGE_TYPES.contains(type)) keep = true;
            if (filterVideos.isSelected() && VIDEO_TYPES.contains(type)) keep = true;
            if (filterDocs.isSelected()   && DOC_TYPES.contains(type))   keep = true;
            if (filterOthers.isSelected() && !IMAGE_TYPES.contains(type) && !VIDEO_TYPES.contains(type) && !DOC_TYPES.contains(type)) keep = true;

            if (keep) filtered.put(entry.getKey(), entry.getValue());
        }
        buildTable(filtered);
    }

    @FXML public void applySort() { if (masterData != null) buildTable(masterData); }

    private void sortEntries(List<Map.Entry<String, List<FileData>>> entries) {
        String sort = sortDropdown.getValue();
        if (sort == null) return;
        switch (sort) {
            case "Largest First"  -> entries.sort((a, b) -> Long.compare(b.getValue().get(0).getSize(), a.getValue().get(0).getSize()));
            case "Smallest First" -> entries.sort(Comparator.comparingLong(e -> e.getValue().get(0).getSize()));
            case "Most Copies"    -> entries.sort((a, b) -> Integer.compare(b.getValue().size(), a.getValue().size()));
            case "File Name A-Z"  -> entries.sort(Comparator.comparing(e -> e.getValue().get(0).getName()));
        }
    }

    @FXML public void selectAll() { forEachFile(n -> n.setSelected(true)); refreshSelectedCount(); }
    @FXML public void selectNone() { forEachFile(n -> n.setSelected(false)); refreshSelectedCount(); }

    @FXML
    public void selectAllButFirst() {
        TreeItem<FileData> root = duplicatesTable.getRoot();
        if (root == null) return;
        for (TreeItem<FileData> group : root.getChildren()) {
            boolean first = true;
            for (TreeItem<FileData> node : group.getChildren()) {
                ((CheckBoxTreeItem<FileData>)node).setSelected(!first);
                first = false;
            }
        }
        refreshSelectedCount();
    }

    private void forEachFile(java.util.function.Consumer<CheckBoxTreeItem<FileData>> action) {
        TreeItem<FileData> root = duplicatesTable.getRoot();
        if (root == null) return;
        for (TreeItem<FileData> group : root.getChildren())
            for (TreeItem<FileData> node  : group.getChildren())
                action.accept((CheckBoxTreeItem<FileData>) node);
    }

    private void refreshSelectedCount() {
        long count = 0;
        TreeItem<FileData> root = duplicatesTable.getRoot();
        if (root != null)
            for (TreeItem<FileData> g : root.getChildren())
                for (TreeItem<FileData> n : g.getChildren())
                    if (((CheckBoxTreeItem<FileData>)n).isSelected()) count++;
        selectedCountLabel.setText(count + " files selected");
    }

    @FXML
    public void deleteSelected() {
        TreeItem<FileData> root = duplicatesTable.getRoot();
        if (root == null) return;

        List<TreeItem<FileData>> toRemove    = new ArrayList<>();
        List<TreeItem<FileData>> emptyGroups = new ArrayList<>();
        int  deleted   = 0;
        long totalSize = 0;
        
        boolean isSafeMode = new DataStore().isSafeMode();

        for (TreeItem<FileData> group : root.getChildren()) {
            for (TreeItem<FileData> node : group.getChildren()) {
                FileData f = node.getValue();
                
                if (((CheckBoxTreeItem<FileData>)node).isSelected() && !f.getType().equals("Group")) {
                    File target = new File(f.getPath());
                    boolean success = false;

                    if (target.exists()) {
                        try {
                            if (isSafeMode && java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.MOVE_TO_TRASH)) {
                                success = java.awt.Desktop.getDesktop().moveToTrash(target);
                            } else {
                                success = target.delete();
                            }
                        } catch (Exception e) { System.out.println("Trash error: " + e.getMessage()); }

                        if (success) {
                            totalSize += f.getSize();
                            deleted++;
                            RecoveryController.addToLog(f);
                        }
                    }
                    toRemove.add(node);
                }
            }
        }

        toRemove.forEach(n -> n.getParent().getChildren().remove(n));
        root.getChildren().stream().filter(g -> g.getChildren().size() <= 1).forEach(emptyGroups::add);
        root.getChildren().removeAll(emptyGroups);

        new DataStore().updateStats(totalSize, emptyGroups.size(), 0);

        long remainingWaste = 0;
        int  remainingFiles = 0;
        for (TreeItem<FileData> g : root.getChildren())
            for (TreeItem<FileData> n : g.getChildren()) {
                remainingFiles++;
                remainingWaste += n.getValue().getSize();
            }
        totalGroupsLabel.setText(String.valueOf(root.getChildren().size()));
        wastedSpaceLabel.setText(formatSize(remainingWaste));
        totalFilesLabel.setText(String.valueOf(remainingFiles));

        refreshSelectedCount();

        new Alert(Alert.AlertType.INFORMATION, "Moved " + deleted + " files. (" + formatSize(totalSize) + " reclaimed).").showAndWait();
    }

    private void showNoData(boolean show) {
        noDataPane.setVisible(show);
        noDataPane.setManaged(show);
        duplicatesTable.setVisible(!show);
        duplicatesTable.setManaged(!show);
    }

    private String formatSize(long bytes) {
        if (bytes >= 1024L * 1024 * 1024) return String.format("%.1f GB", bytes / (1024.0 * 1024 * 1024));
        if (bytes >= 1024 * 1024) return String.format("%.1f MB", bytes / (1024.0 * 1024));
        return String.format("%.1f KB", bytes / 1024.0);
    }
}
