package com.kriger.jewelrystorebackend.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ProductVariant {

    private Long id;
    private Long productId;
    private BigDecimal price;
    private Integer stockQuantity;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String sku;
    private GoldPurity goldPurity;
    private Color goldColor;
    private SizeUnit sizeUnit;
    private Boolean madeToOrder;
    private Integer productionDays;
    private Boolean isActive;
    private Long version;

    public ProductVariant() {
    }

    public ProductVariant(Long id, Long productId,
                          BigDecimal price, Integer stockQuantity,
                          String sku, GoldPurity goldPurity,
                          Color goldColor, SizeUnit sizeUnit,
                          Boolean madeToOrder, Integer productionDays,
                          Boolean isActive, Long version,
                          LocalDateTime createdAt, LocalDateTime updatedAt) {

        this.id = id;
        this.productId = productId;
        this.price = price;
        this.stockQuantity = stockQuantity;
        this.sku = sku;
        this.goldPurity = goldPurity;
        this.goldColor = goldColor;
        this.sizeUnit = sizeUnit;
        this.madeToOrder = madeToOrder;
        this.productionDays = productionDays;
        this.isActive = isActive;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Integer getStockQuantity() {
        return stockQuantity;
    }

    public void setStockQuantity(Integer stockQuantity) {
        this.stockQuantity = stockQuantity;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }

    public GoldPurity getGoldPurity() { return goldPurity; }
    public void setGoldPurity(GoldPurity goldPurity) {
        this.goldPurity = goldPurity;
    }

    public Color getGoldColor() { return goldColor; }
    public void setGoldColor(Color goldColor) {
        this.goldColor = goldColor;
    }

    public SizeUnit getSizeUnit() { return sizeUnit; }
    public void setSizeUnit(SizeUnit sizeUnit) {
        this.sizeUnit = sizeUnit;
    }

    public Boolean getMadeToOrder() { return madeToOrder; }
    public void setMadeToOrder(Boolean madeToOrder) {
        this.madeToOrder = madeToOrder;
    }

    public Integer getProductionDays() { return productionDays; }
    public void setProductionDays(Integer productionDays) {
        this.productionDays = productionDays;
    }

    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
    }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}