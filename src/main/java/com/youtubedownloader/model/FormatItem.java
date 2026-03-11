package com.youtubedownloader.model;

import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;

public class FormatItem {
    private final StringProperty id;
    private final StringProperty title;
    private final StringProperty resolution;
    private final StringProperty extension;
    private final StringProperty size;
    private final StringProperty videoCodec;
    private final StringProperty audioCodec;
    private final StringProperty note;
    
    // New UI state properties
    private final BooleanProperty selected;
    private final DoubleProperty progress;
    private final StringProperty status;

    public FormatItem(String id, String title, String resolution, String extension, String size, String videoCodec, String audioCodec, String note) {
        this.id = new SimpleStringProperty(id);
        this.title = new SimpleStringProperty(title);
        this.resolution = new SimpleStringProperty(resolution);
        this.extension = new SimpleStringProperty(extension);
        this.size = new SimpleStringProperty(size);
        this.videoCodec = new SimpleStringProperty(videoCodec);
        this.audioCodec = new SimpleStringProperty(audioCodec);
        this.note = new SimpleStringProperty(note);
        this.selected = new SimpleBooleanProperty(false);
        this.progress = new SimpleDoubleProperty(0.0);
        this.status = new SimpleStringProperty("Listo");
    }

    public StringProperty idProperty() { return id; }
    public StringProperty titleProperty() { return title; }
    public StringProperty resolutionProperty() { return resolution; }
    public StringProperty extensionProperty() { return extension; }
    public StringProperty sizeProperty() { return size; }
    public StringProperty videoCodecProperty() { return videoCodec; }
    public StringProperty audioCodecProperty() { return audioCodec; }
    public StringProperty noteProperty() { return note; }
    
    public BooleanProperty selectedProperty() { return selected; }
    public boolean isSelected() { return selected.get(); }
    public void setSelected(boolean selected) { this.selected.set(selected); }
    
    public DoubleProperty progressProperty() { return progress; }
    public double getProgress() { return progress.get(); }
    public void setProgress(double progress) { this.progress.set(progress); }

    public StringProperty statusProperty() { return status; }
    public String getStatus() { return status.get(); }
    public void setStatus(String status) { this.status.set(status); }

    public String getId() { return id.get(); }
    public String getTitle() { return title.get(); }
    public String getResolution() { return resolution.get(); }
    public String getExtension() { return extension.get(); }
    public void setExtension(String extension) { this.extension.set(extension); }
    public String getSize() { return size.get(); }
    public String getVideoCodec() { return videoCodec.get(); }
    public String getAudioCodec() { return audioCodec.get(); }
    public String getNote() { return note.get(); }
    
    @Override
    public String toString() {
        return "Format: " + getId() + " | " + getTitle() + " | " + getResolution() + " | " + getExtension() + " | " + getSize();
    }
}
