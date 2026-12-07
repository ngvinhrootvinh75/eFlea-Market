package com.example.efleamarket.utils;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.widget.CompoundButtonCompat;

import com.example.efleamarket.repositories.ReportRepository;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class ReportDialogHelper {

    private static final String[] PRODUCT_REASONS = {
            "Hàng giả / hàng nhái",
            "Lừa đảo / thông tin sai sự thật",
            "Sản phẩm bị cấm",
            "Hình ảnh / nội dung phản cảm",
            "Spam / giá ảo",
            "Lý do khác"
    };

    private static final String[] USER_REASONS = {
            "Lừa đảo / gian lận giao dịch",
            "Bùng kèo / không hợp tác",
            "Ngôn từ xúc phạm / quấy rối",
            "Đăng tin spam / vi phạm nhiều lần",
            "Lý do khác"
    };

    private ReportDialogHelper() {}

    public static void show(Context context, String targetType, String targetId,
                            String targetOwnerId, String targetTitle) {
        String[] reasons = "user".equals(targetType) ? USER_REASONS : PRODUCT_REASONS;
        final int[] selected = {0};
        float dp = context.getResources().getDisplayMetrics().density;

        GradientDrawable dialogBg = new GradientDrawable();
        dialogBg.setColor(Color.parseColor("#F8FAFC"));
        dialogBg.setCornerRadius(18 * dp);

        TextView titleView = new TextView(context);
        titleView.setText("Báo cáo vi phạm");
        titleView.setTextSize(20f);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setTextColor(Color.parseColor("#0F172A"));
        titleView.setPadding((int) (22 * dp), (int) (20 * dp), (int) (22 * dp), (int) (8 * dp));

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding((int) (20 * dp), (int) (4 * dp), (int) (20 * dp), (int) (4 * dp));

        ColorStateList radioTint = new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{Color.parseColor("#0F766E"), Color.parseColor("#64748B")}
        );

        RadioGroup rg = new RadioGroup(context);
        rg.setOrientation(RadioGroup.VERTICAL);
        int firstId = -1;
        for (int i = 0; i < reasons.length; i++) {
            RadioButton rb = new RadioButton(context);
            int id = View.generateViewId();
            if (i == 0) {
                firstId = id;
            }
            rb.setId(id);
            rb.setText(reasons[i]);
            rb.setTextSize(14f);
            rb.setTextColor(Color.parseColor("#1E293B"));
            // Dùng CompoundButtonCompat để ép màu tint xanh primary chính xác cho RadioButton
            CompoundButtonCompat.setButtonTintList(rb, radioTint);
            rb.setPadding((int) (8 * dp), (int) (6 * dp), 0, (int) (6 * dp));
            rg.addView(rb);
        }
        if (firstId != -1) {
            rg.check(firstId);
        }
        rg.setOnCheckedChangeListener((group, checkedId) -> {
            for (int i = 0; i < rg.getChildCount(); i++) {
                View child = rg.getChildAt(i);
                if (child.getId() == checkedId) {
                    selected[0] = i;
                    break;
                }
            }
        });
        container.addView(rg);

        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(Color.WHITE);
        inputBg.setCornerRadius(10 * dp);
        inputBg.setStroke((int) dp, Color.parseColor("#CBD5E1"));

        EditText etNote = new EditText(context);
        etNote.setBackground(inputBg);
        etNote.setHint("Ghi chú thêm (không bắt buộc)");
        etNote.setTextSize(14f);
        etNote.setTextColor(Color.parseColor("#0F172A"));
        etNote.setHintTextColor(Color.parseColor("#94A3B8"));
        etNote.setMinLines(2);
        etNote.setGravity(Gravity.TOP | Gravity.START);
        int pad = (int) (12 * dp);
        etNote.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        etLp.topMargin = (int) (10 * dp);
        etNote.setLayoutParams(etLp);
        container.addView(etNote);

        new MaterialAlertDialogBuilder(context)
                .setBackground(dialogBg)
                .setCustomTitle(titleView)
                .setView(container)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Gửi báo cáo", (d, w) -> {
                    String reason = reasons[selected[0]];
                    String note = etNote.getText().toString().trim();
                    ReportRepository.getInstance().submitReport(
                            targetType, targetId, targetOwnerId, targetTitle, reason, note,
                            new ReportRepository.Callback<Void>() {
                                @Override
                                public void onSuccess(Void data) {
                                    Toast.makeText(context, "Đã gửi báo cáo đến Admin", Toast.LENGTH_SHORT).show();
                                }

                                @Override
                                public void onError(String message) {
                                    Toast.makeText(context, "Gửi báo cáo thất bại: " + message, Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .show();
    }
}