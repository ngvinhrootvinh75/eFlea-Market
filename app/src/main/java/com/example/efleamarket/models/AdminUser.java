package com.example.efleamarket.models;

public class AdminUser {

    public static final String ROLE_USER = "user";
    public static final String ROLE_ADMIN = "admin";

    public static final String STATUS_ACTIVE = "active";
    public static final String STATUS_LOCKED = "locked";

    private String uid;
    private String fullName;
    private String email;
    private String phone;
    private String avatarUrl;
    private String role;
    private String status;
    private String lockReason;
    private double ratingAvg;
    private double ratingSum;
    private long ratingCount;

    public AdminUser() {}

    public boolean isLocked() {
        return STATUS_LOCKED.equals(status);
    }

    public boolean isAdmin() {
        return ROLE_ADMIN.equals(role);
    }

    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getLockReason() { return lockReason; }
    public void setLockReason(String lockReason) { this.lockReason = lockReason; }

    public double getRatingAvg() {
        if (ratingCount > 0 && ratingSum > 0) {
            return ratingSum / ratingCount;
        }
        return ratingAvg;
    }
    public void setRatingAvg(double ratingAvg) { this.ratingAvg = ratingAvg; }

    public double getRatingSum() { return ratingSum; }
    public void setRatingSum(double ratingSum) { this.ratingSum = ratingSum; }

    public long getRatingCount() { return ratingCount; }
    public void setRatingCount(long ratingCount) { this.ratingCount = ratingCount; }
}