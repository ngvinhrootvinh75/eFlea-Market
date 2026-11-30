package com.example.efleamarket.activities;

import android.content.Intent;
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

import androidx.appcompat.app.AppCompatActivity;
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
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;

public class SearchActivity extends AppCompatActivity {

    private EditText etQuery;
    private TextView tvResultCount, tvEmpty;
    private View pbLoading;
    private MaterialButton btnFilter;

    private final List<Product> resultList = new ArrayList<>();
    private ProductAdapter adapter;
    private SearchViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.search);

        viewModel = new ViewModelProvider(this).get(SearchViewModel.class);

        etQuery = findViewById(R.id.etQuery);
        tvResultCount = findViewById(R.id.tvResultCount);
        tvEmpty = findViewById(R.id.tvEmpty);
        pbLoading = findViewById(R.id.pbLoading);
        btnFilter = findViewById(R.id.btnFilter);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnFilter.setOnClickListener(v -> showFilterSheet());

        setupList();
        setupSearchBox();
        observeViewModel();

        viewModel.loadIfNeeded();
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
                return true;
            }
            return false;
        });

        etQuery.requestFocus();
    }

    private void observeViewModel() {
        viewModel.getResults().observe(this, list -> {
            resultList.clear();
            if (list != null) resultList.addAll(list);
            adapter.notifyDataSetChanged();
            tvResultCount.setText("Tìm thấy " + resultList.size() + " sản phẩm");
            updateEmptyState();
        });

        viewModel.getLoading().observe(this, isLoading -> {
            pbLoading.setVisibility(Boolean.TRUE.equals(isLoading) ? View.VISIBLE : View.GONE);
            updateEmptyState();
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

    private void updateEmptyState() {
        boolean isLoading = Boolean.TRUE.equals(viewModel.getLoading().getValue());
        tvEmpty.setVisibility(!isLoading && resultList.isEmpty() ? View.VISIBLE : View.GONE);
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