package com.example.efleamarket.viewmodels;

import android.content.Context;
import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.efleamarket.models.Category;
import com.example.efleamarket.models.Product;
import com.example.efleamarket.models.SearchFilter;
import com.example.efleamarket.repositories.AiRepository;
import com.example.efleamarket.repositories.ProductRepository;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SearchViewModel extends ViewModel {

    /** Câu tìm kiếm từ bấy nhiêu chữ trở lên (bấm Tìm) thì dùng tìm kiếm thông minh. */
    public static final int SMART_MIN_WORDS = 3;

    private final ProductRepository repo = ProductRepository.getInstance();

    private final List<Product> allProducts = new ArrayList<>(); // tất cả tin đang bán
    private final MutableLiveData<List<Product>> results = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<Category>> categories = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<SearchFilter> filter = new MutableLiveData<>(new SearchFilter());
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> message = new MutableLiveData<>();

    // Tìm kiếm thông minh (bằng ảnh hoặc câu mô tả)
    private final MutableLiveData<Boolean> smartLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> smartLabel = new MutableLiveData<>(null);
    private final List<String> smartKeywords = new ArrayList<>();
    private boolean smartActive = false;
    private String smartSourceQuery = "";   // nội dung ô tìm kiếm lúc vào chế độ thông minh
    private String pendingQuery = "";       // nội dung ô tìm kiếm lúc gửi yêu cầu
    private int smartRequestId = 0;         // bỏ qua kết quả cũ nếu người dùng đã đổi ý

    private String query = "";
    private boolean loaded = false;

    public LiveData<List<Product>> getResults() { return results; }
    public LiveData<List<Category>> getCategories() { return categories; }
    public LiveData<SearchFilter> getFilter() { return filter; }
    public LiveData<Boolean> getLoading() { return loading; }
    public LiveData<String> getMessage() { return message; }
    public LiveData<Boolean> getSmartLoading() { return smartLoading; }
    public LiveData<String> getSmartLabel() { return smartLabel; }

    public boolean isSmartActive() { return smartActive; }
    public boolean isSmartLoading() { return Boolean.TRUE.equals(smartLoading.getValue()); }

    public void clearMessage() { message.setValue(null); }

    public void loadIfNeeded() {
        if (loaded) return;
        loaded = true;
        loadCategories();
        reload();
    }

    /** Tải lại toàn bộ tin đang bán từ Firestore. */
    public void reload() {
        loading.setValue(true);
        repo.getSellingProducts(null, new ProductRepository.Callback<List<Product>>() {
            @Override
            public void onSuccess(List<Product> data) {
                loading.setValue(false);
                allProducts.clear();
                allProducts.addAll(data);
                apply();
            }

            @Override
            public void onError(String msg) {
                loading.setValue(false);
                message.setValue("Lỗi tải sản phẩm: " + msg);
            }
        });
    }

    public void setQuery(String q) {
        query = q == null ? "" : q;

        // Đang chờ kết quả mà người dùng gõ khác đi -> huỷ yêu cầu đó
        if (isSmartLoading() && !query.equals(pendingQuery)) {
            smartRequestId++;
            smartLoading.setValue(false);
        }
        // Người dùng sửa ô tìm kiếm -> quay về tìm thường
        if (smartActive && !query.equals(smartSourceQuery)) exitSmart();

        apply();
    }

    public void setFilter(SearchFilter f) {
        filter.setValue(f);
        apply();
    }

    // ===== Tìm kiếm thông minh =====

    /** Câu đủ dài để coi là "mô tả nhu cầu" (vd: "laptop dưới 5 triệu còn mới"). */
    public static boolean isSentence(String text) {
        if (text == null) return false;
        String t = text.trim();
        return !t.isEmpty() && t.split("\\s+").length >= SMART_MIN_WORDS;
    }

    /** Hiểu câu mô tả -> bộ lọc + từ khoá. */
    public void smartSearch(String text) {
        String q = text == null ? "" : text.trim();
        if (q.isEmpty() || isSmartLoading()) return;

        int id = ++smartRequestId;
        pendingQuery = query;
        smartLoading.setValue(true);
        AiRepository.getInstance().smartSearch(q, smartCallback(id));
    }

    /** Tìm sản phẩm tương tự bằng ảnh. */
    public void searchByImage(Context context, Uri image) {
        if (image == null || isSmartLoading()) return;

        int id = ++smartRequestId;
        pendingQuery = query;
        smartLoading.setValue(true);
        AiRepository.getInstance().visualSearch(context, image, smartCallback(id));
    }

    /** Bấm ✕ trên nhãn kết quả -> quay về tìm thường. */
    public void clearSmart() {
        exitSmart();
        apply();
    }

    private ProductRepository.Callback<AiRepository.SearchHint> smartCallback(int id) {
        return new ProductRepository.Callback<AiRepository.SearchHint>() {
            @Override
            public void onSuccess(AiRepository.SearchHint h) {
                if (id != smartRequestId) return; // đã bị huỷ
                smartLoading.setValue(false);
                enterSmart(h);
            }

            @Override
            public void onError(String msg) {
                if (id != smartRequestId) return;
                smartLoading.setValue(false);
                message.setValue(msg);
            }
        };
    }

    private void enterSmart(AiRepository.SearchHint h) {
        smartActive = true;
        smartSourceQuery = query;

        smartKeywords.clear();
        for (String k : h.keywords) {
            String n = normalize(k).trim();
            if (!n.isEmpty()) smartKeywords.add(n);
        }

        SearchFilter f = new SearchFilter();
        f.categoryId = h.categoryId;
        f.categoryName = findCategoryName(h.categoryId);
        f.minPrice = h.minPrice;
        f.maxPrice = h.maxPrice;
        f.conditions.addAll(h.conditions);
        filter.setValue(f);

        smartLabel.setValue(h.label != null && !h.label.isEmpty() ? h.label : "sản phẩm phù hợp");
        apply();
    }

    private void exitSmart() {
        smartActive = false;
        smartKeywords.clear();
        smartLabel.setValue(null);
        filter.setValue(new SearchFilter()); // bỏ bộ lọc do tìm thông minh đặt
    }

    // ===== Lọc + sắp xếp ngay trên máy =====

    private void apply() {
        SearchFilter f = filter.getValue() != null ? filter.getValue() : new SearchFilter();
        String[] words = normalize(query).trim().split("\\s+");
        Map<Product, Integer> scores = new HashMap<>();

        List<Product> out = new ArrayList<>();
        for (Product p : allProducts) {
            if (smartActive) {
                int s = keywordScore(p);
                // Không rõ danh mục -> phải khớp ít nhất 1 từ khoá, tránh hiện tất cả
                if (f.categoryId == null && !smartKeywords.isEmpty() && s == 0) continue;
                scores.put(p, s);
            } else if (!matchesQuery(p, words)) {
                continue;
            }
            if (f.categoryId != null && !f.categoryId.equals(p.getCategoryId())) continue;
            if (f.minPrice != null && p.getPrice() < f.minPrice) continue;
            if (f.maxPrice != null && p.getPrice() > f.maxPrice) continue;
            if (!f.conditions.isEmpty() && !f.conditions.contains(p.getCondition())) continue;
            out.add(p);
        }

        switch (f.sort) {
            case SearchFilter.SORT_PRICE_ASC:
                Collections.sort(out, (a, b) -> Double.compare(a.getPrice(), b.getPrice()));
                break;
            case SearchFilter.SORT_PRICE_DESC:
                Collections.sort(out, (a, b) -> Double.compare(b.getPrice(), a.getPrice()));
                break;
            default:
                if (smartActive) {
                    // Khớp nhiều từ khoá hơn lên trước, bằng nhau thì mới nhất trước
                    Comparator<Product> byScore = (a, b) ->
                            Integer.compare(scores.getOrDefault(b, 0), scores.getOrDefault(a, 0));
                    Collections.sort(out, byScore.thenComparing(NEWEST_FIRST));
                } else {
                    Collections.sort(out, NEWEST_FIRST);
                }
        }
        results.setValue(out);
    }

    private static final Comparator<Product> NEWEST_FIRST = (a, b) -> {
        if (a.getCreatedAt() == null && b.getCreatedAt() == null) return 0;
        if (a.getCreatedAt() == null) return 1;
        if (b.getCreatedAt() == null) return -1;
        return b.getCreatedAt().compareTo(a.getCreatedAt());
    };

    /** Số từ khoá (do tìm thông minh trả về) xuất hiện trong tên, từ khoá, mô tả. */
    private int keywordScore(Product p) {
        if (smartKeywords.isEmpty()) return 0;
        String haystack = normalize(textOf(p, true));
        int score = 0;
        for (String k : smartKeywords) {
            if (haystack.contains(k)) score++;
        }
        return score;
    }

    /** Mọi từ khoá người dùng gõ đều phải xuất hiện trong tên hoặc keywords (không phân biệt dấu). */
    private static boolean matchesQuery(Product p, String[] words) {
        String haystack = normalize(textOf(p, false));
        for (String w : words) {
            if (!w.isEmpty() && !haystack.contains(w)) return false;
        }
        return true;
    }

    private static String textOf(Product p, boolean withDescription) {
        StringBuilder sb = new StringBuilder();
        if (p.getTitle() != null) sb.append(p.getTitle()).append(' ');
        if (p.getKeywords() != null) {
            for (String k : p.getKeywords()) sb.append(k).append(' ');
        }
        if (withDescription && p.getDescription() != null) sb.append(p.getDescription());
        return sb.toString();
    }

    /** Bỏ dấu tiếng Việt + chữ thường: "Điện Thoại" -> "dien thoai". */
    private static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return n.replace('đ', 'd');
    }

    private String findCategoryName(String categoryId) {
        if (categoryId == null) return null;
        List<Category> cats = categories.getValue();
        if (cats != null) {
            for (Category c : cats) {
                if (categoryId.equals(c.getId())) return c.getName();
            }
        }
        return null;
    }

    private void loadCategories() {
        repo.getCategories(new ProductRepository.Callback<List<Category>>() {
            @Override public void onSuccess(List<Category> data) { categories.setValue(data); }
            @Override public void onError(String msg) { /* vẫn tìm được, chỉ không lọc danh mục */ }
        });
    }
}
