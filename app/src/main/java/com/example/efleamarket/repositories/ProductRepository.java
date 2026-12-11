package com.example.efleamarket.repositories;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;

import com.example.efleamarket.models.Category;
import com.example.efleamarket.models.Product;
import com.example.efleamarket.models.Seller;
import com.example.efleamarket.utils.CloudinaryHelper;
import com.example.efleamarket.utils.ImageCompressor;
import com.example.efleamarket.utils.ModerationClient;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Nơi DUY NHẤT trong phần sản phẩm được gọi Firestore / Cloudinary.
 * Activity/ViewModel không import FirebaseFirestore.
 */
public class ProductRepository {

    public interface Callback<T> {
        void onSuccess(T data);
        void onError(String message);
    }

    /** Callback có thêm báo tiến độ (dùng khi đăng / sửa tin). */
    public interface ProgressCallback<T> extends Callback<T> {
        void onProgress(String message);
    }

    private interface UrlsCallback {
        void onReady(List<String> urls);
        void onError(String message);
    }

    private static ProductRepository instance;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    // Đa luồng: 2 luồng nền để xử lý ảnh, Handler để quay về luồng chính
    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private ProductRepository() {}

    public static synchronized ProductRepository getInstance() {
        if (instance == null) instance = new ProductRepository();
        return instance;
    }

    // ===================== ĐỌC =====================

