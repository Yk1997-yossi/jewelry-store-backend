package com.kriger.jewelrystorebackend.responses;

import com.kriger.jewelrystorebackend.models.ProductVariantSize;

public class ProductVariantSizeResponse extends BasicResponse {

    private final ProductVariantSize size;

    public ProductVariantSizeResponse(boolean success,String errorMessage,ProductVariantSize size){
        super(success,errorMessage);
        this.size = size;
    }

    public ProductVariantSize getSize(){
        return size;
    }
}