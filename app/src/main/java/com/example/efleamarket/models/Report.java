package com.example.efleamarket.models;

import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.ServerTimestamp;

import java.util.Date;

public class Report {

    public static final String TARGET_PRODUCT = "product";
    public static final String TARGET_USER = "user";

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_RESOLVED = "resolved";
    public static final String STATUS_DISMISSED = "dismissed";

    @DocumentId
    private String id;
    private String reporterId;
    private String reporterName;
    private String targetType;
    private String targetId;
    private String targetOwnerId;
    private String targetTitle;
    private String reason;
    private String note;
    private String status;

    @ServerTimestamp
    private Date createdAt;

    public Report() {}

    public Report(String reporterId, String reporterName, String targetType,
                  String targetId, String targetOwnerId, String targetTitle,
                  String reason, String note) {
        this.reporterId = reporterId;
        this.reporterName = reporterName;
        this.targetType = targetType;
        this.targetId = targetId;
        this.targetOwnerId = targetOwnerId;
        this.targetTitle = targetTitle;
        this.reason = reason;
        this.note = note;
        this.status = STATUS_PENDING;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getReporterId() { return reporterId; }
    public void setReporterId(String reporterId) { this.reporterId = reporterId; }

    public String getReporterName() { return reporterName; }
    public void setReporterName(String reporterName) { this.reporterName = reporterName; }

    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }

    public String getTargetId() { return targetId; }
    public void setTargetId(String targetId) { this.targetId = targetId; }

    public String getTargetOwnerId() { return targetOwnerId; }
    public void setTargetOwnerId(String targetOwnerId) { this.targetOwnerId = targetOwnerId; }

    public String getTargetTitle() { return targetTitle; }
    public void setTargetTitle(String targetTitle) { this.targetTitle = targetTitle; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
}