package com.youtubedownloader.controller;

import com.youtubedownloader.model.FormatItem;
import com.youtubedownloader.service.YtDlpService;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;

import java.net.URL;
import java.io.File;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.prefs.Preferences;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.control.cell.CheckBoxTableCell;
import javafx.scene.layout.HBox;
import java.awt.Desktop;
import java.util.*;
import java.util.stream.Collectors;

public class DownloaderController implements Initializable {

    @FXML private TextField urlField;
    @FXML private Button analyzeBtn;
    @FXML private TableView<FormatItem> formatsTable;
    @FXML private TableColumn<FormatItem, Boolean> colSelect;
    @FXML private TableColumn<FormatItem, String> colTitle;
    @FXML private TableColumn<FormatItem, String> colRes;
    @FXML private TableColumn<FormatItem, String> colExt;
    @FXML private TableColumn<FormatItem, String> colSize;
    @FXML private TableColumn<FormatItem, Void> colAction;

    @FXML private Button downloadBtn;
    @FXML private Label statusLabel;
    @FXML private ProgressBar progressBar;
    
    @FXML private ComboBox<String> filterType;
    @FXML private ComboBox<String> filterQuality;
    @FXML private CheckBox checkPlaylist;

    private YtDlpService ytDlpService;
    private final Queue<FormatItem> downloadQueue = new LinkedList<>();
    private List<FormatItem> allFormats = new java.util.ArrayList<>();
    private final AtomicInteger activeDownloads = new AtomicInteger(0);
    private static final int MAX_CONCURRENT_DOWNLOADS = 3;
    private Preferences prefs;
    private String currentSubfolder = "";

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        ytDlpService = new YtDlpService();
        prefs = Preferences.userNodeForPackage(DownloaderController.class);
        setupTable();
        
        // Setup Filters
        if (filterType != null && filterQuality != null) {
            filterType.getItems().addAll("Todos", "Solo MP4", "Solo Audio", "Solo Video");
            String savedType = prefs.get("filterType", "Todos");
            filterType.getSelectionModel().select(savedType);
            filterType.setOnAction(e -> {
                prefs.put("filterType", filterType.getValue());
                applyFilters();
            });

            filterQuality.getItems().addAll("Todas", "Mejor Calidad", "Menor Calidad");
            String savedQuality = prefs.get("filterQuality", "Todas");
            filterQuality.getSelectionModel().select(savedQuality);
            filterQuality.setOnAction(e -> {
                prefs.put("filterQuality", filterQuality.getValue());
                applyFilters();
            });
        }
        
        if (checkPlaylist != null) {
            boolean savedPlaylist = prefs.getBoolean("checkPlaylist", false);
            checkPlaylist.setSelected(savedPlaylist);
            checkPlaylist.setOnAction(e -> {
                prefs.putBoolean("checkPlaylist", checkPlaylist.isSelected());
            });
        }

        // Enable download button always so users can select and queue
        downloadBtn.setDisable(false);

