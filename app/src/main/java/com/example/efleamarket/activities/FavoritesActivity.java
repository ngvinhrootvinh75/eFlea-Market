package com.example.efleamarket.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.efleamarket.MainActivity;
import com.example.efleamarket.R;
import com.example.efleamarket.adapters.ProductAdapter;
import com.example.efleamarket.models.Product;
import com.example.efleamarket.utils.BadgeHelper;
import com.example.efleamarket.utils.BottomNavInsets;
import com.example.efleamarket.viewmodels.FavoritesViewModel;

import java.util.ArrayList;
import java.util.List;

public class FavoritesActivity extends AppCompatActivity {

    private final List<Product> productList = new ArrayList<>();
    private ProductAdapter adapter;
    private FavoritesViewModel viewModel;
    private View pbLoading, tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.favorites);
        BadgeHelper.bind(this);
        applySystemBarPadding();
        setupBottomNav();

        viewModel = new ViewModelProvider(this).get(FavoritesViewModel.class);
        pbLoading = findViewById(R.id.pbLoading);
        tvEmpty = findViewById(R.id.tvEmpty);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        RecyclerView rv = findViewById(R.id.rvFavorites);
        adapter = new ProductAdapter(this, productList, product -> {
            Intent intent = new Intent(this, ProductDetailActivity.class);
            intent.putExtra(ProductDetailActivity.EXTRA_PRODUCT_ID, product.getId());
            startActivity(intent);
        });
        rv.setLayoutManager(new GridLayoutManager(this, 2));
        rv.setAdapter(adapter);

        viewModel.getProducts().observe(this, list -> {
            productList.clear();
            if (list != null) productList.addAll(list);
            adapter.notifyDataSetChanged();
            updateEmptyState();
        });

        viewModel.getLoading().observe(this, isLoading -> {
            pbLoading.setVisibility(Boolean.TRUE.equals(isLoading) ? View.VISIBLE : View.GONE);
            updateEmptyState();
        });

        viewModel.getMessage().observe(this, msg -> {
            if (msg == null) return;
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            viewModel.clearMessage();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Tải lại mỗi khi quay về (VD: vừa bỏ lưu ở trang chi tiết)
        viewModel.load();
    }

    /** Chừa chỗ cho thanh trạng thái ở trên; thanh điều hướng ở dưới tự kéo dài xuống đáy. */
    private void applySystemBarPadding() {
        View root = ((ViewGroup) findViewById(android.R.id.content)).getChildAt(0);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            return insets;
        });
        BottomNavInsets.apply(findViewById(R.id.bottomNav));

        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
    }

    private void setupBottomNav() {
        findViewById(R.id.navHome).setOnClickListener(v -> {
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
            finish();
        });

        findViewById(R.id.navFavorites).setOnClickListener(v -> { }); // đang ở đây

        findViewById(R.id.navPost).setOnClickListener(v ->
                startActivity(new Intent(this, PostProductActivity.class)));

        findViewById(R.id.navMessages).setOnClickListener(v ->
                startActivity(new Intent(this, ChatListActivity.class)));

        findViewById(R.id.navProfile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
    }

    private void updateEmptyState() {
        boolean isLoading = Boolean.TRUE.equals(viewModel.getLoading().getValue());
        tvEmpty.setVisibility(!isLoading && productList.isEmpty() ? View.VISIBLE : View.GONE);
    }
}