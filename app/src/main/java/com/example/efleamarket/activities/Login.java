package com.example.efleamarket.activities;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.util.Patterns;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import androidx.appcompat.app.AppCompatActivity;

import com.example.efleamarket.MainActivity;
import com.example.efleamarket.R;
import com.example.efleamarket.utils.LoadingDialog;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.facebook.CallbackManager;
import com.facebook.FacebookCallback;
import com.facebook.FacebookException;
import com.facebook.login.LoginManager;
import com.facebook.login.LoginResult;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FacebookAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Collections;

public class Login extends AppCompatActivity {
    private static final String TAG = "GOOGLE_LOGIN";

    // Ghi nhớ đăng nhập (lưu trong SharedPreferences)
    private static final String PREFS = "efleamarket_prefs";
    private static final String KEY_REMEMBER = "remember_me";
    private static final String KEY_LAST_ACCOUNT = "last_account"; // email/SĐT đã nhập lần trước

    private String typedAccount = null;

    private EditText etEmail, etPassword;
    private Button btnLogin;
    private MaterialButton btnGoogleLogin, btnFacebookLogin;
    private TextView tvForgotPassword, tvGoRegister;
    private CheckBox cbRemember;
    private LoadingDialog loadingDialog;

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private CallbackManager callbackManager;
    private GoogleSignInClient googleSignInClient;
    private ActivityResultLauncher<Intent> googleSignInLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.login);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        loadingDialog = new LoadingDialog(this);

        if (auth.getCurrentUser() != null) {
            if (isRememberMe()) {
                checkAccountAndNavigate();
                return;
            }
            auth.signOut();
            LoginManager.getInstance().logOut();
        }

        // Khởi tạo Google Sign-In
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(this, gso);

        googleSignInLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                        try {
                            GoogleSignInAccount account = task.getResult(ApiException.class);
                            if (account != null) {
                                firebaseAuthWithGoogle(account.getIdToken());
                            }
                        } catch (ApiException e) {
                            Toast.makeText(Login.this, "Đăng nhập Google thất bại (Mã lỗi: " + e.getStatusCode() + ")", Toast.LENGTH_LONG).show();
                        }
                    }
                }
        );

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnGoogleLogin = findViewById(R.id.btnGoogleLogin);
        btnFacebookLogin = findViewById(R.id.btnFacebookLogin);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        tvGoRegister = findViewById(R.id.tvGoRegister);
        cbRemember = findViewById(R.id.cbRemember);
        cbRemember.setChecked(isRememberMe());

        // Điền sẵn tài khoản lần trước (nếu có tích "Ghi nhớ")
        if (isRememberMe()) {
            String last = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_LAST_ACCOUNT, "");
            if (!last.isEmpty()) {
                etEmail.setText(last);
                etPassword.requestFocus();
            }
        }

        callbackManager = CallbackManager.Factory.create();
        LoginManager.getInstance().registerCallback(callbackManager,
                new FacebookCallback<LoginResult>() {
                    @Override
                    public void onSuccess(LoginResult loginResult) {
                        firebaseAuthWithFacebook(loginResult.getAccessToken().getToken());
                    }

                    @Override
                    public void onCancel() {
                        btnFacebookLogin.setEnabled(true);
                        Toast.makeText(Login.this, "Đã hủy đăng nhập Facebook",
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(FacebookException exception) {
                        btnFacebookLogin.setEnabled(true);
                        Log.e(TAG, "Facebook sign-in error", exception);
                        Toast.makeText(Login.this, "Đăng nhập Facebook thất bại",
                                Toast.LENGTH_LONG).show();
                    }
                });

        btnLogin.setOnClickListener(v -> loginWithEmail());
        btnGoogleLogin.setOnClickListener(v -> signInWithGoogle());
        btnFacebookLogin.setOnClickListener(v -> {
            typedAccount = null;
            btnFacebookLogin.setEnabled(false);
            LoginManager.getInstance().logInWithReadPermissions(
                    Login.this, Collections.singletonList("email"));
        });
        tvForgotPassword.setOnClickListener(v ->
                startActivity(new Intent(Login.this, ForgotPassword.class)));
        tvGoRegister.setOnClickListener(v ->
                startActivity(new Intent(Login.this, RegisterActivity.class)));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        callbackManager.onActivityResult(requestCode, resultCode, data);
    }

    private void loginWithEmail() {
        String accountInput = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (accountInput.isEmpty()) {
            etEmail.setError("Vui lòng nhập Email hoặc Số điện thoại");
            etEmail.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            etPassword.setError("Vui lòng nhập mật khẩu");
            etPassword.requestFocus();
            return;
        }

        btnLogin.setEnabled(false);
        loadingDialog.show();
        typedAccount = accountInput;

        if (Patterns.EMAIL_ADDRESS.matcher(accountInput).matches()) {
            signInFirebase(accountInput, password);
        } else if (Patterns.PHONE.matcher(accountInput).matches()) {
            String phoneKey = normalizePhone(accountInput);
            db.collection("phoneIndex").document(phoneKey)
                    .get()
                    .addOnCompleteListener(task -> {
                        if (!task.isSuccessful()) {
                            btnLogin.setEnabled(true);
                            loadingDialog.dismiss();
                            Log.e(TAG, "phoneIndex lookup failed", task.getException());
                            Toast.makeText(this, "Lỗi kết nối, vui lòng thử lại", Toast.LENGTH_LONG).show();
                            return;
                        }
                        String emailFound = task.getResult().exists()
                                ? task.getResult().getString("email") : null;
                        if (emailFound == null || emailFound.isEmpty()) {
                            btnLogin.setEnabled(true);
                            loadingDialog.dismiss();
                            etEmail.setError("Số điện thoại này chưa được đăng ký!");
                            etEmail.requestFocus();
                            return;
                        }
                        signInFirebase(emailFound, password);
                    });
        } else {
            btnLogin.setEnabled(true);
            loadingDialog.dismiss();
            etEmail.setError("Định dạng Email hoặc Số điện thoại không đúng");
            etEmail.requestFocus();
        }
    }

    private void signInFirebase(String email, String password) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    btnLogin.setEnabled(true);
                    loadingDialog.dismiss();
                    if (task.isSuccessful()) {
                        onLoginSuccess();
                    } else {
                        Toast.makeText(this, "Đăng nhập thất bại: " +
                                        (task.getException() != null ? task.getException().getMessage() : "Sai thông tin đăng nhập"),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void signInWithGoogle() {
        typedAccount = null;
        Intent signInIntent = googleSignInClient.getSignInIntent();
        googleSignInClient.signOut().addOnCompleteListener(this, task -> {
            googleSignInLauncher.launch(signInIntent);
        });
    }

    private void firebaseAuthWithGoogle(String idToken) {
        loadingDialog.show();
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        auth.signInWithCredential(credential)
                .addOnCompleteListener(this, task -> {
                    loadingDialog.dismiss();
                    if (task.isSuccessful()) {
                        onLoginSuccess();
                    } else {
                        Toast.makeText(this, "Đăng nhập Firebase bằng Google thất bại: " + (task.getException() != null ? task.getException().getMessage() : "Lỗi"), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void firebaseAuthWithFacebook(String token) {
        loadingDialog.show();
        AuthCredential credential = FacebookAuthProvider.getCredential(token);
        auth.signInWithCredential(credential)
                .addOnCompleteListener(this, task -> {
                    btnFacebookLogin.setEnabled(true);
                    loadingDialog.dismiss();
                    if (task.isSuccessful()) {
                        onLoginSuccess();
                    } else {
                        Toast.makeText(this, "Đăng nhập thất bại: " + (task.getException() != null ? task.getException().getMessage() : "Lỗi"), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void onLoginSuccess() {
        boolean remember = cbRemember == null || cbRemember.isChecked();
        SharedPreferences.Editor editor = getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean(KEY_REMEMBER, remember);
        if (!remember) {
            editor.remove(KEY_LAST_ACCOUNT);
        } else if (typedAccount != null) {
            editor.putString(KEY_LAST_ACCOUNT, typedAccount);
        }
        editor.apply();
        checkAccountAndNavigate();
    }

    private void checkAccountAndNavigate() {
        if (auth.getCurrentUser() == null) return;
        String uid = auth.getCurrentUser().getUid();
        loadingDialog.show();
        db.collection("users").document(uid).get()
                .addOnSuccessListener(doc -> {
                    loadingDialog.dismiss();
                    if (doc.exists() && "locked".equals(doc.getString("status"))) {
                        String reason = doc.getString("lockReason");
                        String msg = (reason != null && !reason.trim().isEmpty())
                                ? "Tài khoản đã bị khóa. Lý do: " + reason
                                : "Tài khoản của bạn đã bị khóa bởi quản trị viên.";
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                        auth.signOut();
                        LoginManager.getInstance().logOut();
                        return;
                    }
                    if (doc.exists() && "admin".equals(doc.getString("role"))) {
                        startActivity(new Intent(this, AdminDashboardActivity.class));
                        finish();
                        return;
                    }
                    goToMain();
                })
                .addOnFailureListener(e -> {
                    loadingDialog.dismiss();
                    Toast.makeText(this, "Lỗi kiểm tra quyền: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    goToMain();
                });
    }

    private boolean isRememberMe() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        return prefs.getBoolean(KEY_REMEMBER, true);
    }

    private void goToMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private static String normalizePhone(String raw) {
        String p = raw.replaceAll("[\\s.-]", "");
        if (p.startsWith("+84")) p = "0" + p.substring(3);
        return p;
    }
}