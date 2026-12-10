package com.example.efleamarket.utils;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.efleamarket.MainActivity;
import com.example.efleamarket.R;
import com.example.efleamarket.activities.ChatActivity;
import com.example.efleamarket.activities.ProductDetailActivity;

public final class NotificationHelper {
    public static final String CH_MESSAGES = "messages";
    public static final String CH_TRANSACTIONS = "transactions";

    private NotificationHelper() {}

    public static void createChannels(Context ctx) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null) return;
        nm.createNotificationChannel(new NotificationChannel(CH_MESSAGES, "Tin nhắn", NotificationManager.IMPORTANCE_HIGH));
        nm.createNotificationChannel(new NotificationChannel(CH_TRANSACTIONS, "Giao dịch", NotificationManager.IMPORTANCE_HIGH));
    }

    public static boolean canPost(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        return NotificationManagerCompat.from(ctx).areNotificationsEnabled();
    }

    public static void show(Context ctx, String channel, String key, String title, String body, String chatId) {
        show(ctx, channel, key, title, body, chatId, null);
    }

    public static void show(Context ctx, String channel, String key, String title, String body,
                            String chatId, String productId) {
        if (!canPost(ctx)) return;
        Intent intent;
        if (productId != null && !productId.isEmpty()) {
            intent = new Intent(ctx, ProductDetailActivity.class)
                    .putExtra(ProductDetailActivity.EXTRA_PRODUCT_ID, productId);
        } else if (chatId != null && !chatId.isEmpty()) {
            intent = new Intent(ctx, ChatActivity.class).putExtra(ChatActivity.EXTRA_CHAT_ID, chatId);
        } else {
            intent = new Intent(ctx, MainActivity.class);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, key.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, channel)
                .setSmallIcon(R.drawable.ic_shopping_cart)
                .setColor(0xFF0F766E)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi);
        try {
            NotificationManagerCompat.from(ctx).notify(key.hashCode(), b.build());
        } catch (SecurityException ignored) { }
    }
}