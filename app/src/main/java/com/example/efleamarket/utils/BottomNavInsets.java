package com.example.efleamarket.utils;

import android.view.View;
import android.view.ViewGroup;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.List;

/**
 * Thanh điều hướng dưới cùng khi app chạy tràn viền (edge-to-edge).
 *
 * Kéo dài nền của thanh xuống dưới vạch điều hướng của hệ thống, các nút vẫn nằm phía trên vạch
 * (thay vì đẩy cả màn hình lên, làm lộ nội dung bên dưới thanh).
 * Các view cùng cấp đang chừa chỗ cho thanh (có marginBottom) được cộng thêm khoảng tương ứng.
 */
public final class BottomNavInsets {

    private BottomNavInsets() {}

    public static void apply(View navContainer) {
        if (navContainer == null) return;

        final int navHeight = navContainer.getLayoutParams().height; // > 0 nếu cao cố định (vd 60dp)
        final int navPaddingBottom = navContainer.getPaddingBottom();

        // Ghi nhớ marginBottom ban đầu của các view cùng cấp đang chừa chỗ cho thanh
        final List<View> siblings = new ArrayList<>();
        final List<Integer> baseMargins = new ArrayList<>();
        if (navContainer.getParent() instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) navContainer.getParent();
            for (int i = 0; i < parent.getChildCount(); i++) {
                View child = parent.getChildAt(i);
                if (child == navContainer) continue;
                ViewGroup.LayoutParams lp = child.getLayoutParams();
                if (lp instanceof ViewGroup.MarginLayoutParams
                        && ((ViewGroup.MarginLayoutParams) lp).bottomMargin > 0) {
                    siblings.add(child);
                    baseMargins.add(((ViewGroup.MarginLayoutParams) lp).bottomMargin);
                }
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(navContainer, (v, insets) -> {
            int bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;

            if (navHeight > 0) {
                ViewGroup.LayoutParams lp = v.getLayoutParams();
                lp.height = navHeight + bottom;
                v.setLayoutParams(lp);
            }
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(),
                    navPaddingBottom + bottom);

            for (int i = 0; i < siblings.size(); i++) {
                View s = siblings.get(i);
                ViewGroup.MarginLayoutParams m = (ViewGroup.MarginLayoutParams) s.getLayoutParams();
                m.bottomMargin = baseMargins.get(i) + bottom;
                s.setLayoutParams(m);
            }
            return insets;
        });
    }
}
