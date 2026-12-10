package com.example.efleamarket.activities;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.efleamarket.R;
import com.example.efleamarket.adapters.ProductAdapter;
import com.example.efleamarket.models.Category;
import com.example.efleamarket.models.Product;
import com.example.efleamarket.models.SearchFilter;
import com.example.efleamarket.viewmodels.PostProductViewModel;
import com.example.efleamarket.viewmodels.SearchViewModel;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class SearchActivity extends AppCompatActivity {

    private static final String STATE_CAMERA_URI = "pendingCameraUri";

    private EditText etQuery;
    private TextView tvResultCount, tvEmpty;
    private View pbLoading;
    private MaterialButton btnFilter;
    private Chip chipSmartLabel;

    private final List<Product> resultList = new ArrayList<>();
    private ProductAdapter adapter;
    private SearchViewModel viewModel;

    // Ảnh camera đang chụp (lưu lại để không mất khi xoay màn hình)
    private Uri pendingCameraUri;

    // Chọn 1 ảnh từ thư viện - KHÔNG cần xin quyền đọc bộ nhớ
    private final ActivityResultLauncher<PickVisualMediaRequest> pickImage =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) startImageSearch(uri);
            });

    // Chụp ảnh bằng camera của máy - KHÔNG cần xin quyền CAMERA
    private final ActivityResultLauncher<Uri> takePicture =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && pendingCameraUri != null) {
                    startImageSearch(pendingCameraUri);
                }
                pendingCameraUri = null;
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.search);

        if (savedInstanceState != null) {
            pendingCameraUri = savedInstanceState.getParcelable(STATE_CAMERA_URI);
        }

        viewModel = new ViewModelProvider(this).get(SearchViewModel.class);

        etQuery = findViewById(R.id.etQuery);
        tvResultCount = findViewById(R.id.tvResultCount);
        tvEmpty = findViewById(R.id.tvEmpty);
        pbLoading = findViewById(R.id.pbLoading);
        btnFilter = findViewById(R.id.btnFilter);
        chipSmartLabel = findViewById(R.id.chipSmartLabel);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnFilter.setOnClickListener(v -> showFilterSheet());
        findViewById(R.id.btnImageSearch).setOnClickListener(v -> showImageSearchOptions());
        chipSmartLabel.setOnCloseIconClickListener(v -> {
            viewModel.clearSmart();
            etQuery.setText("");
        });

        setupList();
        setupSearchBox();
        observeViewModel();

        viewModel.loadIfNeeded();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pendingCameraUri != null) outState.putParcelable(STATE_CAMERA_URI, pendingCameraUri);
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        viewModel.reload(); // quay lại từ trang chi tiết -> cập nhật danh sách
    }

    private void setupList() {
        RecyclerView rv = findViewById(R.id.rvResults);
        adapter = new ProductAdapter(this, resultList, product -> {
            Intent intent = new Intent(this, ProductDetailActivity.class);
            intent.putExtra(ProductDetailActivity.EXTRA_PRODUCT_ID, product.getId());
            startActivity(intent);
        });
        rv.setLayoutManager(new GridLayoutManager(this, 2));
        rv.setAdapter(adapter);
    }

    private void setupSearchBox() {
        etQuery.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override
            public void afterTextChanged(Editable s) {
                viewModel.setQuery(s.toString()); // gõ tới đâu lọc tới đó
            }
        });

        etQuery.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard();
                // Câu mô tả nhu cầu (từ 3 chữ) -> tìm kiếm thông minh
                String text = etQuery.getText() != null ? etQuery.getText().toString().trim() : "";
                if (SearchViewModel.isSentence(text)) viewModel.smartSearch(text);
                return true;
            }
            return false;
        });

        etQuery.requestFocus();
    }

    // ===== Tìm bằng hình ảnh =====

    private void showImageSearchOptions() {
        hideKeyboard();
        new MaterialAlertDialogBuilder(this)
                .setTitle("Tìm bằng hình ảnh")
                .setItems(new String[]{"Chụp ảnh", "Chọn từ thư viện"}, (d, which) -> {
                    if (which == 0) {
                        openCamera();
                    } else {
                        pickImage.launch(new PickVisualMediaRequest.Builder()
                                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                                .build());
                    }
                })
                .show();
    }

    private void openCamera() {
        try {
            File dir = new File(getCacheDir(), "camera");
            if (!dir.exists() && !dir.mkdirs()) throw new IOException("Không tạo được thư mục ảnh");
            File photo = File.createTempFile("search_", ".jpg", dir);
            pendingCameraUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photo);
            takePicture.launch(pendingCameraUri);
        } catch (IOException | ActivityNotFoundException e) {
            pendingCameraUri = null;
            Toast.makeText(this, "Không mở được camera trên thiết bị này", Toast.LENGTH_SHORT).show();
        }
    }

    private void startImageSearch(Uri uri) {
        etQuery.setText(""); // tìm bằng ảnh thì bỏ chữ đang gõ
        viewModel.searchByImage(this, uri);
    }

    // ===== Hiển thị =====

    private void observeViewModel() {
        viewModel.getResults().observe(this, list -> {
            resultList.clear();
            if (list != null) resultList.addAll(list);
            adapter.notifyDataSetChanged();
            tvResultCount.setText(viewModel.isSmartActive()
                    ? "Tìm thấy " + resultList.size() + " sản phẩm phù hợp"
                    : "Tìm thấy " + resultList.size() + " sản phẩm");
            updateEmptyState();
        });

        viewModel.getLoading().observe(this, isLoading -> updateLoading());
        viewModel.getSmartLoading().observe(this, isLoading -> updateLoading());

        viewModel.getSmartLabel().observe(this, label -> {
            if (label == null) {
                chipSmartLabel.setVisibility(View.GONE);
            } else {
                chipSmartLabel.setText("Kết quả cho: " + label);
                chipSmartLabel.setVisibility(View.VISIBLE);
            }
        });

        viewModel.getFilter().observe(this, f -> {
            int n = f != null ? f.activeCount() : 0;
            btnFilter.setText(n > 0 ? "Bộ lọc (" + n + ")" : "Bộ lọc");
        });

        viewModel.getMessage().observe(this, msg -> {
            if (msg == null) return;
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            viewModel.clearMessage();
        });
    }

    private boolean isBusy() {
        return Boolean.TRUE.equals(viewModel.getLoading().getValue()) || viewModel.isSmartLoading();
    }

    private void updateLoading() {
        pbLoading.setVisibility(isBusy() ? View.VISIBLE : View.GONE);
        updateEmptyState();
    }

    private void updateEmptyState() {
        tvEmpty.setVisibility(!isBusy() && resultList.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // ===== Bảng bộ lọc =====

    private void showFilterSheet() {
        hideKeyboard();
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheet = getLayoutInflater().inflate(R.layout.bottom_sheet_search_filter, null);
        dialog.setContentView(sheet);

        SearchFilter current = viewModel.getFilter().getValue() != null
                ? viewModel.getFilter().getValue().copy() : new SearchFilter();

        // Danh mục: "Tất cả" + danh sách từ Firestore
        List<Category> cats = viewModel.getCategories().getValue();
        List<Category> catList = cats != null ? cats : new ArrayList<>();
        String[] names = new String[catList.size() + 1];
        names[0] = "Tất cả";
        for (int i = 0; i < catList.size(); i++) names[i + 1] = catList.get(i).getName();

        MaterialAutoCompleteTextView actCategory = sheet.findViewById(R.id.actFilterCategory);
        actCategory.setSimpleItems(names);
        actCategory.setText(current.categoryName != null ? current.categoryName : "Tất cả", false);
        final int[] selectedCat = {-1}; // -1 = giữ nguyên lựa chọn cũ
        actCategory.setOnItemClickListener((p, v, position, id) -> selectedCat[0] = position);

        // Khoảng giá
        TextInputEditText etMin = sheet.findViewById(R.id.etMinPrice);
        TextInputEditText etMax = sheet.findViewById(R.id.etMaxPrice);
        if (current.minPrice != null) etMin.setText(String.valueOf(current.minPrice));
        if (current.maxPrice != null) etMax.setText(String.valueOf(current.maxPrice));

        // Tình trạng: dùng đúng 5 giá trị của form Đăng tin
        ChipGroup chipGroup = sheet.findViewById(R.id.chipConditions);
        for (String cond : PostProductViewModel.CONDITIONS) {
            Chip chip = new Chip(this);
            chip.setText(cond);
            chip.setCheckable(true);
            chip.setChecked(current.conditions.contains(cond));
            chipGroup.addView(chip);
        }

        // Sắp xếp
        RadioGroup rgSort = sheet.findViewById(R.id.rgSort);
        if (current.sort == SearchFilter.SORT_PRICE_ASC) rgSort.check(R.id.rbPriceAsc);
        else if (current.sort == SearchFilter.SORT_PRICE_DESC) rgSort.check(R.id.rbPriceDesc);
        else rgSort.check(R.id.rbNewest);

        sheet.findViewById(R.id.btnReset).setOnClickListener(v -> {
            viewModel.setFilter(new SearchFilter());
            dialog.dismiss();
        });

        sheet.findViewById(R.id.btnApply).setOnClickListener(v -> {
            SearchFilter f = current.copy();

            if (selectedCat[0] == 0) {
                f.categoryId = null;
                f.categoryName = null;
            } else if (selectedCat[0] > 0) {
                Category c = catList.get(selectedCat[0] - 1);
                f.categoryId = c.getId();
                f.categoryName = c.getName();
            }

            f.minPrice = parsePrice(etMin);
            f.maxPrice = parsePrice(etMax);
            if (f.minPrice != null && f.maxPrice != null && f.minPrice > f.maxPrice) {
                Toast.makeText(this, "Giá 'Từ' phải nhỏ hơn giá 'Đến'", Toast.LENGTH_SHORT).show();
                return;
            }

            f.conditions.clear();
            for (int i = 0; i < chipGroup.getChildCount(); i++) {
                Chip chip = (Chip) chipGroup.getChildAt(i);
                if (chip.isChecked()) f.conditions.add(chip.getText().toString());
            }

            int checked = rgSort.getCheckedRadioButtonId();
            if (checked == R.id.rbPriceAsc) f.sort = SearchFilter.SORT_PRICE_ASC;
            else if (checked == R.id.rbPriceDesc) f.sort = SearchFilter.SORT_PRICE_DESC;
            else f.sort = SearchFilter.SORT_NEWEST;

            viewModel.setFilter(f);
            dialog.dismiss();
        });

        dialog.show();
    }

    private static Long parsePrice(TextInputEditText et) {
        String digits = et.getText() == null ? "" : et.getText().toString().replaceAll("[^0-9]", "");
        if (digits.isEmpty() || digits.length() > 11) return null;
        return Long.parseLong(digits);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(etQuery.getWindowToken(), 0);
    }
}
