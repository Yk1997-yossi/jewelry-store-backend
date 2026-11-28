package com.kriger.jewelrystorebackend.responses;

import com.kriger.jewelrystorebackend.models.ProductVariant;

public class ProductVariantResponse extends BasicResponse {
    private ProductVariant variant;

    public ProductVariantResponse(boolean success, String errorMessage, ProductVariant variant) {
        super(success, errorMessage);
        this.variant = variant;
    }

    public ProductVariant getVariant() {
        return variant;
    }

    public void setVariant(ProductVariant variant) {
        this.variant = variant;
    }

    public static class OrderResponse extends BasicResponse {
        private Long orderId;

        public OrderResponse(boolean success,String errorMessage,Long orderId){
            super(success,errorMessage);
            this.orderId = orderId;
        }

        public Long getOrderId(){
            return orderId;
        }

        public void setOrderId(Long orderId){
            this.orderId = orderId;
        }
    }
}