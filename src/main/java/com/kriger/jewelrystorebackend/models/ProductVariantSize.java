package com.kriger.jewelrystorebackend.models;

import java.math.BigDecimal;

public class ProductVariantSize {

    private Long id;
    private Long variantId;
    private BigDecimal sizeValue;
    private Integer stockQuantity;
    private Boolean isActive;
    private Long version;

    public ProductVariantSize(){}

    public Long getId(){ return id; }
    public void setId(Long id){ this.id = id; }

    public Long getVariantId(){ return variantId; }
    public void setVariantId(Long variantId){
        this.variantId = variantId;
    }

    public BigDecimal getSizeValue(){ return sizeValue; }
    public void setSizeValue(BigDecimal sizeValue){
        this.sizeValue = sizeValue;
    }

    public Integer getStockQuantity(){ return stockQuantity; }
    public void setStockQuantity(Integer stockQuantity){
        this.stockQuantity = stockQuantity;
    }

    public Boolean getIsActive(){ return isActive; }
    public void setIsActive(Boolean isActive){
        this.isActive = isActive;
    }

    public Long getVersion(){ return version; }
    public void setVersion(Long version){ this.version = version; }
}