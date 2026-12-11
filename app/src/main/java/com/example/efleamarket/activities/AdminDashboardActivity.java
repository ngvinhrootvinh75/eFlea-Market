package com.example.efleamarket.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.efleamarket.R;
import com.example.efleamarket.adapters.AdminProductAdapter;
import com.example.efleamarket.adapters.AdminReportAdapter;
import com.example.efleamarket.adapters.AdminUserAdapter;
import com.example.efleamarket.models.AdminUser;
import com.example.efleamarket.models.Product;
import com.example.efleamarket.models.Report;
import com.example.efleamarket.repositories.AdminRepository;
import com.example.efleamarket.repositories.ReportRepository;
import com.facebook.login.LoginManager;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;
import com.google.android.material.badge.BadgeDrawable;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import android.graphics.Typeface;
import com.google.firebase.firestore.FieldValue;
import java.util.HashMap;
import java.util.Map;
import androidx.appcompat.app.AlertDialog;

public class AdminDashboardActivity extends AppCompatActivity {

    private static final int TAB_USERS = 0;
    private static final int TAB_PRODUCTS = 1;
    private static final int TAB_REPORTS = 2;

    private final AdminRepository adminRepo = AdminRepository.getInstance();
    private final ReportRepository reportRepo = ReportRepository.getInstance();

    private TabLayout tabAdmin;
    private EditText etSearch;
    private View searchCard;
    private HorizontalScrollView scrollFilters;
    private ChipGroup chipGroupFilter;
    private RecyclerView rvAdmin;
    private TextView tvEmpty;
    private ProgressBar pbAdmin;

    private int currentTab = TAB_USERS;
    private String productFilter = Product.STATUS_PENDING;
    private String reportFilter = Report.STATUS_PENDING;

    private final List<AdminUser> allUsers = new ArrayList<>();
    private final List<AdminUser> visibleUsers = new ArrayList<>();
    private final List<Product> products = new ArrayList<>();
    private final List<Report> reports = new ArrayList<>();

