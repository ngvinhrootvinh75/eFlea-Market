package com.example.efleamarket.services;

import androidx.annotation.NonNull;

import com.example.efleamarket.repositories.PushRepository;
import com.example.efleamarket.utils.NotificationHelper;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

public class EFleaMessagingService extends FirebaseMessagingService {

    @Override
    public void onNewToken(@NonNull String token) {
        PushRepository.getInstance().saveToken(token);
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage message) {
        String title = message.getNotification() != null ? message.getNotification().getTitle() : message.getData().get("title");
        String body = message.getNotification() != null ? message.getNotification().getBody() : message.getData().get("body");
        String chatId = message.getData().get("chatId");
        String type = message.getData().get("type");
        String channel = "message".equals(type) ? NotificationHelper.CH_MESSAGES : NotificationHelper.CH_TRANSACTIONS;
        NotificationHelper.show(this, channel, "fcm" + System.currentTimeMillis(),
                title == null ? "eFleaMarket" : title, body == null ? "" : body, chatId);
    }
}