    /** Danh mục, sắp theo sortOrder. */
    public void getCategories(Callback<List<Category>> cb) {
        db.collection("categories")
                .orderBy("sortOrder")
                .get()
                .addOnSuccessListener(snapshots -> {
                    List<Category> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : snapshots) {
                        Category c = doc.toObject(Category.class);
                        c.setId(doc.getId());
                        list.add(c);
                    }
                    cb.onSuccess(list);
                })
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }

    /** Sản phẩm đang bán, lọc theo danh mục nếu categoryId khác null. */
    public void getSellingProducts(@Nullable String categoryId, Callback<List<Product>> cb) {
        Query query = db.collection("products")
                .whereEqualTo("status", Product.STATUS_SELLING);
        if (categoryId != null && !categoryId.isEmpty()) {
            query = query.whereEqualTo("categoryId", categoryId);
        }
        query.get()
                .addOnSuccessListener(snapshots -> {
                    List<Product> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : snapshots) {
                        Product p = doc.toObject(Product.class);
                        p.setId(doc.getId());
                        list.add(p);
                    }
                    cb.onSuccess(list);
                })
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }

    /** Một sản phẩm theo id. */
    public void getProductById(String productId, Callback<Product> cb) {
        db.collection("products").document(productId).get()
                .addOnSuccessListener(doc -> {
                    Product p = doc.exists() ? doc.toObject(Product.class) : null;
                    if (p == null) {
                        cb.onError("Sản phẩm không còn tồn tại");
                        return;
                    }
                    p.setId(doc.getId());
                    cb.onSuccess(p);
                })
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }

    /** Tất cả tin của một người bán (mọi trạng thái), mới nhất trước. */
    public void getProductsBySeller(String sellerId, Callback<List<Product>> cb) {
        db.collection("products")
                .whereEqualTo("sellerId", sellerId)
                .get()
                .addOnSuccessListener(snapshots -> {
                    List<Product> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : snapshots) {
                        Product p = doc.toObject(Product.class);
                        p.setId(doc.getId());
                        list.add(p);
                    }
                    // Sắp xếp ở phía app để khỏi phải tạo index trên Firestore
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

    /** Thông tin người bán - CHỈ ĐỌC collection users của B. Không có thì trả null. */
    public void getSeller(String uid, Callback<Seller> cb) {
        db.collection("users").document(uid).get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        cb.onSuccess(null);
                        return;
                    }
                    Number sum = (Number) doc.get("ratingSum");
                    Number avg = (Number) doc.get("ratingAvg");
                    Number count = (Number) doc.get("ratingCount");
                    int total = count != null ? count.intValue() : 0;
                    double avgVal = (total > 0 && sum != null && sum.doubleValue() > 0)
                            ? sum.doubleValue() / total
                            : (avg != null ? avg.doubleValue() : 0);
                    cb.onSuccess(new Seller(
                            uid,
                            doc.getString("fullName"),
                            doc.getString("avatarUrl"),
                            avgVal,
                            total));
                })
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }

    // ===================== GHI =====================

    /** Đăng tin mới. Trả về id sản phẩm vừa tạo. */
    public void createProduct(Context context, List<Uri> images, Product product,
                              ProgressCallback<String> cb) {
        resolveImageUrls(context.getApplicationContext(), images, cb, new UrlsCallback() {
            @Override
            public void onReady(List<String> urls) {
                product.setImages(urls);
                cb.onProgress("Đang lưu tin đăng...");
                db.collection("products").add(product)
                        .addOnSuccessListener(ref -> {
                            notifyPendingReview(product, ref.getId());
                            ModerationClient.moderate(ref.getId());
                            cb.onSuccess(ref.getId());
                        })
                        .addOnFailureListener(e -> cb.onError(e.getMessage()));
            }

            @Override
            public void onError(String message) {
                cb.onError(message);
            }
        });
    }

    private void notifyPendingReview(Product product, String productId) {
        String uid = product.getSellerId();
        if (uid == null || uid.isEmpty()) return;
        Map<String, Object> n = new HashMap<>();
        n.put("type", "product_pending");
        n.put("title", "Tin đăng đang chờ duyệt");
        n.put("body", "Sản phẩm \"" + product.getTitle()
                + "\" đã được gửi và đang chờ Admin duyệt. Bạn sẽ nhận được thông báo khi tin được đăng.");
        n.put("chatId", "");
        n.put("productId", productId);
        n.put("fromUid", uid);
        n.put("read", false);
        n.put("createdAt", FieldValue.serverTimestamp());
        db.collection("users").document(uid).collection("notifications").add(n);
    }

    /** Sửa tin: chỉ cập nhật các trường trong fields + danh sách ảnh. Trả về productId. */
    public void updateProduct(Context context, String productId, List<Uri> images,
                              Map<String, Object> fields, ProgressCallback<String> cb) {
        resolveImageUrls(context.getApplicationContext(), images, cb, new UrlsCallback() {
            @Override
            public void onReady(List<String> urls) {
                Map<String, Object> data = new HashMap<>(fields);
                data.put("images", urls);
                cb.onProgress("Đang lưu thay đổi...");
                db.collection("products").document(productId)
                        .update(data)
                        .addOnSuccessListener(v -> {
                            ModerationClient.recheck(productId);
                            cb.onSuccess(productId);
                        })
                        .addOnFailureListener(e -> cb.onError(e.getMessage()));
            }

            @Override
            public void onError(String message) {
                cb.onError(message);
            }
        });
    }

    /** Đổi trạng thái tin (selling / sold ...). */
    public void updateStatus(String productId, String status, Callback<Void> cb) {
        db.collection("products").document(productId)
                .update("status", status)
                .addOnSuccessListener(v -> cb.onSuccess(null))
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }

    /** Xoá tin. Ảnh trên Cloudinary vẫn còn (xoá ảnh cần webservice). */
    public void deleteProduct(String productId, Callback<Void> cb) {
        db.collection("products").document(productId)
                .delete()
                .addOnSuccessListener(v -> cb.onSuccess(null))
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }

    // ===================== XỬ LÝ ẢNH =====================

    /**
     * Ảnh đã có link (http/https) thì giữ nguyên; ảnh mới chọn từ máy thì
     * nén ở LUỒNG NỀN rồi tải lên Cloudinary. Kết quả giữ đúng thứ tự ban đầu.
     */
    private void resolveImageUrls(Context app, List<Uri> images,
                                  ProgressCallback<?> progress, UrlsCallback done) {
        List<Uri> source = new ArrayList<>(images);
        List<Integer> localIndexes = new ArrayList<>();
        List<Uri> localUris = new ArrayList<>();
        for (int i = 0; i < source.size(); i++) {
            if (!isRemote(source.get(i))) {
                localIndexes.add(i);
                localUris.add(source.get(i));
            }
        }

        // Không có ảnh mới -> dùng luôn các link cũ
        if (localUris.isEmpty()) {
            done.onReady(toStrings(source));
            return;
        }

        progress.onProgress("Đang xử lý ảnh...");

        // BƯỚC 1 - LUỒNG NỀN: nén ảnh để không làm đơ giao diện
        executor.execute(() -> {
            List<Uri> compressed = new ArrayList<>();
            try {
                for (Uri uri : localUris) {
                    compressed.add(ImageCompressor.compress(app, uri));
                }
                // Xong thì quay về LUỒNG CHÍNH để tải lên
                mainHandler.post(() -> upload(app, source, localIndexes, compressed, progress, done));
            } catch (Exception e) {
                deleteTempFiles(compressed);
                mainHandler.post(() -> done.onError("Không xử lý được ảnh: " + e.getMessage()));
            }
        });
    }

    private void upload(Context app, List<Uri> source, List<Integer> localIndexes,
                        List<Uri> compressed, ProgressCallback<?> progress, UrlsCallback done) {
        progress.onProgress("Đang tải ảnh 0/" + compressed.size() + "...");

        // BƯỚC 2: tải ảnh lên Cloudinary (SDK tự chạy nền)
        CloudinaryHelper.uploadImages(app, compressed, new CloudinaryHelper.MultiUploadListener() {
            @Override
            public void onProgress(int doneCount, int total) {
                progress.onProgress("Đang tải ảnh " + doneCount + "/" + total + "...");
            }

            @Override
            public void onSuccess(List<String> urls) {
                deleteTempFiles(compressed);
                List<String> result = toStrings(source);
                for (int k = 0; k < localIndexes.size(); k++) {
                    result.set(localIndexes.get(k), urls.get(k));
                }
                done.onReady(result);
            }

            @Override
            public void onError(String message) {
                deleteTempFiles(compressed);
                done.onError(message);
            }
        });
    }

    private static boolean isRemote(Uri uri) {
        String scheme = uri.getScheme();
        return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
    }

    private static List<String> toStrings(List<Uri> uris) {
        List<String> list = new ArrayList<>();
        for (Uri u : uris) list.add(u.toString());
        return list;
    }

    private static void deleteTempFiles(List<Uri> files) {
        for (Uri uri : files) {
            if (uri != null && uri.getPath() != null) {
                //noinspection ResultOfMethodCallIgnored
                new File(uri.getPath()).delete();
            }
        }
    }
}