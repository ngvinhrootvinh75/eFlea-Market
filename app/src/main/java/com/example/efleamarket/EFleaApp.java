package com.example.efleamarket;

import android.app.Application;

import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ProcessLifecycleOwner;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.example.efleamarket.models.AppNotification;
import com.example.efleamarket.models.Chat;
import com.example.efleamarket.repositories.PushRepository;
import com.example.efleamarket.services.PushCheckWorker;
import com.example.efleamarket.utils.NotificationHelper;
import com.example.efleamarket.utils.PushNotifier;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

public class EFleaApp extends Application {
    private ListenerRegistration notifReg, chatReg;
    private String boundUid;

    public static boolean isInBackground() {
        return !ProcessLifecycleOwner.get().getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationHelper.createChannels(this);
        schedulePeriodicCheck();
        FirebaseAuth.getInstance().addAuthStateListener(auth -> bind(auth.getUid()));
    }

    private void schedulePeriodicCheck() {
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(PushCheckWorker.class, 15, TimeUnit.MINUTES)
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build();
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("push-check", ExistingPeriodicWorkPolicy.KEEP, req);
    }

    private void bind(String uid) {
        if (Objects.equals(uid, boundUid)) return;
        if (notifReg != null) { notifReg.remove(); notifReg = null; }
        if (chatReg != null) { chatReg.remove(); chatReg = null; }
        boundUid = uid;
        if (uid == null) return;

        PushRepository repo = PushRepository.getInstance();
        repo.saveCurrentToken();
        notifReg = repo.listenUnreadNotifications(new PushRepository.Callback<List<AppNotification>>() {
            @Override public void onSuccess(List<AppNotification> list) {
                PushNotifier.handleNotifications(EFleaApp.this, list, isInBackground());
            }
            @Override public void onError(String message) { }
        });
        chatReg = repo.listenMyChats(uid, new PushRepository.Callback<List<Chat>>() {
            @Override public void onSuccess(List<Chat> list) {
                PushNotifier.handleChats(EFleaApp.this, uid, list, isInBackground());
            }
            @Override public void onError(String message) { }
        });
    }
}