package com.example.efleamarket.viewmodels;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.efleamarket.models.Chat;
import com.example.efleamarket.models.MeetingPlace;
import com.example.efleamarket.models.PaymentInfo;
import com.example.efleamarket.models.Review;
import com.example.efleamarket.models.ShippingAddress;
import com.example.efleamarket.models.TrackingEvent;
import com.example.efleamarket.models.Transaction;
import com.example.efleamarket.repositories.ChatRepository;
import com.example.efleamarket.repositories.ReviewRepository;
import com.example.efleamarket.repositories.TransactionRepository;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Date;
import java.util.List;

public class CreateTransactionViewModel extends ViewModel {
    private interface Action {
        void run(Chat c, Transaction t);
    }

    private final ChatRepository chatRepo = ChatRepository.getInstance();
    private final TransactionRepository txRepo = TransactionRepository.getInstance();
    private final ReviewRepository reviewRepo = ReviewRepository.getInstance();

    private final MutableLiveData<Chat> chat = new MutableLiveData<>();
    private final MutableLiveData<Transaction> transaction = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(true);
    private final MutableLiveData<Boolean> submitting = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<String> info = new MutableLiveData<>();
    private final MutableLiveData<Boolean> done = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> closeScreen = new MutableLiveData<>(false);
    private final MutableLiveData<List<TrackingEvent>> tracking = new MutableLiveData<>();
    private final MutableLiveData<String[]> myContact = new MutableLiveData<>();
    private final MutableLiveData<PaymentInfo> sellerBank = new MutableLiveData<>();
    private final MutableLiveData<Boolean> sellerBankLoaded = new MutableLiveData<>(false);
    private final MutableLiveData<Review> review = new MutableLiveData<>();
    private ListenerRegistration chatReg, txReg, trackReg, reviewReg;
    private boolean started;
    private boolean chatLoaded, txLoaded, bankRequested;
    private boolean autoRequested;

    public LiveData<Chat> getChat() { return chat; }
    public LiveData<Transaction> getTransaction() { return transaction; }
    public LiveData<Boolean> getLoading() { return loading; }
    public LiveData<Boolean> getSubmitting() { return submitting; }
    public LiveData<String> getError() { return error; }
    public LiveData<String> getInfo() { return info; }
    public LiveData<Boolean> getDone() { return done; }
    public LiveData<Boolean> getCloseScreen() { return closeScreen; }
    public LiveData<List<TrackingEvent>> getTracking() { return tracking; }
    public LiveData<String[]> getMyContact() { return myContact; }
    public LiveData<PaymentInfo> getSellerBank() { return sellerBank; }
    public LiveData<Boolean> getSellerBankLoaded() { return sellerBankLoaded; }
    public LiveData<Review> getReview() { return review; }
    public String myUid() { return chatRepo.currentUid(); }

    public void start(String productId, String buyerId) {
        if (started) return;
        started = true;

        String uid = myUid();
        if (uid != null && uid.equals(buyerId)) {
            chatRepo.getOrCreateChat(productId, new ChatRepository.Callback<Chat>() {
                @Override public void onSuccess(Chat c) {
                    chat.setValue(c);
                    if (!bankRequested) loadSellerBank();
                    attach(c.getId());
                }
                @Override public void onError(String message) {
                    error.setValue(message);
                    closeScreen.setValue(true);
                }
            });
        } else {
            attach(Chat.buildId(productId, buyerId));
        }
    }

    private void attach(String chatId) {
        chatReg = chatRepo.listenChat(chatId, new ChatRepository.Callback<Chat>() {
            @Override public void onSuccess(Chat c) {
                chat.setValue(c);
                chatLoaded = true;
                updateLoading();
                if (!bankRequested) loadSellerBank();
            }
            @Override public void onError(String message) {
                chatLoaded = true;
                updateLoading();
                error.setValue(message);
            }
        });

        txReg = txRepo.listenTransaction(chatId, new TransactionRepository.Callback<Transaction>() {
            @Override public void onSuccess(Transaction t) {
                transaction.setValue(t);
                txLoaded = true;
                updateLoading();
                if (t != null && Transaction.STATUS_COMPLETED.equals(t.getStatus())) watchReview(t);
            }
            @Override public void onError(String message) {
                txLoaded = true;
                updateLoading();
                error.setValue(message);
            }
        });

        trackReg = txRepo.listenTracking(chatId, new TransactionRepository.Callback<List<TrackingEvent>>() {
            @Override public void onSuccess(List<TrackingEvent> list) { tracking.setValue(list); }
            @Override public void onError(String message) { }
        });
    }

