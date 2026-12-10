package com.example.efleamarket.viewmodels;

import android.app.Application;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.efleamarket.models.Category;
import com.example.efleamarket.models.Product;
import com.example.efleamarket.models.Seller;
import com.example.efleamarket.repositories.ProductRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.example.efleamarket.repositories.AiRepository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Dùng cho cả ĐĂNG MỚI và SỬA tin. */
public class PostProductViewModel extends AndroidViewModel {

    public static final int MAX_IMAGES = 5;
    public static final List<String> CONDITIONS =
            Arrays.asList("Mới", "Như mới", "Tốt", "Đã qua sử dụng", "Cũ nhiều");

    private final ProductRepository repo = ProductRepository.getInstance();

    private final MutableLiveData<List<Uri>> images = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<Category>> categories = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> submitting = new MutableLiveData<>(false);
    private final MutableLiveData<String> progressText = new MutableLiveData<>("");
    private final MutableLiveData<String> message = new MutableLiveData<>();
    private final MutableLiveData<String> createdProductId = new MutableLiveData<>();
    private final MutableLiveData<Product> prefill = new MutableLiveData<>();
    private final MutableLiveData<Boolean> closeScreen = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> aiLoading = new MutableLiveData<>(false);
    private final MutableLiveData<AiRepository.ListingSuggestion> aiSuggestion = new MutableLiveData<>();
    private final MutableLiveData<Boolean> priceLoading = new MutableLiveData<>(false);
    private final MutableLiveData<AiRepository.PriceSuggestion> priceSuggestion = new MutableLiveData<>();
    private int selectedCategoryIndex = -1;
    private String sellerName;

    // Chế độ sửa
    private String editingId;
    private Product editingProduct;
    private boolean prefillDone = false;
    private String prefillCategoryName = "";

    public PostProductViewModel(@NonNull Application application) {
        super(application);
        loadCategories();
        loadSellerName();
    }

    public LiveData<List<Uri>> getImages() { return images; }
    public LiveData<List<Category>> getCategories() { return categories; }
    public LiveData<Boolean> getSubmitting() { return submitting; }
    public LiveData<String> getProgressText() { return progressText; }
    public LiveData<String> getMessage() { return message; }
    public LiveData<String> getCreatedProductId() { return createdProductId; }
    public LiveData<Product> getPrefill() { return prefill; }
    public LiveData<Boolean> getCloseScreen() { return closeScreen; }
    public LiveData<Boolean> getAiLoading() { return aiLoading; }
    public LiveData<AiRepository.ListingSuggestion> getAiSuggestion() { return aiSuggestion; }
    public void consumeAiSuggestion() { aiSuggestion.setValue(null); }
    public LiveData<Boolean> getPriceLoading() { return priceLoading; }
    public LiveData<AiRepository.PriceSuggestion> getPriceSuggestion() { return priceSuggestion; }
    public void consumePriceSuggestion() { priceSuggestion.setValue(null); }
    public void clearMessage() { message.setValue(null); }
    public void consumePrefill() { prefill.setValue(null); }
    public String getPrefillCategoryName() { return prefillCategoryName; }

    public void setSelectedCategoryIndex(int index) { selectedCategoryIndex = index; }
    public boolean isSubmitting() { return Boolean.TRUE.equals(submitting.getValue()); }
    public boolean isEditMode() { return editingId != null; }

    // ===== Chế độ sửa =====

    /** Tải tin cũ để điền sẵn vào form. Gọi 1 lần khi mở màn hình. */
    public void startEdit(String productId) {
        if (productId == null || productId.equals(editingId)) return;
        editingId = productId;
        submitting.setValue(true);
        progressText.setValue("Đang tải tin đăng...");

        repo.getProductById(productId, new ProductRepository.Callback<Product>() {
            @Override
            public void onSuccess(Product p) {
                submitting.setValue(false);
                FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
                if (me == null || !me.getUid().equals(p.getSellerId())) {
                    message.setValue("Bạn không có quyền sửa tin này");
                    closeScreen.setValue(true);
                    return;
                }
                editingProduct = p;

                List<Uri> uris = new ArrayList<>();
                if (p.getImages() != null) {
                    for (String url : p.getImages()) uris.add(Uri.parse(url));
                }
                if (uris.isEmpty() && p.getCoverImage() != null) uris.add(Uri.parse(p.getCoverImage()));
                images.setValue(uris);

                tryPrefill();
            }

            @Override
            public void onError(String msg) {
                submitting.setValue(false);
                message.setValue("Không tải được tin: " + msg);
                closeScreen.setValue(true);
            }
        });
    }

