package com.coffeeshop.repository;
import com.coffeeshop.entity.CategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
public interface CategoryRepository extends JpaRepository<CategoryEntity, String> {}
