package com.example.efleamarket.network;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class ApiClient {

    public static final String BASE_URL = "https://eflea-server.vercel.app";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private static ApiClient instance;
    private final OkHttpClient http;
    private final Handler main = new Handler(Looper.getMainLooper());

    public interface JsonCallback {
        void onSuccess(JSONObject data);
        void onError(String message);
    }

    private ApiClient() {
        http = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(75, TimeUnit.SECONDS)   // server tự dừng ở ~55s, app chờ lâu hơn chút
                .writeTimeout(60, TimeUnit.SECONDS)
                .build();
    }

    public static synchronized ApiClient getInstance() {
        if (instance == null) instance = new ApiClient();
        return instance;
    }

    public void get(String path, boolean withAuth, JsonCallback cb) {
        send(new Request.Builder().url(BASE_URL + path).get(), withAuth, cb);
    }

    public void postJson(String path, JSONObject body, boolean withAuth, JsonCallback cb) {
        RequestBody rb = RequestBody.create(body.toString(), JSON);
        send(new Request.Builder().url(BASE_URL + path).post(rb), withAuth, cb);
    }

    /** Nếu cần đăng nhập thì lấy Firebase ID token rồi gắn vào header. */
    private void send(Request.Builder builder, boolean withAuth, JsonCallback cb) {
        if (!withAuth) {
            execute(builder.build(), cb);
            return;
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            cb.onError("Bạn chưa đăng nhập");
            return;
        }
        user.getIdToken(false)
                .addOnSuccessListener(result -> {
                    builder.header("Authorization", "Bearer " + result.getToken());
                    execute(builder.build(), cb);
                })
                .addOnFailureListener(e -> cb.onError("Không lấy được token: " + e.getMessage()));
    }

    private void execute(Request request, JsonCallback cb) {
        http.newCall(request).enqueue(new okhttp3.Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                main.post(() -> cb.onError("Lỗi mạng: " + e.getMessage()));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                try {
                    String text = response.body() != null ? response.body().string() : "";
                    JSONObject json = text.isEmpty() ? new JSONObject() : new JSONObject(text);
                    if (response.isSuccessful()) {
                        main.post(() -> cb.onSuccess(json));
                    } else {
                        String msg = json.optString("error", "Lỗi server (" + response.code() + ")");
                        main.post(() -> cb.onError(msg));
                    }
                } catch (Exception e) {
                    main.post(() -> cb.onError("Dữ liệu trả về không hợp lệ"));
                } finally {
                    response.close();
                }
            }
        });
    }
}