    private void updateLoading() {
        loading.setValue(!(chatLoaded && txLoaded));
    }

    private void watchReview(Transaction t) {
        if (reviewReg != null || t.getId() == null) return;
        reviewReg = reviewRepo.listenReview(t.getId(), new ReviewRepository.Callback<Review>() {
            @Override public void onSuccess(Review r) { review.setValue(r); }
            @Override public void onError(String message) { }
        });
    }

    public void loadSellerBank() {
        Chat c = chat.getValue();
        if (c == null || c.getSellerId() == null) return;
        bankRequested = true;
        txRepo.loadBank(c.getSellerId(), new TransactionRepository.Callback<PaymentInfo>() {
            @Override public void onSuccess(PaymentInfo data) {
                sellerBank.setValue(data);
                sellerBankLoaded.setValue(true);
            }
            @Override public void onError(String message) {
                sellerBankLoaded.setValue(true);
            }
        });
    }

    public void submit(String priceText, String note) {
        if (Boolean.TRUE.equals(submitting.getValue())) return;

        Chat c = chat.getValue();
        if (c == null) { error.setValue("Cuộc trò chuyện chưa sẵn sàng"); return; }

        Transaction t = transaction.getValue();
        if (t != null && !t.canReOffer(myUid())) {
            error.setValue("Cuộc trò chuyện này đã có giao dịch đang diễn ra");
            return;
        }

        double price = parsePrice(priceText);
        if (price <= 0) { error.setValue("Vui lòng nhập giá đề nghị"); return; }
        if (price > TransactionRepository.MAX_PRICE) { error.setValue("Giá đề nghị quá lớn"); return; }

        submitting.setValue(true);
        TransactionRepository.Callback<Void> cb = new TransactionRepository.Callback<Void>() {
            @Override public void onSuccess(Void v) {
                submitting.setValue(false);
                done.setValue(true);
            }
            @Override public void onError(String message) {
                submitting.setValue(false);
                error.setValue("Gửi đề nghị thất bại: " + message);
            }
        };

        if (t == null) txRepo.createOffer(c, price, note, cb);
        else txRepo.reOffer(c, t, price, note, cb);
    }

    private void run(Action action) {
        Chat c = chat.getValue();
        Transaction t = transaction.getValue();
        if (c == null || t == null || Boolean.TRUE.equals(submitting.getValue())) return;
        submitting.setValue(true);
        action.run(c, t);
    }

    public void accept() {
        run((c, t) -> txRepo.accept(c, t, actionCallback("Đã chấp nhận đề nghị")));
    }

    public void reject() {
        run((c, t) -> txRepo.reject(c, t, actionCallback("Đã từ chối đề nghị")));
    }

    public void cancel() {
        run((c, t) -> {
            boolean offered = Transaction.STATUS_OFFERED.equals(t.getStatus());
            txRepo.cancel(c, t, actionCallback(offered ? "Đã rút lại đề nghị" : "Đã hủy giao dịch"));
        });
    }

    public void scheduleMeeting(MeetingPlace place, Date time) {
        run((c, t) -> {
            boolean reschedule = Transaction.STATUS_SCHEDULED.equals(t.getStatus());
            txRepo.scheduleMeeting(c, t, place, time, actionCallback(reschedule ? "Đã đổi điểm hẹn" : "Đã hẹn gặp"));
        });
    }

    public void requestShipping(ShippingAddress address) {
        run((c, t) -> txRepo.requestShipping(c, t, address, actionCallback("Đã chọn giao tận nơi")));
    }

    public void submitTracking(String carrier, String code) {
        run((c, t) -> txRepo.submitTracking(c, t, carrier, code, actionCallback("Đã cập nhật mã vận đơn")));
    }

    public void markDelivering() {
        run((c, t) -> txRepo.markDelivering(c, t, actionCallback("Đã cập nhật: đang giao hàng")));
    }

    public void confirmReceived() {
        run((c, t) -> txRepo.confirmReceived(c, t, actionCallback("Đã xác nhận nhận hàng")));
    }

    public void confirmHandover() {
        run((c, t) -> txRepo.confirmHandover(c, t, actionCallback("Đã xác nhận giao hàng")));
    }

