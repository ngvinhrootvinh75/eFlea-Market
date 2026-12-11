package com.example.efleamarket;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.efleamarket.activities.ChatListActivity;
import com.example.efleamarket.activities.FavoritesActivity;
import com.example.efleamarket.activities.NotificationsActivity;
import com.example.efleamarket.activities.PostProductActivity;
import com.example.efleamarket.activities.ProductDetailActivity;
import com.example.efleamarket.activities.ProfileActivity;
import com.example.efleamarket.activities.SearchActivity;
import com.example.efleamarket.adapters.CategoryAdapter;
import com.example.efleamarket.adapters.ProductAdapter;
import com.example.efleamarket.models.Category;
import com.example.efleamarket.models.Product;
import com.example.efleamarket.utils.BadgeHelper;
import com.example.efleamarket.utils.BottomNavInsets;
import com.example.efleamarket.viewmodels.HomeViewModel;

import java.util.ArrayList;
import java.util.List;
import com.example.efleamarket.activities.AssistantActivity;

public class MainActivity extends AppCompatActivity {

    private RecyclerView rvCategories, rvProducts;
    private ProgressBar pbLoading;
    private TextView tvEmptyProducts, tvSectionTitle, btnViewAllCategories;

    private CategoryAdapter categoryAdapter;
    private ProductAdapter productAdapter;

    private final List<Category> categoryList = new ArrayList<>();
    private final List<Product> productList = new ArrayList<>();

    private HomeViewModel viewModel;

    private final ActivityResultLauncher<String> notifPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.home);
        BadgeHelper.bind(this);
        askNotificationPermission();
        applySystemBarPadding();

        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);

        initViews();
        setupRecyclerViews();
        observeViewModel();
        setupEvents();

        viewModel.loadIfNeeded();
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        // Quay về từ màn hình khác (VD: vừa đăng tin) -> tải lại danh sách
        viewModel.refresh();
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void applySystemBarPadding() {
        View root = ((ViewGroup) findViewById(android.R.id.content)).getChildAt(0);
        View banner = findViewById(R.id.viewTopBanner);
        View header = findViewById(R.id.layoutHeader);

        final int left = root.getPaddingLeft();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();
        final int bannerHeight = banner.getLayoutParams().height;
        final int headerTop = header.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(left + bars.left, 0, right + bars.right, bottom); // phần đáy do thanh điều hướng tự xử lý

            ViewGroup.LayoutParams lp = banner.getLayoutParams();
            lp.height = bannerHeight + bars.top;
            banner.setLayoutParams(lp);

            header.setPadding(header.getPaddingLeft(), headerTop + bars.top,
                    header.getPaddingRight(), header.getPaddingBottom());
            return insets;
        });

        // Kéo dài nền thanh điều hướng xuống dưới vạch hệ thống (không đẩy cả màn hình lên)
        BottomNavInsets.apply(findViewById(R.id.bottomNav));

        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
    }

    private void initViews() {
        rvCategories = findViewById(R.id.rvCategories);
        rvProducts = findViewById(R.id.rvProducts);
        pbLoading = findViewById(R.id.pbLoading);
        tvEmptyProducts = findViewById(R.id.tvEmptyProducts);
        tvSectionTitle = findViewById(R.id.tvSectionTitle);
        btnViewAllCategories = findViewById(R.id.btnViewAllCategories);
    }

    private void setupRecyclerViews() {
        categoryAdapter = new CategoryAdapter(this, categoryList, category ->
                viewModel.selectCategory(category));
        rvCategories.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        rvCategories.setAdapter(categoryAdapter);

        productAdapter = new ProductAdapter(this, productList, product -> {
            Intent intent = new Intent(this, ProductDetailActivity.class);
            intent.putExtra(ProductDetailActivity.EXTRA_PRODUCT_ID, product.getId());
            startActivity(intent);
        });
        rvProducts.setLayoutManager(new GridLayoutManager(this, 2));
        rvProducts.setAdapter(productAdapter);
    }

    private void observeViewModel() {
        viewModel.getCategories().observe(this, list -> {
            categoryList.clear();
            if (list != null) categoryList.addAll(list);
            categoryAdapter.notifyDataSetChanged();
        });

        viewModel.getProducts().observe(this, list -> {
            productList.clear();
            if (list != null) productList.addAll(list);
            productAdapter.notifyDataSetChanged();
            updateEmptyState();
        });

        viewModel.getLoading().observe(this, isLoading -> {
            pbLoading.setVisibility(Boolean.TRUE.equals(isLoading) ? View.VISIBLE : View.GONE);
            updateEmptyState();
        });

        viewModel.getSectionTitle().observe(this, tvSectionTitle::setText);

        viewModel.getError().observe(this, message -> {
            if (message == null) return;
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
            viewModel.clearError(); // tránh hiện lại khi xoay màn hình
        });
    }

    private void updateEmptyState() {
        boolean isLoading = Boolean.TRUE.equals(viewModel.getLoading().getValue());
        tvEmptyProducts.setVisibility(!isLoading && productList.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void setupEvents() {
        btnViewAllCategories.setOnClickListener(v -> viewModel.showAll());

        findViewById(R.id.btnNotification).setOnClickListener(v ->
                startActivity(new Intent(this, NotificationsActivity.class)));

        findViewById(R.id.cardSearch).setOnClickListener(v ->
                startActivity(new Intent(this, SearchActivity.class)));

        findViewById(R.id.navHome).setOnClickListener(v -> viewModel.showAll());

        findViewById(R.id.navFavorites).setOnClickListener(v ->
                startActivity(new Intent(this, FavoritesActivity.class)));

        findViewById(R.id.navPost).setOnClickListener(v ->
                startActivity(new Intent(this, PostProductActivity.class)));

        findViewById(R.id.navMessages).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, ChatListActivity.class)));

        findViewById(R.id.navProfile).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, ProfileActivity.class)));

        findViewById(R.id.fabAssistant).setOnClickListener(v ->
                startActivity(new Intent(this, AssistantActivity.class)));
    }
}