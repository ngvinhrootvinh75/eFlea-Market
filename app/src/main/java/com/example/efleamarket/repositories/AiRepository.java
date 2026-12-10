package com.example.efleamarket.repositories;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import com.example.efleamarket.network.ApiClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Gọi các chức năng AI trên server. */
public class AiRepository {

    private static final int MAX_AI_IMAGES = 3;
    private static final int AI_IMAGE_SIZE = 1024;
    private static final int AI_JPEG_QUALITY = 80;

    private static AiRepository instance;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public static synchronized AiRepository getInstance() {
        if (instance == null) instance = new AiRepository();
        return instance;
    }

    public static class ListingSuggestion {
        public String title;
        public String categoryId;
        public String categoryName;
        public String condition;
        public String description;
    }
    /** Kết quả AI định giá. */
    public static class PriceSuggestion {
        public long priceMin;
        public long priceMax;
        public String note;
        public int sourceCount;
        public boolean estimated;
    }

    /** Kết quả tìm kiếm thông minh: bộ lọc + từ khoá. */
    public static class SearchHint {
        public String label;
        public String categoryId;
        public Long minPrice;
        public Long maxPrice;
        public final List<String> conditions = new ArrayList<>();
        public final List<String> keywords = new ArrayList<>();
    }
    public void suggestListing(Context context, List<Uri> images,
                               ProductRepository.Callback<ListingSuggestion> cb) {
        Context app = context.getApplicationContext();

        executor.execute(() -> {
            try {
                JSONArray imgs = new JSONArray();
                for (Uri u : images) {
                    String scheme = u.getScheme();
                    if ("http".equals(scheme) || "https".equals(scheme)) continue;
                    imgs.put(encodeImage(app, u));
                    if (imgs.length() >= MAX_AI_IMAGES) break;
                }
                if (imgs.length() == 0) {
                    main.post(() -> cb.onError("Hãy chọn ảnh mới để AI phân tích"));
                    return;
                }

                JSONObject body = new JSONObject();
                body.put("images", imgs);

                main.post(() -> ApiClient.getInstance().postJson("/api/ai-listing", body, true,
                        new ApiClient.JsonCallback() {
                            @Override
                            public void onSuccess(JSONObject data) {
                                ListingSuggestion s = new ListingSuggestion();
                                s.title = data.optString("title", "");
                                s.categoryId = data.isNull("categoryId") ? null : data.optString("categoryId");
                                s.condition = data.isNull("condition") ? null : data.optString("condition");
                                s.description = data.optString("description", "");
                                cb.onSuccess(s);
                            }

                            @Override
                            public void onError(String message) {
                                cb.onError(message);
                            }
                        }));
            } catch (Exception e) {
                main.post(() -> cb.onError("Không đọc được ảnh"));
            }
        });
    }
    /** Định giá theo tên + tình trạng (server tra Google). */
    public void suggestPrice(String title, String condition,
                             ProductRepository.Callback<PriceSuggestion> cb) {
        try {
            JSONObject body = new JSONObject();
            body.put("title", title);
            body.put("condition", condition == null ? "" : condition);

            ApiClient.getInstance().postJson("/api/ai-price", body, true, new ApiClient.JsonCallback() {
                @Override
                public void onSuccess(JSONObject data) {
                    PriceSuggestion p = new PriceSuggestion();
                    p.priceMin = data.optLong("priceMin", 0);
                    p.priceMax = data.optLong("priceMax", 0);
                    p.note = data.optString("note", "");
                    p.estimated = data.optBoolean("estimated", false);
                    JSONArray src = data.optJSONArray("sources");
                    p.sourceCount = src != null ? src.length() : 0;
                    cb.onSuccess(p);
                }

                @Override
                public void onError(String message) {
                    cb.onError(message);
                }
            });
        } catch (Exception e) {
            cb.onError("Không tạo được yêu cầu định giá");
        }
    }
    /** Thu nhỏ ảnh về tối đa 1024px, nén JPEG rồi chuyển base64. */
    /** Tìm sản phẩm tương tự bằng 1 ảnh. */
    public void visualSearch(Context context, Uri image, ProductRepository.Callback<SearchHint> cb) {
        Context app = context.getApplicationContext();
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("image", encodeImage(app, image));
                main.post(() -> postSearch(body, cb));
            } catch (Exception e) {
                main.post(() -> cb.onError("Không đọc được ảnh"));
            }
        });
    }

    /** Chuyển câu mô tả nhu cầu thành bộ lọc + từ khoá. */
    public void smartSearch(String query, ProductRepository.Callback<SearchHint> cb) {
        try {
            JSONObject body = new JSONObject();
            body.put("query", query);
            postSearch(body, cb);
        } catch (Exception e) {
            cb.onError("Không tạo được yêu cầu tìm kiếm");
        }
    }

    private void postSearch(JSONObject body, ProductRepository.Callback<SearchHint> cb) {
        ApiClient.getInstance().postJson("/api/ai-search", body, true, new ApiClient.JsonCallback() {
            @Override
            public void onSuccess(JSONObject data) {
                SearchHint h = new SearchHint();
                h.label = data.optString("label", "");
                h.categoryId = data.isNull("categoryId") ? null : data.optString("categoryId", null);
                h.minPrice = data.isNull("minPrice") ? null : data.optLong("minPrice");
                h.maxPrice = data.isNull("maxPrice") ? null : data.optLong("maxPrice");
                JSONArray conds = data.optJSONArray("conditions");
                if (conds != null) {
                    for (int i = 0; i < conds.length(); i++) h.conditions.add(conds.optString(i));
                }
                JSONArray kws = data.optJSONArray("keywords");
                if (kws != null) {
                    for (int i = 0; i < kws.length(); i++) h.keywords.add(kws.optString(i));
                }
                cb.onSuccess(h);
            }

            @Override
            public void onError(String message) {
                cb.onError(message);
            }
        });
    }

    private static String encodeImage(Context context, Uri uri) throws IOException {
        ContentResolver cr = context.getContentResolver();

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = cr.openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        int longest = Math.max(bounds.outWidth, bounds.outHeight);
        if (longest <= 0) throw new IOException("Ảnh lỗi");

        int sample = 1;
        while (longest / (sample * 2) >= AI_IMAGE_SIZE) sample *= 2;

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap bmp;
        try (InputStream in = cr.openInputStream(uri)) {
            bmp = BitmapFactory.decodeStream(in, null, opts);
        }
        if (bmp == null) throw new IOException("Ảnh lỗi");

        float scale = Math.min(1f, (float) AI_IMAGE_SIZE / Math.max(bmp.getWidth(), bmp.getHeight()));
        if (scale < 1f) {
            Bitmap scaled = Bitmap.createScaledBitmap(bmp,
                    Math.round(bmp.getWidth() * scale), Math.round(bmp.getHeight() * scale), true);
            bmp.recycle();
            bmp = scaled;
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bmp.compress(Bitmap.CompressFormat.JPEG, AI_JPEG_QUALITY, out);
        bmp.recycle();
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }
}