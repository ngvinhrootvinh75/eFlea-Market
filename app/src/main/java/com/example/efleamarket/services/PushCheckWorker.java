package com.example.efleamarket.services;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.efleamarket.EFleaApp;
import com.example.efleamarket.repositories.PushRepository;
import com.example.efleamarket.utils.PushNotifier;
import com.google.firebase.auth.FirebaseAuth;

public class PushCheckWorker extends Worker {

    public PushCheckWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return Result.success();
        boolean show = EFleaApp.isInBackground();
        PushRepository repo = PushRepository.getInstance();
        try {
            PushNotifier.handleNotifications(getApplicationContext(), repo.fetchUnreadNotificationsSync(), show);
            PushNotifier.handleChats(getApplicationContext(), uid, repo.fetchMyChatsSync(), show);
        } catch (Exception ignored) { }
        return Result.success();
    }
}