    /** Chỉ điền form khi đã có cả tin cũ lẫn danh sách danh mục. */
    private void tryPrefill() {
        if (prefillDone || editingProduct == null) return;
        List<Category> cats = categories.getValue();
        if (cats == null || cats.isEmpty()) return; // chờ danh mục tải xong

        for (int i = 0; i < cats.size(); i++) {
            if (cats.get(i).getId() != null && cats.get(i).getId().equals(editingProduct.getCategoryId())) {
                selectedCategoryIndex = i;
                prefillCategoryName = cats.get(i).getName();
                break;
            }
        }
        prefillDone = true;
        prefill.setValue(editingProduct);
    }

    // ===== Ảnh =====

    public int remainingSlots() { return MAX_IMAGES - currentImages().size(); }

    public void addImages(List<Uri> uris) {
        List<Uri> list = new ArrayList<>(currentImages());
        boolean overflow = false;
        for (Uri u : uris) {
            if (list.contains(u)) continue;
            if (list.size() >= MAX_IMAGES) { overflow = true; break; }
            list.add(u);
        }
        images.setValue(list);
        if (overflow) message.setValue("Chỉ được chọn tối đa " + MAX_IMAGES + " ảnh");
    }

    public void removeImage(int position) {
        List<Uri> list = new ArrayList<>(currentImages());
        if (position >= 0 && position < list.size()) {
            list.remove(position);
            images.setValue(list);
        }
    }

    private List<Uri> currentImages() {
        List<Uri> list = images.getValue();
        return list != null ? list : new ArrayList<>();
    }

    // ===== Lưu (đăng mới hoặc cập nhật) =====

    public void submit(String title, String priceText, String condition,
                       String description, String location) {
        if (isSubmitting()) return;

        title = title == null ? "" : title.trim();
        description = description == null ? "" : description.trim();
        location = location == null ? "" : location.trim();
        String digits = priceText == null ? "" : priceText.replaceAll("[^0-9]", "");

        // Kiểm tra dữ liệu nhập
        String error = null;
        List<Category> cats = categories.getValue();
        if (currentImages().isEmpty()) error = "Vui lòng chọn ít nhất 1 ảnh";
        else if (title.length() < 5) error = "Tên sản phẩm cần ít nhất 5 ký tự";
        else if (digits.isEmpty() || digits.length() > 11 || Long.parseLong(digits) <= 0) error = "Giá bán không hợp lệ";
        else if (cats == null || selectedCategoryIndex < 0 || selectedCategoryIndex >= cats.size()) error = "Vui lòng chọn danh mục";
        else if (!CONDITIONS.contains(condition)) error = "Vui lòng chọn tình trạng";

        if (error != null) {
            message.setValue(error);
            return;
        }

        FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
        if (me == null) {
            message.setValue("Bạn cần đăng nhập");
            return;
        }

        long price = Long.parseLong(digits);
        String categoryId = cats.get(selectedCategoryIndex).getId();
        List<String> keywords = buildKeywords(title);

        ProductRepository.ProgressCallback<String> callback = new ProductRepository.ProgressCallback<String>() {
            @Override
            public void onProgress(String text) {
                progressText.setValue(text);
            }

            @Override
            public void onSuccess(String productId) {
                submitting.setValue(false);
                createdProductId.setValue(productId);
            }

            @Override
            public void onError(String msg) {
                submitting.setValue(false);
                message.setValue((isEditMode() ? "Lưu thất bại: " : "Đăng tin thất bại: ") + msg);
            }
        };

        submitting.setValue(true);

        if (isEditMode()) {
            // SỬA: chỉ cập nhật các trường người dùng được đổi
            Map<String, Object> fields = new HashMap<>();
            fields.put("title", title);
            fields.put("price", price);
            fields.put("categoryId", categoryId);
            fields.put("condition", condition);
            fields.put("description", description);
            fields.put("location", location);
            fields.put("keywords", keywords);
            repo.updateProduct(getApplication(), editingId, currentImages(), fields, callback);
        } else {
            // ĐĂNG MỚI
            Product p = new Product();
            p.setTitle(title);
            p.setPrice(price);
            p.setCategoryId(categoryId);
            p.setCondition(condition);
            p.setDescription(description);
            p.setLocation(location);
            p.setKeywords(keywords);
            p.setSellerId(me.getUid());
            p.setSellerName(resolveSellerName(me));
            p.setStatus(Product.STATUS_SELLING); // Tạm thời; khi có Admin sẽ đổi sang PENDING
            repo.createProduct(getApplication(), currentImages(), p, callback);
        }
    }

