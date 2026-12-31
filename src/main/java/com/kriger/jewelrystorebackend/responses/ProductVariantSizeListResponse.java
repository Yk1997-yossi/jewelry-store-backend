package com.kriger.jewelrystorebackend.responses;

import com.kriger.jewelrystorebackend.models.ProductVariantSize;
import java.util.List;

public class ProductVariantSizeListResponse extends BasicResponse {

    private final List<ProductVariantSize> sizes;

    public ProductVariantSizeListResponse(boolean success,String errorMessage,List<ProductVariantSize> sizes){
        super(success,errorMessage);
        this.sizes = sizes;
    }

    public List<ProductVariantSize> getSizes(){
        return sizes;
    }
}