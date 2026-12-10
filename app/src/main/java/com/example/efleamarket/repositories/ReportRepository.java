package com.example.efleamarket.repositories;

import com.example.efleamarket.models.Report;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ReportRepository {

    public interface Callback<T> {
        void onSuccess(T data);
        void onError(String message);
    }

    private static ReportRepository instance;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    private ReportRepository() {}

    public static synchronized ReportRepository getInstance() {
        if (instance == null) instance = new ReportRepository();
        return instance;
    }

    public void submitReport(String targetType, String targetId, String targetOwnerId,
                             String targetTitle, String reason, String note, Callback<Void> cb) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            cb.onError("Vui lòng đăng nhập để báo cáo");
            return;
        }
        String reporterName = user.getDisplayName();
        if (reporterName == null || reporterName.trim().isEmpty()) {
            reporterName = user.getEmail() != null ? user.getEmail() : "Người dùng";
        }
        Report report = new Report(
                user.getUid(),
                reporterName,
                targetType,
                targetId,
                targetOwnerId,
                targetTitle,
                reason,
                note
        );
        db.collection("reports").add(report)
                .addOnSuccessListener(ref -> {
                    if (targetOwnerId != null && !targetOwnerId.isEmpty() && !targetOwnerId.equals(user.getUid())) {
                        String title = Report.TARGET_USER.equals(targetType)
                                ? "Tài khoản nhận được báo cáo"
                                : "Sản phẩm của bạn bị báo cáo";
                        String body = (Report.TARGET_USER.equals(targetType)
                                ? "Tài khoản của bạn vừa bị báo cáo"
                                : "Tin \"" + targetTitle + "\" vừa bị báo cáo")
                                + " với lý do: " + reason;

                        java.util.Map<String, Object> n = new java.util.HashMap<>();
                        n.put("type", "report");
                        n.put("title", title);
                        n.put("body", body);
                        n.put("chatId", "");
                        n.put("fromUid", user.getUid());
                        n.put("read", false);
                        n.put("createdAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
                        n.put("productId", Report.TARGET_PRODUCT.equals(targetType) ? targetId : "");
                        db.collection("users").document(targetOwnerId)
                                .collection("notifications").add(n);
                    }
                    cb.onSuccess(null);
                })
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }

    public void getReports(String statusFilter, Callback<List<Report>> cb) {
        db.collection("reports").get()
                .addOnSuccessListener(snapshots -> {
                    List<Report> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : snapshots) {
                        Report r = doc.toObject(Report.class);
                        r.setId(doc.getId());
                        String st = r.getStatus() != null ? r.getStatus() : Report.STATUS_PENDING;
                        if (statusFilter == null || statusFilter.isEmpty() || statusFilter.equals(st)) {
                            list.add(r);
                        }
                    }
                    Collections.sort(list, (a, b) -> {
                        if (a.getCreatedAt() == null && b.getCreatedAt() == null) return 0;
                        if (a.getCreatedAt() == null) return 1;
                        if (b.getCreatedAt() == null) return -1;
                        return b.getCreatedAt().compareTo(a.getCreatedAt());
                    });
                    cb.onSuccess(list);
                })
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }

    public void updateReportStatus(String reportId, String newStatus, Callback<Void> cb) {
        db.collection("reports").document(reportId)
                .update("status", newStatus)
                .addOnSuccessListener(v -> cb.onSuccess(null))
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }
}