package com.coffeeshop.repository;
import com.coffeeshop.entity.IdempotencyRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecordEntity, Long> {
    Optional<IdempotencyRecordEntity> findByIdempotencyKeyAndScope(String idempotencyKey, String scope);
}
