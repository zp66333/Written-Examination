package com.coffeeshop.service;

import com.coffeeshop.dto.ApiDtos.*;
import com.coffeeshop.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MenuService {
    private final CategoryRepository categoryRepo;
    private final MenuItemRepository itemRepo;
    private final ComboOfferRepository offerRepo;
    private final String currency;

    public MenuService(CategoryRepository categoryRepo,
                       MenuItemRepository itemRepo,
                       ComboOfferRepository offerRepo,
                       @Value("${app.currency:USD}") String currency) {
        this.categoryRepo = categoryRepo;
        this.itemRepo = itemRepo;
        this.offerRepo = offerRepo;
        this.currency = currency;
    }

    @Transactional(readOnly = true)
    public MenuDto getMenu() {
        var categories = categoryRepo.findAll().stream()
                .map(c -> new CategoryDto(c.getId(), c.getName()))
                .toList();
        var items = itemRepo.findAll().stream()
                .map(i -> new MenuItemDto(i.getId(), i.getCategoryId(), i.getName(),
                        i.getPriceMinor(), i.getCurrency(), i.getAvailableStock(), i.isAvailable()))
                .toList();
        var offers = offerRepo.findByActiveTrue().stream()
                .map(o -> new ComboOfferDto(o.getId(), o.getName(), o.getFirstItemId(),
                        o.getSecondItemId(), o.getBundlePriceMinor(), o.isActive()))
                .toList();
        return new MenuDto(currency, categories, items, offers);
    }
}