    private AdminUserAdapter userAdapter;
    private AdminProductAdapter productAdapter;
    private AdminReportAdapter reportAdapter;
    private ListenerRegistration pendingProductsListener;
    private ListenerRegistration pendingReportsListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.admin_dashboard);
        applyInsets();

        tabAdmin = findViewById(R.id.tabAdmin);
        etSearch = findViewById(R.id.etAdminSearch);
        searchCard = (View) etSearch.getParent();
        scrollFilters = findViewById(R.id.scrollFilters);
        chipGroupFilter = findViewById(R.id.chipGroupFilter);
        rvAdmin = findViewById(R.id.rvAdmin);
        tvEmpty = findViewById(R.id.tvAdminEmpty);
        pbAdmin = findViewById(R.id.pbAdmin);

        rvAdmin.setLayoutManager(new LinearLayoutManager(this));
        setupAdapters();
        setupEvents();
        switchTab(TAB_USERS);
    }

    @Override
    protected void onStart() {
        super.onStart();
        listenPendingCounts();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (pendingProductsListener != null) {
            pendingProductsListener.remove();
            pendingProductsListener = null;
        }
        if (pendingReportsListener != null) {
            pendingReportsListener.remove();
            pendingReportsListener = null;
        }
    }

    private void listenPendingCounts() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        pendingProductsListener = db.collection("products")
                .whereEqualTo("status", Product.STATUS_PENDING)
                .addSnapshotListener((snap, err) -> {
                    if (err != null || snap == null) return;
                    updateTabBadge(TAB_PRODUCTS, snap.size());
                });

        pendingReportsListener = db.collection("reports")
                .whereEqualTo("status", Report.STATUS_PENDING)
                .addSnapshotListener((snap, err) -> {
                    if (err != null || snap == null) return;
                    updateTabBadge(TAB_REPORTS, snap.size());
                });
    }

    private void updateTabBadge(int tabIndex, int count) {
        TabLayout.Tab tab = tabAdmin.getTabAt(tabIndex);
        if (tab == null) return;
        if (count > 0) {
            float dp = getResources().getDisplayMetrics().density;
            BadgeDrawable badge = tab.getOrCreateBadge();
            badge.setVisible(true);
            badge.setNumber(count);
            badge.setBadgeGravity(BadgeDrawable.TOP_END);
            badge.setVerticalOffset((int) (10 * dp));
            badge.setHorizontalOffset((int) (-4 * dp));
            badge.setBackgroundColor(Color.parseColor("#DC2626"));
            badge.setBadgeTextColor(Color.WHITE);
        } else {
            tab.removeBadge();
        }
    }

    private void applyInsets() {
        View header = findViewById(R.id.layoutHeader);
        int baseTop = header.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.adminRoot), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            header.setPadding(header.getPaddingLeft(), baseTop + sys.top,
                    header.getPaddingRight(), header.getPaddingBottom());
            v.setPadding(0, 0, 0, sys.bottom);
            return insets;
        });
    }

    private void setupAdapters() {
        userAdapter = new AdminUserAdapter(visibleUsers, new AdminUserAdapter.Listener() {
            @Override
            public void onToggleLock(AdminUser user) {
                confirmToggleLock(user);
            }

            @Override
            public void onOpenProfile(AdminUser user) {
                Intent i = new Intent(AdminDashboardActivity.this, ProfileActivity.class);
                i.putExtra(ProfileActivity.EXTRA_UID, user.getUid());
                i.putExtra("admin_view", true);
                startActivity(i);
            }
        });

        productAdapter = new AdminProductAdapter(products, new AdminProductAdapter.Listener() {
            @Override
            public void onApprove(Product product) {
                updateProductStatus(product, Product.STATUS_SELLING, "Đã duyệt sản phẩm");
            }

            @Override
            public void onHide(Product product) {
                updateProductStatus(product, Product.STATUS_HIDDEN, "Đã ẩn sản phẩm");
            }

            @Override
            public void onOpenDetail(Product product) {
                Intent i = new Intent(AdminDashboardActivity.this, ProductDetailActivity.class);
                i.putExtra(ProductDetailActivity.EXTRA_PRODUCT_ID, product.getId());
                i.putExtra("admin_view", true);
                startActivity(i);
            }
        });

        reportAdapter = new AdminReportAdapter(reports, this::showHandleReportDialog);
    }

    private void setupEvents() {
        findViewById(R.id.btnAdminLogout).setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            LoginManager.getInstance().logOut();
            Intent i = new Intent(this, Login.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
        });

        tabAdmin.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                switchTab(tab.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
                switchTab(tab.getPosition());
            }
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (currentTab == TAB_USERS) filterUsers(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void switchTab(int tab) {
        currentTab = tab;
        tvEmpty.setVisibility(View.GONE);
        if (tab == TAB_USERS) {
            searchCard.setVisibility(View.VISIBLE);
            scrollFilters.setVisibility(View.GONE);
            rvAdmin.setAdapter(userAdapter);
            loadUsers();
        } else if (tab == TAB_PRODUCTS) {
            searchCard.setVisibility(View.GONE);
            scrollFilters.setVisibility(View.VISIBLE);
            rvAdmin.setAdapter(productAdapter);
            setupProductFilters();
            loadProducts();
        } else {
            searchCard.setVisibility(View.GONE);
            scrollFilters.setVisibility(View.VISIBLE);
            rvAdmin.setAdapter(reportAdapter);
            setupReportFilters();
            loadReports();
        }
    }

    private void setupProductFilters() {
        chipGroupFilter.removeAllViews();
        addFilterChip("Chờ duyệt", Product.STATUS_PENDING, productFilter, val -> {
            productFilter = val;
            loadProducts();
        });
        addFilterChip("Đang bán", Product.STATUS_SELLING, productFilter, val -> {
            productFilter = val;
            loadProducts();
        });
        addFilterChip("Đã ẩn", Product.STATUS_HIDDEN, productFilter, val -> {
            productFilter = val;
            loadProducts();
        });
        addFilterChip("Tất cả", "", productFilter, val -> {
            productFilter = val;
            loadProducts();
        });
    }

    private void setupReportFilters() {
        chipGroupFilter.removeAllViews();
        addFilterChip("Chờ xử lý", Report.STATUS_PENDING, reportFilter, val -> {
            reportFilter = val;
            loadReports();
        });
        addFilterChip("Đã xử lý", Report.STATUS_RESOLVED, reportFilter, val -> {
            reportFilter = val;
            loadReports();
        });
        addFilterChip("Đã bỏ qua", Report.STATUS_DISMISSED, reportFilter, val -> {
            reportFilter = val;
            loadReports();
        });
        addFilterChip("Tất cả", "", reportFilter, val -> {
            reportFilter = val;
            loadReports();
        });
    }

    private interface OnFilterSelect {
        void onSelect(String value);
    }

    private void addFilterChip(String label, String value, String current, OnFilterSelect onSelect) {
        Chip chip = new Chip(this);
        chip.setText(label);
        chip.setCheckable(true);
        boolean selected = value.equals(current);
        chip.setChecked(selected);
        chip.setCheckedIconVisible(false);

        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        chip.setChipBackgroundColor(new ColorStateList(states, new int[]{
                Color.parseColor("#0F766E"),
                Color.WHITE
        }));
        chip.setTextColor(new ColorStateList(states, new int[]{
                Color.WHITE,
                Color.parseColor("#64748B")
        }));
        chip.setChipStrokeColor(new ColorStateList(states, new int[]{
                Color.parseColor("#0F766E"),
                Color.parseColor("#E2E8F0")
        }));
        chip.setChipStrokeWidth(getResources().getDisplayMetrics().density);

        chip.setOnClickListener(v -> onSelect.onSelect(value));
        chipGroupFilter.addView(chip);
    }

    private void setLoading(boolean loading) {
        pbAdmin.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void loadUsers() {
        setLoading(true);
        adminRepo.getAllUsers(new AdminRepository.Callback<List<AdminUser>>() {
            @Override
            public void onSuccess(List<AdminUser> data) {
                setLoading(false);
                allUsers.clear();
                allUsers.addAll(data);
                filterUsers(etSearch.getText().toString());
            }

            @Override
            public void onError(String message) {
                setLoading(false);
                Toast.makeText(AdminDashboardActivity.this, "Lỗi tải người dùng: " + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void filterUsers(String query) {
        String q = query.trim().toLowerCase(Locale.getDefault());
        visibleUsers.clear();
        for (AdminUser u : allUsers) {
            if (q.isEmpty()
                    || contains(u.getFullName(), q)
                    || contains(u.getEmail(), q)
                    || contains(u.getPhone(), q)) {
                visibleUsers.add(u);
            }
        }
        userAdapter.notifyDataSetChanged();
        tvEmpty.setVisibility(visibleUsers.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private static boolean contains(String source, String q) {
        return source != null && source.toLowerCase(Locale.getDefault()).contains(q);
    }

    private void confirmToggleLock(AdminUser user) {
        float dp = getResources().getDisplayMetrics().density;
        GradientDrawable dialogBg = new GradientDrawable();
        dialogBg.setColor(Color.WHITE);
        dialogBg.setCornerRadius(18 * dp);

        boolean willLock = !user.isLocked();
        if (!willLock) {
            new MaterialAlertDialogBuilder(this)
                    .setBackground(dialogBg)
                    .setTitle("Mở khóa tài khoản")
                    .setMessage("Cho phép " + displayName(user) + " đăng nhập và sử dụng lại ứng dụng?")
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Mở khóa", (d, w) -> doToggleLock(user, false, ""))
                    .show();
            return;
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (20 * dp), (int) (8 * dp), (int) (20 * dp), (int) (4 * dp));

        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(Color.parseColor("#F8FAFC"));
        inputBg.setCornerRadius(10 * dp);
        inputBg.setStroke((int) dp, Color.parseColor("#CBD5E1"));

        EditText etReason = new EditText(this);
        etReason.setBackground(inputBg);
        etReason.setHint("Nhập lý do khóa ");
        etReason.setTextSize(14f);
        etReason.setTextColor(Color.parseColor("#0F172A"));
        etReason.setHintTextColor(Color.parseColor("#94A3B8"));
        etReason.setMinLines(2);
        etReason.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        int pad = (int) (12 * dp);
        etReason.setPadding(pad, pad, pad, pad);
        box.addView(etReason);

        new MaterialAlertDialogBuilder(this)
                .setBackground(dialogBg)
                .setTitle("Khóa tài khoản " + displayName(user))
                .setMessage("Lý do này sẽ hiển thị khi tài khoản cố đăng nhập.")
                .setView(box)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Khóa tài khoản", (d, w) ->
                        doToggleLock(user, true, etReason.getText().toString()))
                .show();
    }

    private void doToggleLock(AdminUser user, boolean lock, String reason) {
        setLoading(true);
        adminRepo.updateUserLockStatus(user.getUid(), lock, reason, new AdminRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void data) {
                Toast.makeText(AdminDashboardActivity.this,
                        lock ? "Đã khóa tài khoản" : "Đã mở khóa tài khoản", Toast.LENGTH_SHORT).show();
                loadUsers();
            }

            @Override
            public void onError(String message) {
                setLoading(false);
                Toast.makeText(AdminDashboardActivity.this, "Lỗi: " + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadProducts() {
        setLoading(true);
        adminRepo.getProductsByStatus(productFilter, new AdminRepository.Callback<List<Product>>() {
            @Override
            public void onSuccess(List<Product> data) {
                setLoading(false);
                products.clear();
                products.addAll(data);
                productAdapter.notifyDataSetChanged();
                tvEmpty.setVisibility(products.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                setLoading(false);
                Toast.makeText(AdminDashboardActivity.this, "Lỗi tải sản phẩm: " + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void updateProductStatus(Product p, String newStatus, String toastMsg) {
        setLoading(true);
        adminRepo.updateProductStatus(p.getId(), newStatus, new AdminRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void data) {
                Toast.makeText(AdminDashboardActivity.this, toastMsg, Toast.LENGTH_SHORT).show();
                boolean wasHidden = Product.STATUS_HIDDEN.equals(p.getStatus());
                String title = Product.STATUS_SELLING.equals(newStatus)
                        ? (wasHidden ? "Tin đăng đã được hiển thị lại" : "Đăng tin thành công")
                        : "Tin đăng đã bị ẩn";
                String body = Product.STATUS_SELLING.equals(newStatus)
                        ? "Sản phẩm \"" + p.getTitle() + "\" đã được Admin duyệt và đang hiển thị trên chợ."
                        : "Sản phẩm \"" + p.getTitle() + "\" đã bị Admin ẩn do vi phạm quy định.";
                String type = Product.STATUS_SELLING.equals(newStatus) ? "product_approved" : "product_hidden";
                sendAdminNotification(p.getSellerId(), type, title, body, p.getId());
                loadProducts();
            }

            @Override
            public void onError(String message) {
                setLoading(false);
                Toast.makeText(AdminDashboardActivity.this, "Lỗi: " + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void sendAdminNotification(String targetUid, String type, String title, String body, String productId) {
        String myUid = FirebaseAuth.getInstance().getUid();
        if (targetUid == null || targetUid.isEmpty() || targetUid.equals(myUid)) return;
        Map<String, Object> n = new HashMap<>();
        n.put("type", type);
        n.put("title", title);
        n.put("body", body);
        n.put("chatId", "");
        n.put("productId", productId != null ? productId : "");
        n.put("fromUid", myUid != null ? myUid : "");
        n.put("read", false);
        n.put("createdAt", FieldValue.serverTimestamp());
        FirebaseFirestore.getInstance()
                .collection("users").document(targetUid)
                .collection("notifications").add(n);
    }
    private void loadReports() {
        setLoading(true);
        reportRepo.getReports(reportFilter, new ReportRepository.Callback<List<Report>>() {
            @Override
            public void onSuccess(List<Report> data) {
                setLoading(false);
                reports.clear();
                reports.addAll(data);
                reportAdapter.notifyDataSetChanged();
                tvEmpty.setVisibility(reports.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
                setLoading(false);
                Toast.makeText(AdminDashboardActivity.this, "Lỗi tải báo cáo: " + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showHandleReportDialog(Report r) {
        float dp = getResources().getDisplayMetrics().density;
        GradientDrawable dialogBg = new GradientDrawable();
        dialogBg.setColor(Color.parseColor("#F8FAFC"));
        dialogBg.setCornerRadius(18 * dp);

        TextView titleView = new TextView(this);
        titleView.setText("Xử lý báo cáo");
        titleView.setTextSize(17f);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setTextColor(Color.parseColor("#0F172A"));
        titleView.setPadding((int) (24 * dp), (int) (20 * dp), (int) (24 * dp), (int) (10 * dp));

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding((int) (24 * dp), (int) (4 * dp), (int) (24 * dp), (int) (8 * dp));

        AlertDialog[] holder = new AlertDialog[1];

        if (Report.TARGET_PRODUCT.equals(r.getTargetType()) && r.getTargetId() != null) {
            container.addView(buildActionRow("Ẩn sản phẩm vi phạm", "#111827", dp, () -> {
                if (holder[0] != null) holder[0].dismiss();
                adminRepo.updateProductStatus(r.getTargetId(), Product.STATUS_HIDDEN,
                        new AdminRepository.Callback<Void>() {
                            @Override public void onSuccess(Void data) {
                                sendAdminNotification(r.getTargetOwnerId(), "product_hidden",
                                        "Tin đăng đã bị ẩn",
                                        "Sản phẩm \"" + r.getTargetTitle() + "\" đã bị ẩn sau khi xem xét báo cáo.",
                                        r.getTargetId());
                                markReport(r, Report.STATUS_RESOLVED, "Đã ẩn sản phẩm và xử lý báo cáo");
                            }
                            @Override public void onError(String message) {
                                Toast.makeText(AdminDashboardActivity.this, "Lỗi: " + message, Toast.LENGTH_LONG).show();
                            }
                        });
            }));
        }

        if (r.getTargetOwnerId() != null && !r.getTargetOwnerId().isEmpty()) {
            container.addView(buildActionRow("Khóa tài khoản người bị báo cáo", "#111827", dp, () -> {
                if (holder[0] != null) holder[0].dismiss();
                adminRepo.updateUserLockStatus(r.getTargetOwnerId(), true, r.getReason(),
                        new AdminRepository.Callback<Void>() {
                            @Override public void onSuccess(Void data) {
                                markReport(r, Report.STATUS_RESOLVED, "Đã khóa tài khoản và xử lý báo cáo");
                            }
                            @Override public void onError(String message) {
                                Toast.makeText(AdminDashboardActivity.this, "Lỗi: " + message, Toast.LENGTH_LONG).show();
                            }
                        });
            }));
        }

        container.addView(buildActionRow("Bỏ qua (Không vi phạm)", "#111827", dp, () -> {
            if (holder[0] != null) holder[0].dismiss();
            markReport(r, Report.STATUS_DISMISSED, "Đã bỏ qua báo cáo");
        }));

        holder[0] = new MaterialAlertDialogBuilder(this)
                .setBackground(dialogBg)
                .setCustomTitle(titleView)
                .setView(container)
                .setNegativeButton("Đóng", null)
                .create();
        holder[0].show();
    }

    private TextView buildActionRow(String text, String colorHex, float dp, Runnable onClick) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(12 * dp);
        bg.setStroke((int) dp, Color.parseColor("#E2E8F0"));

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(14f);
        tv.setTextColor(Color.parseColor(colorHex));
        tv.setBackground(bg);
        int padH = (int) (14 * dp);
        int padV = (int) (12 * dp);
        tv.setPadding(padH, padV, padH, padV);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = (int) (8 * dp);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(v -> onClick.run());
        return tv;
    }

    private void markReport(Report r, String status, String msg) {
        reportRepo.updateReportStatus(r.getId(), status, new ReportRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void data) {
                Toast.makeText(AdminDashboardActivity.this, msg, Toast.LENGTH_SHORT).show();
                loadReports();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(AdminDashboardActivity.this, "Lỗi: " + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private static String displayName(AdminUser u) {
        return (u.getFullName() != null && !u.getFullName().isEmpty()) ? u.getFullName() : u.getUid();
    }
}