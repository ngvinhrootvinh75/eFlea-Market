package com.example.efleamarket.repositories;

import com.example.efleamarket.models.AdminUser;
import com.example.efleamarket.models.Product;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AdminRepository {

    public interface Callback<T> {
        void onSuccess(T data);
        void onError(String message);
    }

    private static AdminRepository instance;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    private AdminRepository() {}

    public static synchronized AdminRepository getInstance() {
        if (instance == null) instance = new AdminRepository();
        return instance;
    }

    public void getAllUsers(Callback<List<AdminUser>> cb) {
        db.collection("users").get()
                .addOnSuccessListener(snapshots -> {
                    List<AdminUser> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : snapshots) {
                        AdminUser u = doc.toObject(AdminUser.class);
                        u.setUid(doc.getId());
                        if (u.getStatus() == null || u.getStatus().isEmpty()) {
                            u.setStatus(AdminUser.STATUS_ACTIVE);
                        }
                        if (u.getRole() == null || u.getRole().isEmpty()) {
                            u.setRole(AdminUser.ROLE_USER);
                        }
                        list.add(u);
                    }
                    Collections.sort(list, (a, b) -> {
                        String na = a.getFullName() != null ? a.getFullName() : "";
                        String nb = b.getFullName() != null ? b.getFullName() : "";
                        return na.compareToIgnoreCase(nb);
                    });
                    cb.onSuccess(list);
                })
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }

    public void updateUserLockStatus(String uid, boolean lock, String reason, Callback<Void> cb) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", lock ? AdminUser.STATUS_LOCKED : AdminUser.STATUS_ACTIVE);
        updates.put("lockReason", lock && reason != null ? reason.trim() : "");
        db.collection("users").document(uid).update(updates)
                .addOnSuccessListener(v -> cb.onSuccess(null))
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }

    public void getProductsByStatus(String statusFilter, Callback<List<Product>> cb) {
        db.collection("products").get()
                .addOnSuccessListener(snapshots -> {
                    List<Product> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : snapshots) {
                        Product p = doc.toObject(Product.class);
                        p.setId(doc.getId());
                        p.setAiReason(doc.getString("aiReason"));
                        String st = p.getStatus() != null ? p.getStatus() : Product.STATUS_SELLING;
                        if (statusFilter == null || statusFilter.isEmpty() || statusFilter.equals(st)) {
                            list.add(p);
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

    public void updateProductStatus(String productId, String newStatus, Callback<Void> cb) {
        db.collection("products").document(productId)
                .update("status", newStatus)
                .addOnSuccessListener(v -> cb.onSuccess(null))
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }
}