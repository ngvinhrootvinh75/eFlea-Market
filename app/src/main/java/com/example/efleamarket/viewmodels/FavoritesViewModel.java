package com.example.efleamarket.viewmodels;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.efleamarket.models.Product;
import com.example.efleamarket.repositories.FavoriteRepository;
import com.example.efleamarket.repositories.ProductRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.List;

public class FavoritesViewModel extends ViewModel {

    private final FavoriteRepository repo = FavoriteRepository.getInstance();

    private final MutableLiveData<List<Product>> products = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> message = new MutableLiveData<>();

    public LiveData<List<Product>> getProducts() { return products; }
    public LiveData<Boolean> getLoading() { return loading; }
    public LiveData<String> getMessage() { return message; }

    public void clearMessage() { message.setValue(null); }

    public void load() {
        FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
        if (me == null) {
            message.setValue("Bạn cần đăng nhập");
            return;
        }
        loading.setValue(true);
        repo.getFavoriteProducts(me.getUid(), new ProductRepository.Callback<List<Product>>() {
            @Override
            public void onSuccess(List<Product> data) {
                loading.setValue(false);
                products.setValue(data);
            }

            @Override
            public void onError(String msg) {
                loading.setValue(false);
                message.setValue("Lỗi tải danh sách yêu thích: " + msg);
            }
        });
    }
}