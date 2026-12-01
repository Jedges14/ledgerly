package com.ledgerly.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    /** Null for accounts created with Google sign-in. */
    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    /** Firebase uid of the linked Google identity, if any. */
    @Column(name = "firebase_uid", unique = true, length = 128)
    private String firebaseUid;

    @Column(name = "business_name", nullable = false, length = 120)
    private String businessName;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected User() {
    }

    public User(String email, String passwordHash, String businessName, Instant createdAt) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.businessName = businessName;
        this.createdAt = createdAt;
    }

    public void linkGoogle(String uid) {
        this.firebaseUid = uid;
    }

    public String getFirebaseUid() {
        return firebaseUid;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getBusinessName() {
        return businessName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
