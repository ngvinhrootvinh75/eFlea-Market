package com.example.efleamarket.activities;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.efleamarket.R;
import com.example.efleamarket.adapters.SelectedImageAdapter;
import com.example.efleamarket.models.Category;
import com.example.efleamarket.models.Product;
import com.example.efleamarket.viewmodels.PostProductViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicatorSpec;
import com.google.android.material.progressindicator.IndeterminateDrawable;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.IOException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Màn hình ĐĂNG TIN và SỬA TIN (truyền EXTRA_EDIT_PRODUCT_ID để sửa). */
public class PostProductActivity extends AppCompatActivity {

    public static final String EXTRA_EDIT_PRODUCT_ID = "editProductId";
    private static final String STATE_CAMERA_URI = "pendingCameraUri";
    private static final String TEXT_AUTO_FILL = "Điền tự động từ ảnh";
    private static final String TEXT_PRICE_LOADING = "Đang lấy giá tham khảo…";

    private TextInputEditText etTitle, etPrice, etLocation, etDescription;
    private MaterialAutoCompleteTextView actCategory, actCondition;
    private TextView tvImageCount, tvProgress;
    private View layoutProgress;
    private MaterialButton btnSubmit;
    private MaterialButton btnAiSuggest;
    private TextInputLayout tilPrice;

    // Biểu tượng vòng xoay khi đang xử lý
    private Drawable autoFillIcon;
    private IndeterminateDrawable<CircularProgressIndicatorSpec> autoFillSpinner;
    private IndeterminateDrawable<CircularProgressIndicatorSpec> priceSpinner;

    // Ảnh camera đang chụp (lưu lại để không mất khi xoay màn hình)
    private Uri pendingCameraUri;

    private final List<Uri> imageList = new ArrayList<>();
    private SelectedImageAdapter imageAdapter;

    private PostProductViewModel viewModel;

    // Trình chọn ảnh của hệ thống - KHÔNG cần xin quyền đọc bộ nhớ
    private final ActivityResultLauncher<PickVisualMediaRequest> pickImages =
            registerForActivityResult(
                    new ActivityResultContracts.PickMultipleVisualMedia(PostProductViewModel.MAX_IMAGES),
                    uris -> {
                        if (uris != null && !uris.isEmpty()) viewModel.addImages(uris);
                    });

    // Mở camera của máy để chụp ảnh - KHÔNG cần xin quyền CAMERA
    private final ActivityResultLauncher<Uri> takePicture =
            registerForActivityResult(
                    new ActivityResultContracts.TakePicture(),
                    success -> {
                        if (Boolean.TRUE.equals(success) && pendingCameraUri != null) {
                            viewModel.addImages(Collections.singletonList(pendingCameraUri));
                        }
                        pendingCameraUri = null;
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.post_product);

        if (savedInstanceState != null) {
            pendingCameraUri = savedInstanceState.getParcelable(STATE_CAMERA_URI);
        }

        viewModel = new ViewModelProvider(this).get(PostProductViewModel.class);

        bindViews();
        setupImageList();
        setupDropdowns();
        setupEvents();
        observeViewModel();

        // Chế độ sửa
        String editId = getIntent().getStringExtra(EXTRA_EDIT_PRODUCT_ID);
        if (editId != null && !editId.isEmpty()) {
            TextView tvTitle = findViewById(R.id.tvScreenTitle);
            if (tvTitle != null) tvTitle.setText("Sửa tin đăng");
            btnSubmit.setText("Lưu thay đổi");
            viewModel.startEdit(editId);
        }
    }

    private void bindViews() {
        etTitle = findViewById(R.id.etTitle);
        etPrice = findViewById(R.id.etPrice);
        etLocation = findViewById(R.id.etLocation);
        etDescription = findViewById(R.id.etDescription);
        actCategory = findViewById(R.id.actCategory);
        actCondition = findViewById(R.id.actCondition);
        tvImageCount = findViewById(R.id.tvImageCount);
        tvProgress = findViewById(R.id.tvProgress);
        layoutProgress = findViewById(R.id.layoutProgress);
        btnSubmit = findViewById(R.id.btnSubmit);
        btnAiSuggest = findViewById(R.id.btnAiSuggest);
        tilPrice = findViewById(R.id.tilPrice);

        autoFillIcon = btnAiSuggest.getIcon();
        autoFillSpinner = createSpinner();
        priceSpinner = createSpinner();
    }

