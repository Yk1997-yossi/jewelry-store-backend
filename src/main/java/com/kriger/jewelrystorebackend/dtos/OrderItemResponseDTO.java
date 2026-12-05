package com.kriger.jewelrystorebackend.dtos;

import java.math.BigDecimal;

public class OrderItemResponseDTO {
    private final Long id;
    private final Long variantId;
    private final Integer quantity;
    private final String metalType;
    private final BigDecimal sizeValue;
    private final String sizeUnit;
    private final String engravingText;
    private final String specialNotes;
    private final BigDecimal priceAtPurchase;

    public OrderItemResponseDTO(Long id,Long variantId,Integer quantity,String metalType,BigDecimal sizeValue,String sizeUnit,String engravingText,String specialNotes,BigDecimal priceAtPurchase){
        this.id = id;
        this.variantId = variantId;
        this.quantity = quantity;
        this.metalType = metalType;
        this.sizeValue = sizeValue;
        this.sizeUnit = sizeUnit;
        this.engravingText = engravingText;
        this.specialNotes = specialNotes;
        this.priceAtPurchase = priceAtPurchase;
    }

    public Long getId(){ return id; }
    public Long getVariantId(){ return variantId; }
    public Integer getQuantity(){ return quantity; }
    public String getMetalType(){ return metalType; }
    public BigDecimal getSizeValue(){ return sizeValue; }
    public String getSizeUnit(){ return sizeUnit; }
    public String getEngravingText(){ return engravingText; }
    public String getSpecialNotes(){ return specialNotes; }
    public BigDecimal getPriceAtPurchase(){ return priceAtPurchase; }
}
