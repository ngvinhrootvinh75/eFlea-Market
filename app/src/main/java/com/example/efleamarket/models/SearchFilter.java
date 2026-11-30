package com.example.efleamarket.models;

import java.util.LinkedHashSet;
import java.util.Set;

/** Bộ lọc tìm kiếm (danh mục, khoảng giá, tình trạng, sắp xếp). */
public class SearchFilter {

    public static final int SORT_NEWEST = 0;
    public static final int SORT_PRICE_ASC = 1;
    public static final int SORT_PRICE_DESC = 2;

    public String categoryId;      // null = tất cả
    public String categoryName;
    public Long minPrice;          // null = không giới hạn
    public Long maxPrice;
    public final Set<String> conditions = new LinkedHashSet<>(); // rỗng = mọi tình trạng
    public int sort = SORT_NEWEST;

    public SearchFilter copy() {
        SearchFilter f = new SearchFilter();
        f.categoryId = categoryId;
        f.categoryName = categoryName;
        f.minPrice = minPrice;
        f.maxPrice = maxPrice;
        f.conditions.addAll(conditions);
        f.sort = sort;
        return f;
    }

    /** Số bộ lọc đang bật (để hiện "Bộ lọc (2)"). */
    public int activeCount() {
        int n = 0;
        if (categoryId != null) n++;
        if (minPrice != null || maxPrice != null) n++;
        if (!conditions.isEmpty()) n++;
        if (sort != SORT_NEWEST) n++;
        return n;
    }
}