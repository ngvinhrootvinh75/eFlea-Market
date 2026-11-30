package com.example.efleamarket.viewmodels;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.efleamarket.models.Category;
import com.example.efleamarket.models.Product;
import com.example.efleamarket.models.SearchFilter;
import com.example.efleamarket.repositories.ProductRepository;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class SearchViewModel extends ViewModel {

    private final ProductRepository repo = ProductRepository.getInstance();

    private final List<Product> allProducts = new ArrayList<>(); // tất cả tin đang bán
    private final MutableLiveData<List<Product>> results = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<Category>> categories = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<SearchFilter> filter = new MutableLiveData<>(new SearchFilter());
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> message = new MutableLiveData<>();

    private String query = "";
    private boolean loaded = false;

    public LiveData<List<Product>> getResults() { return results; }
    public LiveData<List<Category>> getCategories() { return categories; }
    public LiveData<SearchFilter> getFilter() { return filter; }
    public LiveData<Boolean> getLoading() { return loading; }
    public LiveData<String> getMessage() { return message; }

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
        apply();
    }

    public void setFilter(SearchFilter f) {
        filter.setValue(f);
        apply();
    }

    /** Lọc + sắp xếp ngay trên máy. */
    private void apply() {
        SearchFilter f = filter.getValue() != null ? filter.getValue() : new SearchFilter();
        String[] words = normalize(query).trim().split("\\s+");

        List<Product> out = new ArrayList<>();
        for (Product p : allProducts) {
            if (!matchesQuery(p, words)) continue;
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
            default: // mới nhất
                Collections.sort(out, (a, b) -> {
                    if (a.getCreatedAt() == null && b.getCreatedAt() == null) return 0;
                    if (a.getCreatedAt() == null) return 1;
                    if (b.getCreatedAt() == null) return -1;
                    return b.getCreatedAt().compareTo(a.getCreatedAt());
                });
        }
        results.setValue(out);
    }

    /** Mọi từ khoá người dùng gõ đều phải xuất hiện trong tên hoặc keywords (không phân biệt dấu). */
    private static boolean matchesQuery(Product p, String[] words) {
        StringBuilder sb = new StringBuilder();
        if (p.getTitle() != null) sb.append(p.getTitle()).append(' ');
        if (p.getKeywords() != null) {
            for (String k : p.getKeywords()) sb.append(k).append(' ');
        }
        String haystack = normalize(sb.toString());
        for (String w : words) {
            if (!w.isEmpty() && !haystack.contains(w)) return false;
        }
        return true;
    }

    /** Bỏ dấu tiếng Việt + chữ thường: "Điện Thoại" -> "dien thoai". */
    private static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return n.replace('đ', 'd');
    }

    private void loadCategories() {
        repo.getCategories(new ProductRepository.Callback<List<Category>>() {
            @Override public void onSuccess(List<Category> data) { categories.setValue(data); }
            @Override public void onError(String msg) { /* vẫn tìm được, chỉ không lọc danh mục */ }
        });
    }
}