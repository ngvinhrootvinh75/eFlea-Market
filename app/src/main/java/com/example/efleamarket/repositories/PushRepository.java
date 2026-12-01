package com.example.efleamarket.repositories;

import com.example.efleamarket.models.AppNotification;
import com.example.efleamarket.models.Chat;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class PushRepository {

    public interface Callback<T> {
        void onSuccess(T data);
        void onError(String message);
    }

    private static PushRepository instance;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    private PushRepository() {}

    public static synchronized PushRepository getInstance() {
        if (instance == null) instance = new PushRepository();
        return instance;
    }

    private String myUid() { return FirebaseAuth.getInstance().getUid(); }

    public void saveCurrentToken() {
        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(this::saveToken);
    }

    public void saveToken(String token) {
        String uid = myUid();
        if (uid == null || token == null) return;
        android.util.Log.d("FCM", "token=" + token);
        Map<String, Object> m = new HashMap<>();
        m.put("token", token);
        m.put("updatedAt", FieldValue.serverTimestamp());
        db.collection("users").document(uid).collection("private").document("fcm").set(m);
    }

    public ListenerRegistration listenUnreadNotifications(Callback<List<AppNotification>> cb) {
        String uid = myUid();
        if (uid == null) return null;
        return db.collection("users").document(uid).collection("notifications")
                .whereEqualTo("read", false)
                .addSnapshotListener((snap, e) -> {
                    if (e != null || snap == null) return;
                    cb.onSuccess(toNotifications(snap));
                });
    }

    public ListenerRegistration listenMyChats(String uid, Callback<List<Chat>> cb) {
        return db.collection("chats").whereArrayContains("participants", uid)
                .addSnapshotListener((snap, e) -> {
                    if (e != null || snap == null) return;
                    cb.onSuccess(toChats(snap));
                });
    }

    public List<AppNotification> fetchUnreadNotificationsSync() throws Exception {
        String uid = myUid();
        if (uid == null) return new ArrayList<>();
        QuerySnapshot snap = Tasks.await(db.collection("users").document(uid).collection("notifications")
                .whereEqualTo("read", false).get(), 20, TimeUnit.SECONDS);
        return toNotifications(snap);
    }

    public List<Chat> fetchMyChatsSync() throws Exception {
        String uid = myUid();
        if (uid == null) return new ArrayList<>();
        QuerySnapshot snap = Tasks.await(db.collection("chats")
                .whereArrayContains("participants", uid).get(), 20, TimeUnit.SECONDS);
        return toChats(snap);
    }

    private static List<AppNotification> toNotifications(QuerySnapshot snap) {
        List<AppNotification> list = new ArrayList<>();
        for (DocumentSnapshot d : snap.getDocuments()) {
            AppNotification n = d.toObject(AppNotification.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
            if (n != null) list.add(n);
        }
        return list;
    }

    private static List<Chat> toChats(QuerySnapshot snap) {
        List<Chat> list = new ArrayList<>();
        for (DocumentSnapshot d : snap.getDocuments()) {
            Chat c = d.toObject(Chat.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
            if (c != null) list.add(c);
        }
        return list;
    }
}