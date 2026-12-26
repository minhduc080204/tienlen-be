package com.tienlen.be.entity;

import jakarta.persistence.*;
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;

/**
 * One row per blockchain transaction that has been redeemed, whatever it bought.
 * The primary key makes a second redemption fail, even under concurrent requests.
 */
@Entity
@Table(name = "used_tx_hashes")
public class UsedTxHash implements Persistable<String> {

    @Id
    @Column(length = 66)
    private String txHash;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected UsedTxHash() {
    }

    public UsedTxHash(String txHash, Long userId) {
        this.txHash = txHash;
        this.userId = userId;
        this.createdAt = LocalDateTime.now();
    }

    @Override
    public String getId() {
        return txHash;
    }

    /** Always insert, never merge, so a duplicate hits the primary key. */
    @Override
    @Transient
    public boolean isNew() {
        return true;
    }
}
