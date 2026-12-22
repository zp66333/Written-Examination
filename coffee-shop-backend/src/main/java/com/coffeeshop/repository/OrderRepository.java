package com.coffeeshop.repository;
import com.coffeeshop.entity.OrderEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<OrderEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM OrderEntity o WHERE o.id = :id")
    Optional<OrderEntity> findByIdForUpdate(@Param("id") UUID id);

    @Query("SELECT o FROM OrderEntity o WHERE o.status = 'PAID' ORDER BY o.paidAt ASC, o.orderNumber ASC")
    List<OrderEntity> findPaidOrdersSorted();

    @Query(value = "SELECT NEXT VALUE FOR order_number_seq", nativeQuery = true)
    long nextOrderNumberSeq();
}
