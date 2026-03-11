package com.youtubedownloader.service;

import com.youtubedownloader.model.FormatItem;
import javafx.application.Platform;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class YtDlpService {

    private final String YT_DLP_URL = "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe";
    private final String FFMPEG_URL = "https://github.com/BtbN/FFmpeg-Builds/releases/download/latest/ffmpeg-master-latest-win64-gpl.zip"; // Optional for future
    private final String YT_DLP_EXE = "yt-dlp.exe";
    private final String FFMPEG_EXE = "ffmpeg.exe";

    public YtDlpService() {
    }

    /**
     * Checks if yt-dlp.exe exists in the current directory.
     * If not, it downloads it.
     */
    public void ensureYtDlpExists(Consumer<Double> progressCallback, Consumer<String> statusCallback) throws IOException {
        File ytDlpFile = new File(YT_DLP_EXE);
        if (ytDlpFile.exists() && ytDlpFile.length() > 0) {
            Platform.runLater(() -> statusCallback.accept("yt-dlp.exe found."));
            return;
        }

        Platform.runLater(() -> statusCallback.accept("Downloading yt-dlp.exe..."));
        
        try (InputStream in = URI.create(YT_DLP_URL).toURL().openStream()) {
             Files.copy(in, Paths.get(YT_DLP_EXE), StandardCopyOption.REPLACE_EXISTING);
             Platform.runLater(() -> statusCallback.accept("yt-dlp.exe downloaded."));
        } catch (IOException e) {
             Platform.runLater(() -> statusCallback.accept("Failed to download yt-dlp.exe: " + e.getMessage()));
             throw e;
        }
    }

    /**
     * Checks if ffmpeg.exe exists locally.
     */
    public boolean hasFfmpeg() {
         return new File(FFMPEG_EXE).exists();
    }

    /**
     * Downloads and extracts ffmpeg.exe from the GitHub release zip.
     */
    public void ensureFfmpegExists(Consumer<Double> progressCallback, Consumer<String> statusCallback) throws IOException {
        if (hasFfmpeg()) {
            Platform.runLater(() -> statusCallback.accept("ffmpeg.exe found."));
            return;
        }

        Platform.runLater(() -> statusCallback.accept("Downloading FFmpeg (this may take a while)..."));
        
        File zipFile = new File("ffmpeg.zip");
        try (InputStream in = URI.create(FFMPEG_URL).toURL().openStream()) {
            Files.copy(in, zipFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            Platform.runLater(() -> statusCallback.accept("Extracting FFmpeg..."));
            extractFfmpegFromZip(zipFile);
            Platform.runLater(() -> statusCallback.accept("FFmpeg extracted successfully."));
        } catch (IOException e) {
            Platform.runLater(() -> statusCallback.accept("Failed to download/extract FFmpeg: " + e.getMessage()));
            throw e;
        } finally {
            if (zipFile.exists()) zipFile.delete();
        }
    }

    private void extractFfmpegFromZip(File zipFile) throws IOException {
        try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(zipFile.toPath()))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.getName().endsWith("ffmpeg.exe")) {
                    Files.copy(zis, Paths.get(FFMPEG_EXE), StandardCopyOption.REPLACE_EXISTING);
                    zis.closeEntry();
                    return;
                }
                zis.closeEntry();
            }
        }
        throw new IOException("ffmpeg.exe not found in the zip archive.");
    }

    private boolean isCommandAvailable(String command) {
        try {
            ProcessBuilder pb = new ProcessBuilder("cmd", "/c", command);
            pb.environment().put("PYTHONUTF8", "1");
            Process process = pb.start();
            process.waitFor();
            return process.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Analyzes the URL and returns a list of available formats.
     */
    public List<FormatItem> getFormats(String url, boolean isPlaylist, Consumer<String> logCallback, Consumer<String> statusCallback) throws IOException, InterruptedException {
        if (isPlaylist) {
            List<FormatItem> items = getPlaylistItems(url, logCallback, statusCallback);
            // Si solo encuentra 1 video en modo lista, probablemente es un link de video suelto.
            // Cambiamos inteligentemente a modo detalle (Single Video) para mostrar tamaños y calidaddes.
            if (items.size() == 1) {
                Platform.runLater(() -> logCallback.accept("Detectado video único, cambiando a modo detalles para mostrar tamaños..."));
                return getSingleVideoFormats(url, logCallback, statusCallback);
            }
            return items;
        }
        return getSingleVideoFormats(url, logCallback, statusCallback);
    }

    private List<FormatItem> getSingleVideoFormats(String url, Consumer<String> logCallback, Consumer<String> statusCallback) throws IOException, InterruptedException {
        List<FormatItem> formats = new ArrayList<>();
        
        String videoTitle = "Unknown Video";
        List<String> titleArgs = new ArrayList<>();
        titleArgs.add(getExecutablePath());
        titleArgs.add("--no-playlist");
        titleArgs.add("-e");
        titleArgs.add(url);
        
        ProcessBuilder titleBuilder = new ProcessBuilder(titleArgs);
        titleBuilder.environment().put("PYTHONUTF8", "1");
        Process titleProcess = titleBuilder.start();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(titleProcess.getInputStream(), StandardCharsets.UTF_8))) {
            String line = reader.readLine();
            if (line != null && !line.trim().isEmpty()) {
                videoTitle = line.trim();
            }
        }
        titleProcess.waitFor();
        
        final String finalTitle = sanitizeTitle(videoTitle);
        Platform.runLater(() -> logCallback.accept("Video Title: " + finalTitle));
        
        List<String> commandArgs = new ArrayList<>();
        commandArgs.add(getExecutablePath());
        commandArgs.add("--no-playlist");
        commandArgs.add("-F");
        commandArgs.add(url);

        ProcessBuilder builder = new ProcessBuilder(commandArgs);
        builder.environment().put("PYTHONUTF8", "1");
        builder.redirectErrorStream(true);
        Process process = builder.start();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            boolean startParsing = false;
            
            while ((line = reader.readLine()) != null) {
                final String logLine = line;
                Platform.runLater(() -> logCallback.accept(logLine));
                if (line.startsWith("---")) {
                    startParsing = true;
                    continue;
                }
                
                if (startParsing && !line.trim().isEmpty()) {
                    FormatItem item = parseFormatLine(line, finalTitle);
                    if (item != null) {
                        formats.add(item);
                    }
                }
            }
        }

        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new IOException("yt-dlp process exited with code " + exitCode);
        }

        return formats;
    }

    private List<FormatItem> getPlaylistItems(String url, Consumer<String> logCallback, Consumer<String> statusCallback) throws IOException, InterruptedException {
        List<FormatItem> items = new ArrayList<>();
        ProcessBuilder builder = new ProcessBuilder(
            getExecutablePath(),
            "--flat-playlist",
            "--print", "%(id)s|%(title)s",
            url
        );
        builder.environment().put("PYTHONUTF8", "1");
        Process process = builder.start();
        
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            int order = 1;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split("\\|");
                if (parts.length >= 2) {
                    String id = parts[0];
                    String title = sanitizeTitle(parts[1]);
                    items.add(new FormatItem(id, title, "Lista", "Auto", "-", "-", "-", "Orden #" + order));
                    final int curr = order;
                    Platform.runLater(() -> statusCallback.accept("Encontrado: " + curr + " videos en la lista"));
                    order++;
                }
                final String finalLine = line;
                Platform.runLater(() -> logCallback.accept(finalLine));
            }
        }
        
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new IOException("yt-dlp process exited with code " + exitCode);
        }
        
        return items;
    }

    /**
     * Downloads the specified format. 
     */
    public void download(String url, String formatId, String outputDir, boolean isPlaylist, boolean isMp3, Consumer<Double> progressCallback, Consumer<String> statusCallback) throws IOException, InterruptedException {
        // Build the command
        List<String> command = new ArrayList<>();
        command.add(getExecutablePath());
        if (!isPlaylist) command.add("--no-playlist");
        
        if (isMp3) {
            command.add("-x");
            command.add("--audio-format");
            command.add("mp3");
            command.add("--audio-quality");
            command.add("0"); // Best quality
        }
        
        command.add("-f");
        command.add(formatId);
        
        String outputTemplate = outputDir + File.separator + "%(title)s.%(ext)s";
        command.add("-o");
        command.add(outputTemplate);
        
        if (new File(FFMPEG_EXE).exists()) {
             command.add("--ffmpeg-location");
             command.add(new File(FFMPEG_EXE).getAbsolutePath());
        }

        command.add(url);

        ProcessBuilder builder = new ProcessBuilder(command);
        builder.environment().put("PYTHONUTF8", "1");
        builder.redirectErrorStream(true);
        Process process = builder.start();

        Pattern progressPattern = Pattern.compile("\\[download\\]\\s+(\\d+\\.\\d+)%");

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("[download]")) {
                    Matcher matcher = progressPattern.matcher(line);
                    if (matcher.find()) {
                        try {
                            double percent = Double.parseDouble(matcher.group(1));
                            Platform.runLater(() -> progressCallback.accept(percent / 100.0));
                        } catch (NumberFormatException ignored) {}
                    }
                    String msg = line.replaceAll("\\[download\\]\\s+", "").trim();
                    Platform.runLater(() -> statusCallback.accept(msg));
                } else if (line.startsWith("[Merger]")) {
                     Platform.runLater(() -> statusCallback.accept("Merging video and audio..."));
                }
            }
        }

        int exitCode = process.waitFor();
        if (exitCode == 0) {
            Platform.runLater(() -> statusCallback.accept("Download complete!"));
            Platform.runLater(() -> progressCallback.accept(1.0));
        } else {
             Platform.runLater(() -> statusCallback.accept("Download failed with exit code " + exitCode));
             throw new IOException("Download failed");
        }
    }
    
    private String getExecutablePath() {
        File localExe = new File(YT_DLP_EXE);
        return localExe.exists() ? localExe.getAbsolutePath() : "yt-dlp";
    }

    /**
     * Parses a line from `yt-dlp -F` output into a FormatItem.
     * Note: yt-dlp output format can be complex because columns vary by type (video only, audio only, combined).
     * 
     * Typical new yt-dlp format line:
     * 249 webm  audio only      2 │    1.30MiB   46k https │ audio only          opus        46k 48k [en] low, webm_dash
     * 160 mp4   256x144    15   0 │    1.57MiB   56k https │ avc1.4d400c   56k video only          144p, mp4_dash
     * 18  mp4   640x360    30   2 │   15.93MiB  567k https │ avc1.42001E  567k mp4a.40.2         360p
     */
    private FormatItem parseFormatLine(String line, String title) {
        
        try {
            String id = line.split("\\s+")[0];
            
            String ext = "-";
            String res = "-";
            String size = "-";
            String vCodec = "-";
            String aCodec = "-";
            String moreInfo = "";
            
            Matcher extMatcher = Pattern.compile("^\\w+\\s+(\\w+)").matcher(line);
            if (extMatcher.find()) ext = extMatcher.group(1);

            if (line.contains("audio only")) {
                res = "Audio";
                vCodec = "none";
            } else {
                Matcher resMatcher = Pattern.compile("(\\d+x(\\d+))").matcher(line);
                if (resMatcher.find()) {
                    res = resMatcher.group(1);
                    int height = Integer.parseInt(resMatcher.group(2));
                    if (height < 340) {
                        return null;
                    }
                }
            }

            Matcher sizeMatcher = Pattern.compile("~?\\s*(\\d+(\\.\\d+)?(KiB|MiB|GiB))").matcher(line);
            if (sizeMatcher.find()) size = sizeMatcher.group(1);
            
            int pipeIdx = line.indexOf('│');
            if (pipeIdx == -1) pipeIdx = line.indexOf('|');
            
            if (pipeIdx != -1) {
                String codecsPart = line.substring(pipeIdx + 1).trim();
                String[] parts = codecsPart.split("\\s+");
                if (parts.length >= 2) {
                     if (res.equals("Audio")) {
                         aCodec = parts[0];
                     } else if (codecsPart.contains("video only")) {
                         vCodec = parts[0];
                         aCodec = "none";
                     } else {
                         vCodec = parts[0];
                         for(int i=1; i<parts.length; i++) {
                             if(parts[i].contains("mp4a") || parts[i].contains("opus") || parts[i].contains("aac")) {
                                 aCodec = parts[i];
                                 break;
                             }
                         }
                     }
                }
                
                moreInfo = codecsPart;
            }

            if (res.equals("Audio")) {
                 if (ext.equals("m4a") || ext.equals("webm")) {
                     moreInfo = "(Audio) " + moreInfo;
                 }
            }

            return new FormatItem(id, title, res, ext, size, vCodec, aCodec, moreInfo);

        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Updates yt-dlp.exe using its built-in update command.
     */
    public void updateYtDlp(Consumer<String> statusCallback) throws IOException, InterruptedException {
        Platform.runLater(() -> statusCallback.accept("Checking for yt-dlp updates..."));
        ProcessBuilder pb = new ProcessBuilder(getExecutablePath(), "-U");
        pb.environment().put("PYTHONUTF8", "1");
        pb.redirectErrorStream(true);
        Process process = pb.start();
        
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                final String finalLine = line;
                Platform.runLater(() -> statusCallback.accept(finalLine));
            }
        }
        process.waitFor();
    }

    /**
     * Removes accents and special characters from a string.
     */
    private String sanitizeTitle(String title) {
        if (title == null) return null;
        // Normalize to decompose accents (e.g., 'ó' -> 'o' + accent)
        String normalized = Normalizer.normalize(title, Normalizer.Form.NFD);
        // Remove non-ASCII characters (accents/diacritics)
        String sanitized = normalized.replaceAll("[^\\p{ASCII}]", "");
        // Optional: Remove characters that might be problematic for filenames
        sanitized = sanitized.replaceAll("[\\\\/:*?\"<>|]", "_");
        return sanitized.trim();
    }
}