    /** Vòng xoay nhỏ dùng làm icon khi đang xử lý. */
    private IndeterminateDrawable<CircularProgressIndicatorSpec> createSpinner() {
        CircularProgressIndicatorSpec spec = new CircularProgressIndicatorSpec(this, null, 0,
                com.google.android.material.R.style.Widget_Material3_CircularProgressIndicator_ExtraSmall);
        spec.indicatorColors = new int[]{ContextCompat.getColor(this, R.color.primary_green)};
        return IndeterminateDrawable.createCircularDrawable(this, spec);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pendingCameraUri != null) outState.putParcelable(STATE_CAMERA_URI, pendingCameraUri);
    }

    private void setupImageList() {
        RecyclerView rv = findViewById(R.id.rvSelectedImages);
        imageAdapter = new SelectedImageAdapter(imageList, position -> viewModel.removeImage(position));
        rv.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        rv.setAdapter(imageAdapter);
    }

    private void setupDropdowns() {
        actCondition.setSimpleItems(PostProductViewModel.CONDITIONS.toArray(new String[0]));
        actCategory.setOnItemClickListener((parent, view, position, id) ->
                viewModel.setSelectedCategoryIndex(position));
    }

    private void setupEvents() {
        findViewById(R.id.btnBack).setOnClickListener(v -> tryLeave());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                tryLeave();
            }
        });

        findViewById(R.id.btnAddImage).setOnClickListener(v -> {
            if (viewModel.remainingSlots() <= 0) {
                Toast.makeText(this, "Đã đủ " + PostProductViewModel.MAX_IMAGES + " ảnh", Toast.LENGTH_SHORT).show();
                return;
            }
            pickImages.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                    .build());
        });

        findViewById(R.id.btnTakePhoto).setOnClickListener(v -> openCamera());

        btnSubmit.setOnClickListener(v -> viewModel.submit(
                textOf(etTitle),
                textOf(etPrice),
                actCondition.getText() != null ? actCondition.getText().toString() : "",
                textOf(etDescription),
                textOf(etLocation)));

        btnAiSuggest.setOnClickListener(v -> viewModel.requestAiSuggestion());

        // Bấm biểu tượng thẻ giá trong ô Giá -> lấy giá tham khảo
        tilPrice.setEndIconOnClickListener(v -> viewModel.requestPriceSuggestion(
                textOf(etTitle),
                actCondition.getText() != null ? actCondition.getText().toString() : ""));
    }

    private void openCamera() {
        if (viewModel.remainingSlots() <= 0) {
            Toast.makeText(this, "Đã đủ " + PostProductViewModel.MAX_IMAGES + " ảnh", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File dir = new File(getCacheDir(), "camera");
            if (!dir.exists() && !dir.mkdirs()) throw new IOException("Không tạo được thư mục ảnh");
            File photo = File.createTempFile("photo_", ".jpg", dir);
            pendingCameraUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photo);
            takePicture.launch(pendingCameraUri);
        } catch (IOException | ActivityNotFoundException e) {
            pendingCameraUri = null;
            Toast.makeText(this, "Không mở được camera trên thiết bị này", Toast.LENGTH_SHORT).show();
        }
    }

    private void observeViewModel() {
        viewModel.getImages().observe(this, list -> {
            imageList.clear();
            if (list != null) imageList.addAll(list);
            imageAdapter.notifyDataSetChanged();
            tvImageCount.setText(imageList.size() + "/" + PostProductViewModel.MAX_IMAGES);
        });

        viewModel.getAiLoading().observe(this, loading -> {
            boolean busy = Boolean.TRUE.equals(loading);
            btnAiSuggest.setEnabled(!busy);
            btnAiSuggest.setText(busy ? "Đang nhận diện sản phẩm…" : TEXT_AUTO_FILL);
            btnAiSuggest.setIcon(busy ? autoFillSpinner : autoFillIcon);
        });

        viewModel.getAiSuggestion().observe(this, s -> {
            if (s == null) return;
            if (s.title != null && !s.title.isEmpty()) etTitle.setText(s.title);
            if (s.categoryName != null) actCategory.setText(s.categoryName, false);
            if (s.condition != null) actCondition.setText(s.condition, false);
            if (s.description != null && !s.description.isEmpty()) etDescription.setText(s.description);
            viewModel.requestPriceSuggestion(s.title, s.condition);
            viewModel.consumeAiSuggestion();
        });

        viewModel.getPriceLoading().observe(this, loading -> {
            boolean busy = Boolean.TRUE.equals(loading);
            if (busy) {
                tilPrice.setEndIconDrawable(priceSpinner);
                tilPrice.setHelperText(TEXT_PRICE_LOADING);
            } else {
                tilPrice.setEndIconDrawable(R.drawable.ic_local_offer);
                // Lỗi thì xoá dòng "đang lấy giá"; thành công thì dòng giá sẽ được ghi đè ngay sau
                CharSequence helper = tilPrice.getHelperText();
                if (helper != null && TEXT_PRICE_LOADING.contentEquals(helper)) tilPrice.setHelperText(null);
            }
        });

        viewModel.getPriceSuggestion().observe(this, p -> {
            if (p == null) return;
            NumberFormat vnd = NumberFormat.getInstance(new Locale("vi", "VN"));
            String text = "Giá tham khảo: " + vnd.format(p.priceMin) + " – " + vnd.format(p.priceMax) + " ₫";
            if (p.sourceCount > 0) text += " · " + p.sourceCount + " nguồn";
            else if (p.estimated) text += " · ước tính";
            tilPrice.setHelperText(text);

            // Ô giá đang trống thì điền sẵn giá giữa, làm tròn tới chục nghìn
            long mid = (p.priceMin + p.priceMax) / 2 / 10000 * 10000;
            etPrice.setText(String.valueOf(mid));
            etPrice.setSelection(etPrice.getText() != null ? etPrice.getText().length() : 0);
            viewModel.consumePriceSuggestion();
        });

        viewModel.getCategories().observe(this, list -> {
            if (list == null) return;
            String[] names = new String[list.size()];
            for (int i = 0; i < list.size(); i++) {
                Category c = list.get(i);
                names[i] = c.getName();
            }
            actCategory.setSimpleItems(names);
        });

        // Điền sẵn dữ liệu cũ (chế độ sửa) - chỉ 1 lần
        viewModel.getPrefill().observe(this, p -> {
            if (p == null) return;
            fillForm(p);
            viewModel.consumePrefill();
        });

        viewModel.getSubmitting().observe(this, isSubmitting -> {
            boolean busy = Boolean.TRUE.equals(isSubmitting);
            layoutProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
            btnSubmit.setEnabled(!busy);
        });

        viewModel.getProgressText().observe(this, tvProgress::setText);

        viewModel.getMessage().observe(this, msg -> {
            if (msg == null) return;
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            viewModel.clearMessage();
        });

        viewModel.getCloseScreen().observe(this, close -> {
            if (Boolean.TRUE.equals(close)) finish();
        });

        viewModel.getCreatedProductId().observe(this, productId -> {
            if (productId == null) return;
            if (viewModel.isEditMode()) {
                // Sửa xong -> quay lại màn hình trước (chi tiết hoặc Tin đăng của tôi)
                Toast.makeText(this, "Đã lưu thay đổi", Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
            Toast.makeText(this, "Đã gửi tin! Tin đang chờ Admin duyệt.", Toast.LENGTH_LONG).show();
            Intent intent = new Intent(this, ProductDetailActivity.class);
            intent.putExtra(ProductDetailActivity.EXTRA_PRODUCT_ID, productId);
            startActivity(intent);
            finish();
        });
    }

    private void fillForm(Product p) {
        etTitle.setText(p.getTitle());
        etPrice.setText(String.valueOf((long) p.getPrice()));
        etLocation.setText(p.getLocation());
        etDescription.setText(p.getDescription());

        String catName = viewModel.getPrefillCategoryName();
        if (catName != null && !catName.isEmpty()) actCategory.setText(catName, false);

        // Dữ liệu mẫu cũ có thể ghi tình trạng tự do -> chỉ điền nếu nằm trong danh sách
        if (PostProductViewModel.CONDITIONS.contains(p.getCondition())) {
            actCondition.setText(p.getCondition(), false);
        }
    }

    private void tryLeave() {
        if (viewModel.isSubmitting()) {
            Toast.makeText(this, "Đang xử lý, vui lòng chờ...", Toast.LENGTH_SHORT).show();
            return;
        }
        finish();
    }

    private static String textOf(TextInputEditText et) {
        return et.getText() != null ? et.getText().toString() : "";
    }
}