        // Initialize yt-dlp in background
        checkYtDlp();
    }
    
    private void appendLog(String message) {
        System.out.println(message);
    }

    private void setupTable() {
        formatsTable.setEditable(true);
        
        colSelect.setCellValueFactory(cellData -> cellData.getValue().selectedProperty());
        colSelect.setCellFactory(CheckBoxTableCell.forTableColumn(colSelect));
        
        // Header Select All
        CheckBox selectAll = new CheckBox();
        colSelect.setGraphic(selectAll);
        selectAll.setOnAction(e -> {
            for (FormatItem item : formatsTable.getItems()) {
                item.setSelected(selectAll.isSelected());
            }
        });
        
        colTitle.setCellValueFactory(new PropertyValueFactory<>("title"));
        colRes.setCellValueFactory(new PropertyValueFactory<>("resolution"));
        colExt.setCellValueFactory(new PropertyValueFactory<>("extension"));
        colSize.setCellValueFactory(new PropertyValueFactory<>("size"));
        
        colAction.setCellFactory(param -> new TableCell<>() {
            private final Button btnRowDl = new Button("Descargar");
            private final ProgressBar rowPb = new ProgressBar(0);
            private final Label rowStatusLbl = new Label();
            private final HBox box = new HBox(10, rowPb, rowStatusLbl);

            {
                btnRowDl.getStyleClass().add("btn-accent");
                box.setAlignment(Pos.CENTER);
                
                btnRowDl.setOnAction(e -> {
                    FormatItem item = getTableView().getItems().get(getIndex());
                    if ("Listo".equals(item.getStatus()) || "Fallido".equals(item.getStatus())) {
                        item.setStatus("En cola...");
                        queueFormat(item);
                        getTableView().refresh();
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    FormatItem format = getTableView().getItems().get(getIndex());
                    String status = format.getStatus();
                    
                    if ("Listo".equals(status) || "Fallido".equals(status)) {
                        setGraphic(btnRowDl);
                    } else if ("En cola...".equals(status)) {
                        rowStatusLbl.textProperty().unbind();
                        rowStatusLbl.setText("Esperando...");
                        rowPb.progressProperty().unbind();
                        rowPb.setProgress(0);
                        setGraphic(box);
                    } else if ("Descargando".equals(status)) {
                        rowPb.progressProperty().bind(format.progressProperty());
                        rowStatusLbl.textProperty().bind(Bindings.createStringBinding(() -> 
                            String.format("%.1f %%", format.getProgress() * 100), 
                            format.progressProperty()));
                        setGraphic(box);
                    } else if ("Completado".equals(status)) {
                        rowStatusLbl.textProperty().unbind();
                        rowStatusLbl.setText("Completado");
                        rowPb.progressProperty().unbind();
                        rowPb.setProgress(1.0);
                        setGraphic(box);
                    } else {
                        setGraphic(null);
                    }
                }
            }
        });
    }

    private void checkYtDlp() {
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                appendLog("Checking for yt-dlp...");
                ytDlpService.ensureYtDlpExists(
                    progress -> Platform.runLater(() -> progressBar.setProgress(progress)),
                    status -> {
                        Platform.runLater(() -> statusLabel.setText(status));
                        appendLog(status);
                    }
                );
                
                appendLog("Checking for FFmpeg...");
                ytDlpService.ensureFfmpegExists(
                    progress -> Platform.runLater(() -> progressBar.setProgress(progress)),
                    status -> {
                        Platform.runLater(() -> statusLabel.setText(status));
                        appendLog(status);
                    }
                );

                // Auto-Update yt-dlp (V9)
                ytDlpService.updateYtDlp(status -> {
                    Platform.runLater(() -> statusLabel.setText(status));
                    appendLog(status);
                });
                return null;
            }
            @Override
            protected void succeeded() {
                analyzeBtn.setDisable(false);
                progressBar.setProgress(0.0);
            }
            @Override
            protected void failed() {
                analyzeBtn.setDisable(true);
                statusLabel.setText("Error init yt-dlp: " + getException().getMessage());
                appendLog("ERROR: " + getException().getMessage());
            }
        };

        analyzeBtn.setDisable(true);
        progressBar.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
        new Thread(task).start();
    }

    @FXML
    protected void onAnalyzeClick() {
        String url = urlField.getText().trim();
        if (url.isEmpty()) return;

        analyzeBtn.setDisable(true);
        downloadBtn.setDisable(true);
        statusLabel.setText("Analyzing URL...");
        appendLog("Analyzing URL: " + url + " - this may take a while for playlists.");
        progressBar.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
        formatsTable.getItems().clear();

        Task<List<FormatItem>> analyzeTask = new Task<>() {
            @Override
            protected List<FormatItem> call() throws Exception {
                boolean isPlaylist = checkPlaylist != null && checkPlaylist.isSelected();
                return ytDlpService.getFormats(url, isPlaylist, 
                    msg -> appendLog(msg),
                    status -> Platform.runLater(() -> statusLabel.setText(status))
                );
            }

            @Override
            protected void succeeded() {
                allFormats = getValue();
                applyFilters();
                statusLabel.setText("Found " + allFormats.size() + " formats.");
                appendLog("Analysis complete. Found " + allFormats.size() + " formats.");
                progressBar.setProgress(0.0);
                analyzeBtn.setDisable(false);
                downloadBtn.setDisable(false);
            }

            @Override
            protected void failed() {
                statusLabel.setText("Analysis failed.");
                appendLog("Analysis failed: " + getException().getMessage());
                progressBar.setProgress(0.0);
                analyzeBtn.setDisable(false);
                downloadBtn.setDisable(false);
            }
        };

        new Thread(analyzeTask).start();
    }

    private void applyFilters() {
        if (allFormats == null || allFormats.isEmpty()) return;

        String type = filterType != null ? filterType.getValue() : "Todos";
        String quality = filterQuality != null ? filterQuality.getValue() : "Todas";

        List<FormatItem> filtered = new java.util.ArrayList<>();

        // 1. Filter by Type
        for (FormatItem item : allFormats) {
            String res = item.getResolution();
            if ("Lista".equals(res)) {
                if ("Solo Audio".equals(type)) {
                    item.setExtension("MP3");
                } else {
                    item.setExtension("Auto");
                }
                filtered.add(item);
                continue;
            }

            boolean match = false;
            String vid = item.getVideoCodec();
            String ext = item.getExtension();

            if ("Todos".equals(type)) {
                match = true;
            } else if ("Solo MP4".equals(type)) {
                match = "mp4".equalsIgnoreCase(ext);
            } else if ("Solo Audio".equals(type)) {
                match = "Audio".equals(res) && ("none".equalsIgnoreCase(vid) || vid.isEmpty());
            } else if ("Solo Video".equals(type)) {
                match = !"Audio".equals(res);
            }

            if (match) filtered.add(item);
        }

        // 2. Filter by Quality (yt-dlp naturally sorts worst to best)
        if (!filtered.isEmpty() && !"Todas".equals(quality) && !"Lista".equals(filtered.get(0).getResolution())) {
            if ("Mejor Calidad".equals(quality)) {
                FormatItem best = filtered.get(filtered.size() - 1);
                filtered.clear();
                filtered.add(best);
            } else if ("Menor Calidad".equals(quality)) {
                FormatItem worst = filtered.get(0);
                filtered.clear();
                filtered.add(worst);
            }
        }

        formatsTable.getItems().clear();
        formatsTable.getItems().addAll(filtered);
    }

    @FXML
    protected void onDownloadClick() {
        String url = urlField.getText().trim();
        if (url.isEmpty()) return;

        int added = 0;
        for (FormatItem item : formatsTable.getItems()) {
            if (item.isSelected() && ("Listo".equals(item.getStatus()) || "Fallido".equals(item.getStatus()))) {
                item.setStatus("En cola...");
                queueFormat(item);
                added++;
            }
        }
        
        if (added > 0) {
            if (checkPlaylist != null && checkPlaylist.isSelected()) {
                String suggestion = suggestSubfolderName();
                TextInputDialog dialog = new TextInputDialog(suggestion);
                dialog.setTitle("Organizar Descarga");
                dialog.setHeaderText("¿Guardar en una subcarpeta?");
                dialog.setContentText("Nombre de la carpeta (opcional):");
                
                Optional<String> result = dialog.showAndWait();
                currentSubfolder = result.orElse("").trim();
            } else {
                currentSubfolder = "";
            }
            
            formatsTable.refresh();
            processQueue();
        } else {
            appendLog("Debe hacer click en el Checkbox de al menos un elemento.");
        }
    }

    private String suggestSubfolderName() {
        if (allFormats == null || allFormats.isEmpty()) return "";
        
        Map<String, Integer> freq = new HashMap<>();
        for (FormatItem item : formatsTable.getItems()) {
            String title = item.getTitle();
            if (title == null || title.isEmpty()) continue;
            
            // Heurística básica: separar por guion (Artista - Canción)
            String[] parts = title.split("[-|,]");
            if (parts.length > 1) {
                String artist = parts[0].trim();
                if (artist.length() > 2) {
                    freq.put(artist, freq.getOrDefault(artist, 0) + 1);
                }
            }
            
            // También probamos por palabras clave (exceptuando comunes)
            String[] words = title.split("\\s+");
            for (String w : words) {
                String clean = w.replaceAll("[^a-zA-ZáéíóúÁÉÍÓÚñÑ]", "");
                if (clean.length() > 3) {
                    freq.put(clean, freq.getOrDefault(clean, 0) + 1);
                }
            }
        }
        
        return freq.entrySet().stream()
            .max(Map.Entry.comparingByValue())
            .map(Map.Entry::getKey)
            .orElse("");
    }

    private void queueFormat(FormatItem item) {
        if (!downloadQueue.contains(item)) {
            downloadQueue.offer(item);
        }
        // processQueue() will be called after the loop in onDownloadClick
    }
    
    private void processQueue() {
        while (activeDownloads.get() < MAX_CONCURRENT_DOWNLOADS && !downloadQueue.isEmpty()) {
            FormatItem next = downloadQueue.poll();
            if (next != null) {
                activeDownloads.incrementAndGet();
                startDownloadTask(next, currentSubfolder);
            }
        }
        
        if (activeDownloads.get() == 0 && downloadQueue.isEmpty()) {
            analyzeBtn.setDisable(false);
            downloadBtn.setDisable(false);
            statusLabel.setText("Todas las descargas han finalizado.");
        } else {
            analyzeBtn.setDisable(true);
            downloadBtn.setDisable(true);
            statusLabel.setText("Descargando... (" + activeDownloads.get() + " hilos activos)");
        }
    }

    private void startDownloadTask(FormatItem currentItem, String subfolder) {
        currentItem.setStatus("Descargando");
        Platform.runLater(() -> formatsTable.refresh());
        appendLog("Iniciando descarga: " + currentItem.getTitle());
        
        File rootDir = new File("Downloads");
        final File downloadDir = subfolder.isEmpty() ? rootDir : new File(rootDir, subfolder);
        
        if (!downloadDir.exists()) downloadDir.mkdirs();

        String url = urlField.getText().trim();
        Task<Void> downloadTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                boolean isPlaylistItem = "Lista".equals(currentItem.getResolution());
                String targetUrl = url;
                String downloadFormatId = currentItem.getId();
                
                String type = filterType != null ? filterType.getValue() : "Todos";
                boolean isMp3 = "Solo Audio".equals(type);

                if (isPlaylistItem) {
                    targetUrl = "https://www.youtube.com/watch?v=" + downloadFormatId;
                    String quality = filterQuality != null ? filterQuality.getValue() : "Todas";

                    if (isMp3) {
                        downloadFormatId = "Mejor Calidad".equals(quality) ? "bestaudio/best" : "worstaudio/worst";
                    } else if ("Solo Video".equals(type)) {
                        downloadFormatId = "Mejor Calidad".equals(quality) ? "bestvideo" : "worstvideo";
                    } else {
                        downloadFormatId = "Menor Calidad".equals(quality) ? "worst" : "best";
                    }
                    if ("Solo MP4".equals(type)) downloadFormatId += "[ext=mp4]";
                } else {
                    if (!"Audio".equals(currentItem.getResolution()) 
                            && "none".equalsIgnoreCase(currentItem.getAudioCodec())) {
                        downloadFormatId += "+bestaudio[ext=m4a]/bestaudio";
                    }
                }

                ytDlpService.download(
                    targetUrl, 
                    downloadFormatId, 
                    downloadDir.getAbsolutePath(),
                    false, // isPlaylist=false for yt-dlp download param because we parse 1 video at a time here
                    isMp3,
                    progress -> {
                        Platform.runLater(() -> {
                            currentItem.setProgress(progress);
                            progressBar.setProgress(progress);
                        });
                    },
                    status -> {
                        Platform.runLater(() -> {
                            statusLabel.setText(status);
                            appendLog(status);
                        });
                    }
                );
                return null;
            }

            @Override
            protected void succeeded() {
                activeDownloads.decrementAndGet();
                currentItem.setStatus("Completado");
                currentItem.setProgress(1.0);
                Platform.runLater(() -> formatsTable.refresh());
                appendLog("Completado: " + currentItem.getTitle());
                processQueue();
            }

            @Override
            protected void failed() {
                activeDownloads.decrementAndGet();
                currentItem.setStatus("Fallido");
                Platform.runLater(() -> formatsTable.refresh());
                statusLabel.setText("Error en descarga: " + getException().getMessage());
                appendLog("Fallo: " + getException().getMessage());
                processQueue();
            }
        };

        new Thread(downloadTask).start();
    }

    private void checkQueueFinished() {
        // Now handled inside processQueue() logic
    }

    @FXML
    private void onOpenFolderClick() {
        try {
            File file = new File("Downloads");
            if (!file.exists()) file.mkdir();
            Desktop.getDesktop().open(file);
        } catch (Exception e) {
            appendLog("No se pudo abrir la carpeta: " + e.getMessage());
        }
    }
}
