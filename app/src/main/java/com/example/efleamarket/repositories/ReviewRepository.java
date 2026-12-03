package com.example.efleamarket.repositories;

import com.example.efleamarket.models.Message;
import com.example.efleamarket.models.Review;
import com.example.efleamarket.models.Transaction;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReviewRepository {

    public interface Callback<T> {
        void onSuccess(T data);
        void onError(String message);
    }

    private static final String COL_REVIEWS = "reviews";
    private static final String COL_USERS = "users";
    private static final String COL_CHATS = "chats";
    private static final String COL_MESSAGES = "messages";
    private static final String COL_NOTIFICATIONS = "notifications";
    public static final int MAX_COMMENT = 300;

    private static ReviewRepository instance;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    private ReviewRepository() {}

    public static synchronized ReviewRepository getInstance() {
        if (instance == null) instance = new ReviewRepository();
        return instance;
    }

    public ListenerRegistration listenReview(String transactionId, Callback<Review> cb) {
        return db.collection(COL_REVIEWS).document(transactionId)
                .addSnapshotListener((snap, e) -> {
                    if (e != null) {
                        if (FirebaseAuth.getInstance().getCurrentUser() != null) cb.onError(e.getMessage());
                        return;
                    }
                    cb.onSuccess(snap != null && snap.exists()
                            ? snap.toObject(Review.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            : null);
                });
    }

    public void loadUserReviews(String uid, int limit, Callback<List<Review>> cb) {
        db.collection(COL_REVIEWS)
                .whereEqualTo("revieweeId", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .addOnSuccessListener(snap -> {
                    List<Review> list = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Review r = d.toObject(Review.class);
                        if (r != null) list.add(r);
                    }
                    cb.onSuccess(list);
                })
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }

    public void submit(Transaction t, int rating, String rawComment, Callback<Void> cb) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) { cb.onError("Bạn chưa đăng nhập"); return; }
        if (t == null || t.getId() == null || !Transaction.STATUS_COMPLETED.equals(t.getStatus())) {
            cb.onError("Chỉ đánh giá được sau khi giao dịch hoàn tất");
            return;
        }
        if (!t.isBuyer(uid)) { cb.onError("Chỉ người mua được đánh giá"); return; }
        if (rating < 1 || rating > 5) { cb.onError("Vui lòng chọn số sao"); return; }

        String comment = cut(rawComment == null ? "" : rawComment.trim(), MAX_COMMENT);
        String seller = t.getSellerId();
        String id = t.getId();
        String title = cut(t.getProductTitle() == null ? "" : t.getProductTitle(), 200);

        DocumentReference reviewRef = db.collection(COL_REVIEWS).document(id);
        DocumentReference userRef = db.collection(COL_USERS).document(seller);
        DocumentReference chatRef = db.collection(COL_CHATS).document(id);
        DocumentReference msgRef = chatRef.collection(COL_MESSAGES).document();
        DocumentReference notifRef = userRef.collection(COL_NOTIFICATIONS).document();

        Map<String, Object> review = new HashMap<>();
        review.put("transactionId", id);
        review.put("productId", t.getProductId());
        review.put("productTitle", title);
        review.put("reviewerId", uid);
        review.put("revieweeId", seller);
        review.put("rating", (long) rating);
        review.put("comment", comment);
        review.put("createdAt", FieldValue.serverTimestamp());

        String text = cut("Người mua đã đánh giá " + rating + " sao"
                + (comment.isEmpty() ? "" : "\n" + comment), 1000);

        Map<String, Object> msg = message(uid, text);
        Map<String, Object> chatUpd = chatUpdate(uid, seller, text);
        Map<String, Object> notif = notification(uid, id, "Đánh giá mới: " + title, text);

        db.runTransaction(tr -> {
                    DocumentSnapshot existing = tr.get(reviewRef);
                    if (existing.exists()) {
                        throw new FirebaseFirestoreException("Bạn đã đánh giá giao dịch này",
                                FirebaseFirestoreException.Code.ALREADY_EXISTS);
                    }
                    DocumentSnapshot u = tr.get(userRef);
                    long count = num(u.get("ratingCount"));
                    long sum = num(u.get("ratingSum"));

                    Map<String, Object> userUpd = new HashMap<>();
                    userUpd.put("ratingCount", count + 1);
                    userUpd.put("ratingSum", sum + rating);
                    userUpd.put("lastReviewId", id);

                    tr.set(reviewRef, review);
                    tr.update(userRef, userUpd);
                    tr.set(msgRef, msg);
                    tr.update(chatRef, chatUpd);
                    tr.set(notifRef, notif);
                    return null;
                })
                .addOnSuccessListener(v -> cb.onSuccess(null))
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }

    public void reply(Transaction t, Review r, String rawReply, Callback<Void> cb) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) { cb.onError("Bạn chưa đăng nhập"); return; }
        if (t == null || r == null || !t.isSeller(uid)) { cb.onError("Chỉ người bán được phản hồi đánh giá"); return; }
        if (r.hasReply()) { cb.onError("Bạn đã phản hồi đánh giá này"); return; }
        String reply = cut(rawReply == null ? "" : rawReply.trim(), MAX_COMMENT);
        if (reply.isEmpty()) { cb.onError("Vui lòng nhập nội dung phản hồi"); return; }

        String buyer = t.getBuyerId();
        String id = t.getId();
        String title = t.getProductTitle() == null ? "" : t.getProductTitle();

        DocumentReference reviewRef = db.collection(COL_REVIEWS).document(id);
        DocumentReference chatRef = db.collection(COL_CHATS).document(id);
        DocumentReference msgRef = chatRef.collection(COL_MESSAGES).document();
        DocumentReference notifRef = db.collection(COL_USERS).document(buyer)
                .collection(COL_NOTIFICATIONS).document();

        Map<String, Object> upd = new HashMap<>();
        upd.put("reply", reply);
        upd.put("repliedAt", FieldValue.serverTimestamp());

        String text = cut("Người bán đã phản hồi đánh giá:\n" + reply, 1000);

        WriteBatch batch = db.batch();
        batch.update(reviewRef, upd);
        batch.set(msgRef, message(uid, text));
        batch.update(chatRef, chatUpdate(uid, buyer, text));
        batch.set(notifRef, notification(uid, id, "Phản hồi đánh giá: " + title, text));
        batch.commit()
                .addOnSuccessListener(v -> cb.onSuccess(null))
                .addOnFailureListener(e -> cb.onError(e.getMessage()));
    }

    private static Map<String, Object> message(String uid, String text) {
        Map<String, Object> msg = new HashMap<>();
        msg.put("senderId", uid);
        msg.put("text", text);
        msg.put("type", Message.TYPE_TEXT);
        msg.put("createdAt", FieldValue.serverTimestamp());
        return msg;
    }

    private static Map<String, Object> chatUpdate(String uid, String other, String text) {
        Map<String, Object> m = new HashMap<>();
        m.put("lastMessage", text.length() > 100 ? text.substring(0, 100) + "…" : text);
        m.put("lastSenderId", uid);
        m.put("updatedAt", FieldValue.serverTimestamp());
        m.put("unread." + other, FieldValue.increment(1));
        return m;
    }

    private static Map<String, Object> notification(String uid, String chatId, String title, String body) {
        Map<String, Object> n = new HashMap<>();
        n.put("type", "transaction");
        n.put("title", cut(title, 120));
        n.put("body", cut(body, 300));
        n.put("chatId", chatId);
        n.put("fromUid", uid);
        n.put("read", false);
        n.put("createdAt", FieldValue.serverTimestamp());
        return n;
    }

    private static long num(Object o) {
        return o instanceof Number ? ((Number) o).longValue() : 0L;
    }

    private static String cut(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }
}