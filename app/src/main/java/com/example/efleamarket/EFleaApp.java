package com.example.efleamarket;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ProcessLifecycleOwner;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.example.efleamarket.activities.Login;
import com.example.efleamarket.models.AppNotification;
import com.example.efleamarket.models.Chat;
import com.example.efleamarket.repositories.PushRepository;
import com.example.efleamarket.services.PushCheckWorker;
import com.example.efleamarket.utils.NotificationHelper;
import com.example.efleamarket.utils.PushNotifier;
import com.facebook.login.LoginManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

public class EFleaApp extends Application {
    private ListenerRegistration notifReg, chatReg, userLockReg;
    private String boundUid;
    private Activity currentActivity;

    public static boolean isInBackground() {
        return !ProcessLifecycleOwner.get().getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationHelper.createChannels(this);
        schedulePeriodicCheck();
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityResumed(Activity a) { currentActivity = a; }
            @Override public void onActivityPaused(Activity a) { if (currentActivity == a) currentActivity = null; }
            @Override public void onActivityCreated(Activity a, Bundle b) {}
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityStopped(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            @Override public void onActivityDestroyed(Activity a) {}
        });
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
        if (userLockReg != null) { userLockReg.remove(); userLockReg = null; }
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
        userLockReg = FirebaseFirestore.getInstance()
                .collection("users").document(uid)
                .addSnapshotListener((doc, err) -> {
                    if (err != null || doc == null || !doc.exists()) return;
                    if ("locked".equals(doc.getString("status"))) {
                        if (currentActivity instanceof Login) return;
                        String reason = doc.getString("lockReason");
                        String msg = (reason != null && !reason.trim().isEmpty())
                                ? "Tài khoản đã bị khóa. Lý do: " + reason
                                : "Tài khoản của bạn đã bị khóa bởi quản trị viên.";
                        Toast.makeText(EFleaApp.this, msg, Toast.LENGTH_LONG).show();
                        FirebaseAuth.getInstance().signOut();
                        LoginManager.getInstance().logOut();
                        Intent i = new Intent(EFleaApp.this, Login.class);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(i);
                    }
                });
    }
}