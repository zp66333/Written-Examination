package com.coffeeshop.repository;
import com.coffeeshop.entity.ComboOfferEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ComboOfferRepository extends JpaRepository<ComboOfferEntity, String> {
    List<ComboOfferEntity> findByActiveTrue();
}
