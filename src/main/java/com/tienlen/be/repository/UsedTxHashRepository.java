package com.tienlen.be.repository;

import com.tienlen.be.entity.UsedTxHash;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsedTxHashRepository extends JpaRepository<UsedTxHash, String> {
}
