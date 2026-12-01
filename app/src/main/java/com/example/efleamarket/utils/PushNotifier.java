package com.example.efleamarket.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.efleamarket.models.AppNotification;
import com.example.efleamarket.models.Chat;

import java.util.List;

public final class PushNotifier {
    private static final String PREFS = "push_notifier";
    private static final String KEY_NOTIF = "lastNotif";
    private static final String KEY_MSG = "lastMsg";

    private PushNotifier() {}

    public static synchronized void handleNotifications(Context ctx, List<AppNotification> list, boolean show) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long last = p.getLong(KEY_NOTIF, 0);
        if (last == 0) { p.edit().putLong(KEY_NOTIF, System.currentTimeMillis()).apply(); return; }
        long max = last;
        if (list != null) {
            for (AppNotification n : list) {
                if (n.getCreatedAt() == null) continue;
                long t = n.getCreatedAt().getTime();
                if (t <= last) continue;
                if (show) {
                    NotificationHelper.show(ctx, NotificationHelper.CH_TRANSACTIONS, "n" + n.getId(),
                            n.getTitle(), n.getBody(), n.getChatId());
                }
                max = Math.max(max, t);
            }
        }
        if (max > last) p.edit().putLong(KEY_NOTIF, max).apply();
    }

    public static synchronized void handleChats(Context ctx, String uid, List<Chat> chats, boolean show) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long last = p.getLong(KEY_MSG, 0);
        if (last == 0) { p.edit().putLong(KEY_MSG, System.currentTimeMillis()).apply(); return; }
        long max = last;
        if (chats != null) {
            for (Chat c : chats) {
                if (c.getUpdatedAt() == null || c.getUnreadFor(uid) <= 0) continue;
                if (uid.equals(c.getLastSenderId())) continue;
                long t = c.getUpdatedAt().getTime();
                if (t <= last) continue;
                if (show) {
                    int unread = c.getUnreadFor(uid);
                    String title = "Tin nhắn mới từ " + c.getOtherName(uid) + (unread > 1 ? " (" + unread + ")" : "");
                    String body = (c.getProductTitle() == null ? "" : c.getProductTitle() + ": ") + c.getLastMessage();
                    NotificationHelper.show(ctx, NotificationHelper.CH_MESSAGES, "c" + c.getId(), title, body, c.getId());
                }
                max = Math.max(max, t);
            }
        }
        if (max > last) p.edit().putLong(KEY_MSG, max).apply();
    }
}