package com.kriger.jewelrystorebackend.dtos;

import java.math.BigDecimal;

public class OrderItemResponseDTO {

    private final Long id;
    private final Long variantId;
    private final Integer quantity;
    private final String metalType;
    private final BigDecimal sizeValue;
    private final String sizeUnit;
    private final BigDecimal priceAtPurchase;

    private String productName;
    private String variantSku;
    private String variantSpecification;
    private Integer stockReserved;
    private Integer productionDays;
    private Long variantSizeId;
    private String engravingText;
    private String specialNotes;

    public OrderItemResponseDTO(Long id,Long variantId,Integer quantity,String metalType,BigDecimal sizeValue,String sizeUnit,BigDecimal priceAtPurchase){
        this.id = id;
        this.variantId = variantId;
        this.quantity = quantity;
        this.metalType = metalType;
        this.sizeValue = sizeValue;
        this.sizeUnit = sizeUnit;
        this.priceAtPurchase = priceAtPurchase;
    }

    public OrderItemResponseDTO(Long id,Long variantId,Integer quantity,String metalType,BigDecimal sizeValue,String sizeUnit,String engravingText,String specialNotes,BigDecimal priceAtPurchase){
        this(id,variantId,quantity,metalType,sizeValue,sizeUnit,priceAtPurchase);
        this.engravingText = engravingText;
        this.specialNotes = specialNotes;
    }

    public Long getId(){
        return id;
    }

    public Long getVariantId(){
        return variantId;
    }

    public Integer getQuantity(){
        return quantity;
    }

    public String getMetalType(){
        return metalType;
    }

    public BigDecimal getSizeValue(){
        return sizeValue;
    }

    public String getSizeUnit(){
        return sizeUnit;
    }

    public BigDecimal getPriceAtPurchase(){
        return priceAtPurchase;
    }

    public String getProductName(){
        return productName;
    }

    public void setProductName(String productName){
        this.productName = productName;
    }

    public String getVariantSku(){
        return variantSku;
    }

    public void setVariantSku(String variantSku){
        this.variantSku = variantSku;
    }

    public String getVariantSpecification(){
        return variantSpecification;
    }

    public void setVariantSpecification(String variantSpecification){
        this.variantSpecification = variantSpecification;
    }

    public Integer getStockReserved(){
        return stockReserved;
    }

    public void setStockReserved(Integer stockReserved){
        this.stockReserved = stockReserved;
    }

    public Integer getProductionDays(){
        return productionDays;
    }

    public void setProductionDays(Integer productionDays){
        this.productionDays = productionDays;
    }

    public Long getVariantSizeId(){
        return variantSizeId;
    }

    public void setVariantSizeId(Long variantSizeId){
        this.variantSizeId = variantSizeId;
    }

    public String getEngravingText(){
        return engravingText;
    }

    public String getSpecialNotes(){
        return specialNotes;
    }
}