    public void confirmMeetReceived() {
        run((c, t) -> txRepo.confirmMeetReceived(c, t, actionCallback("Đã xác nhận nhận hàng")));
    }

    public void reportNotReceived() {
        run((c, t) -> txRepo.reportNotReceived(c, t, actionCallback(t.isInTransit()
                ? "Đã báo chưa nhận được hàng, người bán sẽ kiểm tra lại đơn"
                : "Đã báo chưa nhận được hàng, hạn được gia hạn thêm 3 ngày")));
    }

    public void autoCompleteIfDue() {
        Chat c = chat.getValue();
        Transaction t = transaction.getValue();
        String uid = myUid();
        if (autoRequested || c == null || t == null) return;
        boolean finalize = t.canFinalizeMeet(uid);
        if (!finalize && !t.canAutoComplete(uid)) return;
        autoRequested = true;
        TransactionRepository.Callback<Void> cb = new TransactionRepository.Callback<Void>() {
            @Override public void onSuccess(Void v) { info.setValue("Giao dịch đã hoàn tất"); }
            @Override public void onError(String message) { }
        };
        if (finalize) txRepo.finalizeMeet(c, t, cb);
        else txRepo.autoComplete(c, t, cb);
    }

    public void submitReview(int rating, String comment) {
        Transaction t = transaction.getValue();
        if (t == null || Boolean.TRUE.equals(submitting.getValue())) return;
        submitting.setValue(true);
        reviewRepo.submit(t, rating, comment, reviewCallback("Đã gửi đánh giá", "Gửi đánh giá thất bại: "));
    }

    public void replyReview(String text) {
        Transaction t = transaction.getValue();
        Review r = review.getValue();
        if (t == null || r == null || Boolean.TRUE.equals(submitting.getValue())) return;
        submitting.setValue(true);
        reviewRepo.reply(t, r, text, reviewCallback("Đã gửi phản hồi", "Gửi phản hồi thất bại: "));
    }

    private ReviewRepository.Callback<Void> reviewCallback(String ok, String failPrefix) {
        return new ReviewRepository.Callback<Void>() {
            @Override public void onSuccess(Void v) {
                submitting.setValue(false);
                info.setValue(ok);
            }
            @Override public void onError(String message) {
                submitting.setValue(false);
                error.setValue(failPrefix + message);
            }
        };
    }

    public void addTracking(String text) {
        run((c, t) -> txRepo.addTracking(c, t, text, actionCallback("Đã cập nhật hành trình")));
    }

    public void chooseQr() {
        run((c, t) -> txRepo.chooseQr(c, t, actionCallback("Đã chọn chuyển khoản QR")));
    }

    public void chooseCod() {
        run((c, t) -> txRepo.chooseCod(c, t, actionCallback("Đã chọn thanh toán khi nhận hàng")));
    }

    public void markBuyerPaid() {
        run((c, t) -> txRepo.markBuyerPaid(c, t, actionCallback("Đã báo người bán")));
    }

    public void confirmPaid(boolean received) {
        run((c, t) -> txRepo.confirmPaid(c, t, received,
                actionCallback(received ? "Đã xác nhận nhận tiền" : "Đã báo chưa nhận được tiền")));
    }

    public void loadMyContact() {
        if (myContact.getValue() != null) return;
        txRepo.loadMyContact(new TransactionRepository.Callback<String[]>() {
            @Override public void onSuccess(String[] data) { myContact.setValue(data); }
            @Override public void onError(String message) { error.setValue(message); }
        });
    }

    private TransactionRepository.Callback<Void> actionCallback(String successMessage) {
        return new TransactionRepository.Callback<Void>() {
            @Override public void onSuccess(Void v) {
                submitting.setValue(false);
                info.setValue(successMessage);
            }
            @Override public void onError(String message) {
                submitting.setValue(false);
                error.setValue("Thao tác thất bại: " + message);
            }
        };
    }

    public static double parsePrice(String text) {
        if (text == null) return 0;
        String digits = text.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return 0;
        if (digits.length() > 12) return TransactionRepository.MAX_PRICE + 1;
        return Double.parseDouble(digits);
    }

    public void clearError() { error.setValue(null); }

    public void clearInfo() { info.setValue(null); }

    @Override protected void onCleared() {
        if (chatReg != null) chatReg.remove();
        if (txReg != null) txReg.remove();
        if (trackReg != null) trackReg.remove();
        if (reviewReg != null) reviewReg.remove();
    }
}