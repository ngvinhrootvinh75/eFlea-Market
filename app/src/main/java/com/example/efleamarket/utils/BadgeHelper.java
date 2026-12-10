package com.example.efleamarket.utils;

import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.example.efleamarket.R;
import com.example.efleamarket.repositories.NotificationRepository;
import com.google.firebase.firestore.ListenerRegistration;

public final class BadgeHelper {
    private BadgeHelper() {}

    public static void bind(AppCompatActivity activity) {
        TextView messages = activity.findViewById(R.id.tvBadgeMessages);
        TextView bell = activity.findViewById(R.id.tvBadgeBell);
        prepare(messages);
        prepare(bell);
        NotificationRepository repo = NotificationRepository.getInstance();

        activity.getLifecycle().addObserver(new DefaultLifecycleObserver() {
            private ListenerRegistration msgReg, bellReg;

            @Override public void onStart(@NonNull LifecycleOwner owner) {
                if (messages != null) msgReg = repo.listenUnreadMessages(callback(messages));
                if (bell != null) bellReg = repo.listenUnreadNotifications(callback(bell));
            }

            @Override public void onStop(@NonNull LifecycleOwner owner) {
                if (msgReg != null) { msgReg.remove(); msgReg = null; }
                if (bellReg != null) { bellReg.remove(); bellReg = null; }
            }
        });
    }

    private static void prepare(TextView badge) {
        if (badge == null) return;
        float d = badge.getResources().getDisplayMetrics().density;

        badge.setIncludeFontPadding(false);
        badge.setGravity(Gravity.CENTER);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setMaxLines(1);
        badge.setMinWidth((int) (18 * d));
        badge.setMinHeight((int) (18 * d));
        badge.setPadding((int) (4 * d), 0, (int) (4 * d), 0);

        ViewGroup.LayoutParams lp = badge.getLayoutParams();
        if (lp != null) {
            lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.height = (int) (18 * d);
            badge.setLayoutParams(lp);
        }

        ViewParent p = badge.getParent();
        int depth = 0;
        while (p instanceof ViewGroup && depth < 5) {
            ViewGroup g = (ViewGroup) p;
            g.setClipChildren(false);
            g.setClipToPadding(false);
            p = g.getParent();
            depth++;
        }
    }

    private static NotificationRepository.Callback<Integer> callback(TextView badge) {
        return new NotificationRepository.Callback<Integer>() {
            @Override public void onSuccess(Integer n) { show(badge, n == null ? 0 : n); }
            @Override public void onError(String message) { show(badge, 0); }
        };
    }

    private static void show(TextView badge, int n) {
        badge.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
        badge.setText(n > 99 ? "99+" : String.valueOf(n));
    }
}