package com.example.efleamarket.repositories;

import com.example.efleamarket.models.Product;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Danh sách yêu thích: collection "favorites", id = uid_productId. */
public class FavoriteRepository {

    private static FavoriteRepository instance;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    private FavoriteRepository() {}

    public static synchronized FavoriteRepository getInstance() {
        if (instance == null) instance = new FavoriteRepository();
        return instance;
    }

    private DocumentReference ref(String uid, String productId) {
        return db.collection("favorites").document(uid + "_" + productId);
    }

    /** Tin này đã được lưu chưa? */
    public void isFavorite(String uid, String productId, ProductRepository.Callback<Boolean> cb) {
        ref(uid, productId).get()
                .addOnSuccessListener(doc -> cb.onSuccess(doc.exists()))
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }

    /** Lưu (true) hoặc bỏ lưu (false). Trả về trạng thái mới. */
    public void setFavorite(String uid, String productId, boolean favorite,
                            ProductRepository.Callback<Boolean> cb) {
        if (favorite) {
            Map<String, Object> data = new HashMap<>();
            data.put("userId", uid);
            data.put("productId", productId);
            data.put("createdAt", FieldValue.serverTimestamp());
            ref(uid, productId).set(data)
                    .addOnSuccessListener(v -> cb.onSuccess(true))
                    .addOnFailureListener(e -> cb.onError(e.getMessage()));
        } else {
            ref(uid, productId).delete()
                    .addOnSuccessListener(v -> cb.onSuccess(false))
                    .addOnFailureListener(e -> cb.onError(e.getMessage()));
        }
    }

    /** Các sản phẩm đã lưu, mới lưu trước. Bỏ qua tin đã bị xoá hoặc bị ẩn. */
    public void getFavoriteProducts(String uid, ProductRepository.Callback<List<Product>> cb) {
        db.collection("favorites").whereEqualTo("userId", uid).get()
                .addOnSuccessListener(snap -> {
                    List<QueryDocumentSnapshot> docs = new ArrayList<>();
                    for (QueryDocumentSnapshot d : snap) docs.add(d);
                    Collections.sort(docs, (a, b) -> {
                        Timestamp ta = a.getTimestamp("createdAt");
                        Timestamp tb = b.getTimestamp("createdAt");
                        if (ta == null && tb == null) return 0;
                        if (ta == null) return 1;
                        if (tb == null) return -1;
                        return tb.compareTo(ta);
                    });

                    List<String> ids = new ArrayList<>();
                    for (QueryDocumentSnapshot d : docs) {
                        String pid = d.getString("productId");
                        if (pid != null) ids.add(pid);
                    }
                    if (ids.isEmpty()) {
                        cb.onSuccess(new ArrayList<>());
                        return;
                    }

                    // Firestore giới hạn số phần tử trong whereIn -> chia nhóm 10
                    List<Task<QuerySnapshot>> tasks = new ArrayList<>();
                    for (int i = 0; i < ids.size(); i += 10) {
                        List<String> chunk = ids.subList(i, Math.min(i + 10, ids.size()));
                        tasks.add(db.collection("products")
                                .whereIn(FieldPath.documentId(), new ArrayList<>(chunk)).get());
                    }

                    Tasks.<QuerySnapshot>whenAllSuccess(tasks)
                            .addOnSuccessListener(results -> {
                                Map<String, Product> byId = new HashMap<>();
                                for (QuerySnapshot qs : results) {
                                    for (QueryDocumentSnapshot d : qs) {
                                        Product p = d.toObject(Product.class);
                                        p.setId(d.getId());
                                        byId.put(d.getId(), p);
                                    }
                                }
                                List<Product> out = new ArrayList<>();
                                for (String id : ids) {
                                    Product p = byId.get(id);
                                    if (p != null && !Product.STATUS_HIDDEN.equals(p.getStatus())) out.add(p);
                                }
                                cb.onSuccess(out);
                            })
                            .addOnFailureListener(e -> cb.onError(e.getMessage()));
                })
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }
}