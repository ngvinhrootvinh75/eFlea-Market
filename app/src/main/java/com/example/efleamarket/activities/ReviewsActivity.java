package com.example.efleamarket.activities;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.efleamarket.R;
import com.example.efleamarket.models.Review;
import com.example.efleamarket.repositories.ReviewRepository;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

public class ReviewsActivity extends AppCompatActivity {

    public static final String EXTRA_UID = "uid";
    private static final int LIMIT = 50;

    public static void start(Context ctx, String uid) {
        ctx.startActivity(new Intent(ctx, ReviewsActivity.class).putExtra(EXTRA_UID, uid));
    }

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
    private TextView tvAvg, tvTotal, tvEmpty, tvTitle;
    private ProgressBar pb;
    private LinearLayout layoutReviews;
    private String uid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.reviews);
        applyInsets();

        uid = getIntent().getStringExtra(EXTRA_UID);
        if (uid == null || uid.isEmpty()) { finish(); return; }

        tvAvg = findViewById(R.id.tvAvg);
        tvTotal = findViewById(R.id.tvTotal);
        tvEmpty = findViewById(R.id.tvEmptyReviews);
        tvTitle = findViewById(R.id.tvReviewsTitle);
        pb = findViewById(R.id.pbReviews);
        layoutReviews = findViewById(R.id.layoutReviews);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        loadSummary();
        loadReviews();
    }

    private void applyInsets() {
        View root = findViewById(R.id.rootReviews);
        View header = findViewById(R.id.layoutHeader);
        final int headerTop = header.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, 0, bars.right, bars.bottom);
            header.setPadding(header.getPaddingLeft(), headerTop + bars.top,
                    header.getPaddingRight(), header.getPaddingBottom());
            return insets;
        });
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
    }

    private void loadSummary() {
        db.collection("users").document(uid).get().addOnSuccessListener(doc -> {
            if (isFinishing() || isDestroyed()) return;
            String name = doc.getString("fullName");
            if (name != null && !name.trim().isEmpty()) tvTitle.setText("Đánh giá về " + name);
            Number sum = (Number) doc.get("ratingSum");
            Number count = (Number) doc.get("ratingCount");
            long total = count != null ? count.longValue() : 0;
            double avg = total > 0 && sum != null ? sum.doubleValue() / total : 0;
            tvAvg.setText(total > 0 ? String.format(Locale.getDefault(), "★ %.1f", avg) : "★ -");
            tvTotal.setText(total > 0 ? total + " đánh giá từ người mua" : "Chưa có đánh giá");
        });
    }

    private void loadReviews() {
        pb.setVisibility(View.VISIBLE);
        ReviewRepository.getInstance().loadUserReviews(uid, LIMIT, new ReviewRepository.Callback<List<Review>>() {
            @Override public void onSuccess(List<Review> list) {
                if (isFinishing() || isDestroyed()) return;
                pb.setVisibility(View.GONE);
                layoutReviews.removeAllViews();
                tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                for (Review r : list) layoutReviews.addView(buildItem(r));
            }
            @Override public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                pb.setVisibility(View.GONE);
                tvEmpty.setText("Không tải được đánh giá");
                tvEmpty.setVisibility(View.VISIBLE);
            }
        });
    }

    private View buildItem(Review r) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(14);
        box.setPadding(pad, pad, pad, pad);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFFFFFFF);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), 0xFFE2E8F0);
        box.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        box.setLayoutParams(lp);

        TextView tvName = text(14, 0xFF0F172A, true);
        String date = r.getCreatedAt() == null ? "" : "  ·  " + dateFormat.format(r.getCreatedAt());
        tvName.setText("Người mua" + date);
        box.addView(tvName);
        loadReviewerName(r.getReviewerId(), tvName, date);

        TextView tvStars = text(16, 0xFFD97706, true);
        tvStars.setText(r.getStars());
        tvStars.setPadding(0, dp(4), 0, 0);
        box.addView(tvStars);

        if (r.getProductTitle() != null && !r.getProductTitle().isEmpty()) {
            TextView tvProduct = text(12, 0xFF64748B, false);
            tvProduct.setText("Sản phẩm: " + r.getProductTitle());
            tvProduct.setPadding(0, dp(2), 0, 0);
            box.addView(tvProduct);
        }

        if (r.hasComment()) {
            TextView tvComment = text(14, 0xFF334155, false);
            tvComment.setText(r.getComment());
            tvComment.setPadding(0, dp(6), 0, 0);
            box.addView(tvComment);
        }

        if (r.hasReply()) {
            TextView tvReply = text(13, 0xFF0F766E, false);
            tvReply.setText("Phản hồi của người bán:\n" + r.getReply());
            int rp = dp(10);
            tvReply.setPadding(rp, rp, rp, rp);
            GradientDrawable rbg = new GradientDrawable();
            rbg.setColor(0xFFECF7F4);
            rbg.setCornerRadius(dp(10));
            tvReply.setBackground(rbg);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = dp(8);
            tvReply.setLayoutParams(rlp);
            box.addView(tvReply);
        }
        return box;
    }

    private void loadReviewerName(String reviewerId, TextView tv, String date) {
        if (reviewerId == null) return;
        db.collection("users").document(reviewerId).get().addOnSuccessListener(doc -> {
            if (isFinishing() || isDestroyed()) return;
            String name = doc.getString("fullName");
            if (name != null && !name.trim().isEmpty()) tv.setText(name + date);
        });
    }

    private TextView text(int sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        tv.setLineSpacing(dp(2), 1f);
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        return tv;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}