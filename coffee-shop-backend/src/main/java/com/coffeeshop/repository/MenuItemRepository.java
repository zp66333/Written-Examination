package com.coffeeshop.repository;
import com.coffeeshop.entity.MenuItemEntity;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface MenuItemRepository extends JpaRepository<MenuItemEntity, String> {
    @Modifying
    @Query("UPDATE MenuItemEntity m SET m.availableStock = m.availableStock - :qty " +
           "WHERE m.id = :id AND m.available = true AND m.availableStock >= :qty")
    int decrementStockIfAvailable(@Param("id") String id, @Param("qty") int qty);
}
