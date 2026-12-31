package com.kriger.jewelrystorebackend.services;

import com.kriger.jewelrystorebackend.dao.ProductVariantDAO;
import com.kriger.jewelrystorebackend.dao.ProductVariantSizeDAO;
import com.kriger.jewelrystorebackend.dao.ProductDAO;
import com.kriger.jewelrystorebackend.models.ProductVariant;
import com.kriger.jewelrystorebackend.models.ProductVariantSize;
import com.kriger.jewelrystorebackend.responses.BasicResponse;
import com.kriger.jewelrystorebackend.responses.ProductVariantSizeListResponse;
import com.kriger.jewelrystorebackend.responses.ProductVariantSizeResponse;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class ProductVariantSizeService {

    private final ProductVariantDAO variantDAO;
    private final ProductVariantSizeDAO sizeDAO;
    private final ProductDAO productDAO;

    public ProductVariantSizeService(ProductVariantDAO variantDAO,ProductVariantSizeDAO sizeDAO,ProductDAO productDAO){
        this.variantDAO = variantDAO;
        this.sizeDAO = sizeDAO;
        this.productDAO = productDAO;
    }

    public ProductVariantSizeListResponse list(Long variantId,boolean admin){

        if(variantId == null || variantId <= 0)
            return new ProductVariantSizeListResponse(false,"מזהה הגרסה אינו תקין.",null);

        ProductVariant variant = this.variantDAO.getVariantById(variantId);

        if(variant == null ||
                (!admin && (!Boolean.TRUE.equals(variant.getIsActive()) ||
                        this.productDAO.getProductById(variant.getProductId(),false) == null)))

            return new ProductVariantSizeListResponse(false,"גרסת המוצר לא נמצאה.",null);

        return new ProductVariantSizeListResponse(true,null,this.sizeDAO.getSizes(variantId,admin));
    }

    public ProductVariantSizeResponse add(Long variantId,ProductVariantSize size){

        ProductVariant variant = variantId == null ? null : this.variantDAO.getVariantById(variantId);

        if(variant == null || variant.getSizeUnit() == null)
            return new ProductVariantSizeResponse(false,"גרסת המוצר אינה תומכת במידות.",null);

        if(!valid(size))
            return new ProductVariantSizeResponse(false,"נתוני המידה אינם תקינים.",null);

        size.setId(null);
        size.setVariantId(variantId);
        size.setVersion(0L);

        int rowsAffected = this.sizeDAO.addSize(size);

        if(rowsAffected != 1)
            return new ProductVariantSizeResponse(false,"המידה כבר קיימת או ששמירתה נכשלה.",null);

        return new ProductVariantSizeResponse(true,null,size);
    }

    public ProductVariantSizeResponse update(Long variantId,Long id,ProductVariantSize size){

        if(id == null || variantId == null || id <= 0 || variantId <= 0 ||
                !valid(size) || size.getVersion() == null)

            return new ProductVariantSizeResponse(false,"נתוני המידה אינם תקינים.",null);

        ProductVariantSize current = this.sizeDAO.getById(id,variantId);

        if(current == null)
            return new ProductVariantSizeResponse(false,"המידה לא נמצאה.",null);

        if(current.getSizeValue().compareTo(size.getSizeValue()) != 0)
            return new ProductVariantSizeResponse(false,"לא ניתן לשנות מידה קיימת. יש ליצור מידה חדשה.",null);

        size.setId(id);
        size.setVariantId(variantId);

        int rowsAffected = this.sizeDAO.updateSize(size);

        if(rowsAffected != 1)
            return new ProductVariantSizeResponse(false,"המלאי השתנה. יש לטעון מחדש.",null);

        return new ProductVariantSizeResponse(true,null,this.sizeDAO.getById(id,variantId));
    }

    public BasicResponse archive(Long variantId,Long id){

        if(variantId == null || id == null || variantId <= 0 || id <= 0)
            return new BasicResponse(false,"נתוני המידה אינם תקינים.");

        int rowsAffected = this.sizeDAO.archiveSize(id,variantId);

        if(rowsAffected != 1)
            return new BasicResponse(false,"לא ניתן להסיר את המידה.");

        return new BasicResponse(true,null);
    }

    private boolean valid(ProductVariantSize size){

        if(size == null ||
                size.getSizeValue() == null ||
                size.getSizeValue().signum() <= 0 ||
                size.getSizeValue().compareTo(new BigDecimal("999.99")) > 0 ||
                size.getSizeValue().stripTrailingZeros().scale() > 2 ||
                size.getStockQuantity() == null ||
                size.getStockQuantity() < 0 ||
                size.getStockQuantity() > 1000000)

            return false;

        if(size.getIsActive() == null)
            size.setIsActive(true);

        return true;
    }
}