    // ===== AI gợi ý tin đăng =====

    public void requestAiSuggestion() {
        if (Boolean.TRUE.equals(aiLoading.getValue()) || isSubmitting()) return;
        if (currentImages().isEmpty()) {
            message.setValue("Hãy chọn ảnh sản phẩm trước");
            return;
        }

        aiLoading.setValue(true);
        AiRepository.getInstance().suggestListing(getApplication(), currentImages(),
                new ProductRepository.Callback<AiRepository.ListingSuggestion>() {
                    @Override
                    public void onSuccess(AiRepository.ListingSuggestion s) {
                        aiLoading.setValue(false);
                        // Khớp id danh mục AI chọn với danh sách đang hiển thị
                        List<Category> cats = categories.getValue();
                        if (s.categoryId != null && cats != null) {
                            for (int i = 0; i < cats.size(); i++) {
                                if (s.categoryId.equals(cats.get(i).getId())) {
                                    selectedCategoryIndex = i;
                                    s.categoryName = cats.get(i).getName();
                                    break;
                                }
                            }
                        }
                        aiSuggestion.setValue(s);
                        message.setValue("Đã điền thông tin từ ảnh, vui lòng kiểm tra lại");
                    }

                    @Override
                    public void onError(String msg) {
                        aiLoading.setValue(false);
                        message.setValue(msg);
                    }
                });
    }
    public void requestPriceSuggestion(String title, String condition) {
        if (Boolean.TRUE.equals(priceLoading.getValue())) return;
        title = title == null ? "" : title.trim();
        if (title.length() < 5) {
            message.setValue("Nhập tên sản phẩm (có hãng/model) trước khi định giá");
            return;
        }

        priceLoading.setValue(true);
        AiRepository.getInstance().suggestPrice(title, condition,
                new ProductRepository.Callback<AiRepository.PriceSuggestion>() {
                    @Override
                    public void onSuccess(AiRepository.PriceSuggestion p) {
                        priceLoading.setValue(false);
                        priceSuggestion.setValue(p);
                    }

                    @Override
                    public void onError(String msg) {
                        priceLoading.setValue(false);
                        message.setValue(msg);
                    }
                });
    }

    // ===== Hỗ trợ =====

    private void loadCategories() {
        repo.getCategories(new ProductRepository.Callback<List<Category>>() {
            @Override
            public void onSuccess(List<Category> data) {
                categories.setValue(data);
                tryPrefill();
            }

            @Override
            public void onError(String msg) {
                message.setValue("Lỗi tải danh mục: " + msg);
            }
        });
    }

    private void loadSellerName() {
        FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
        if (me == null) return;
        repo.getSeller(me.getUid(), new ProductRepository.Callback<Seller>() {
            @Override
            public void onSuccess(Seller s) {
                if (s != null && s.getFullName() != null && !s.getFullName().isEmpty()) {
                    sellerName = s.getFullName();
                }
            }

            @Override
            public void onError(String msg) { /* dùng tên dự phòng */ }
        });
    }

    private String resolveSellerName(FirebaseUser me) {
        if (sellerName != null) return sellerName;
        if (me.getDisplayName() != null && !me.getDisplayName().isEmpty()) return me.getDisplayName();
        if (me.getEmail() != null) return me.getEmail();
        return "Người bán";
    }

    /** Tách tên sản phẩm thành từ khoá (chữ thường) để tìm kiếm sau này. */
    private static List<String> buildKeywords(String title) {
        Set<String> set = new LinkedHashSet<>();
        for (String w : title.toLowerCase(new Locale("vi")).split("\\s+")) {
            String word = w.replaceAll("[^\\p{L}\\p{N}]", "");
            if (word.length() >= 2) set.add(word);
        }
        return new ArrayList<>(set);
    }
}