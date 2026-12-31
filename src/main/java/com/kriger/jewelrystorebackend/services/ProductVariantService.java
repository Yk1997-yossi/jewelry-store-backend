package com.kriger.jewelrystorebackend.services;

import com.kriger.jewelrystorebackend.dao.ProductDAO;
import com.kriger.jewelrystorebackend.dao.ProductVariantDAO;
import com.kriger.jewelrystorebackend.dao.ProductVariantSizeDAO;
import com.kriger.jewelrystorebackend.models.Product;
import com.kriger.jewelrystorebackend.models.ProductVariant;
import com.kriger.jewelrystorebackend.responses.BasicResponse;
import com.kriger.jewelrystorebackend.responses.ProductVariantListResponse;
import com.kriger.jewelrystorebackend.responses.ProductVariantResponse;
import com.kriger.jewelrystorebackend.utils.VariantSelection;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

import static com.kriger.jewelrystorebackend.errors.ProductVariantErrors.*;

@Service
public class ProductVariantService {

    private final ProductVariantDAO productVariantDAO;
    private final ProductDAO productDAO;
    private final ProductVariantSizeDAO sizeDAO;

    public ProductVariantService(ProductVariantDAO productVariantDAO,ProductDAO productDAO,ProductVariantSizeDAO sizeDAO){
        this.productVariantDAO = productVariantDAO;
        this.productDAO = productDAO;
        this.sizeDAO = sizeDAO;
    }

    public ProductVariantResponse addVariant(ProductVariant variant){

        if(variant == null)
            return new ProductVariantResponse(false,INVALID_VARIANT,null);

        if(variant.getProductId() == null || variant.getProductId() <= 0)
            return new ProductVariantResponse(false,INVALID_PRODUCT_ID,null);

        Product product = this.productDAO.getProductById(variant.getProductId());

        if(product == null)
            return new ProductVariantResponse(false,PRODUCT_NOT_FOUND,null);

        String validationError = getVariantValidationError(variant);

        if(validationError != null)
            return new ProductVariantResponse(false,validationError,null);

        if(product.getFixedDiamondsCount() == null)
            return new ProductVariantResponse(false,"יש להגדיר את מפרט המוצר.",null);

        int rowsAffected = this.productVariantDAO.addVariant(variant);

        if(rowsAffected == -1)
            return new ProductVariantResponse(false,"כבר קיימת גרסה עם מק״ט או מפרט זהב זה.",null);

        if(rowsAffected == 0)
            return new ProductVariantResponse(false,VARIANT_ADD_FAILED,null);

        return getVariantById(variant.getId());
    }

    public ProductVariantListResponse getVariantsByProductId(Long productId){
        return getVariantsByProductId(productId,true);
    }

    public ProductVariantListResponse getVariantsByProductId(Long productId,boolean includeInactive){

        if(productId == null || productId <= 0)
            return new ProductVariantListResponse(false,INVALID_PRODUCT_ID,null);

        Product product = this.productDAO.getProductById(productId,includeInactive);

        if(product == null)
            return new ProductVariantListResponse(false,PRODUCT_NOT_FOUND,null);

        List<ProductVariant> variantList = this.productVariantDAO.getVariantsByProductId(productId);

        if(variantList == null)
            return new ProductVariantListResponse(false,DATABASE_ERROR,null);

        if(!includeInactive){

            variantList.removeIf(v -> !Boolean.TRUE.equals(v.getIsActive()) ||
                    (v.getSizeUnit() != null && !this.sizeDAO.hasActiveSize(v.getId())));
        }

        return new ProductVariantListResponse(true,null,variantList);
    }

    public ProductVariantResponse getVariantById(Long id){
        return getVariantById(id,true);
    }

    public ProductVariantResponse getVariantById(Long id,boolean includeInactive){

        if(id == null || id <= 0)
            return new ProductVariantResponse(false,INVALID_VARIANT_ID,null);

        ProductVariant variant = this.productVariantDAO.getVariantById(id);

        if(variant == null)
            return new ProductVariantResponse(false,VARIANT_NOT_FOUND,null);

        if(!includeInactive &&
                (!Boolean.TRUE.equals(variant.getIsActive()) ||
                        (variant.getSizeUnit() != null && !this.sizeDAO.hasActiveSize(variant.getId())) ||
                        this.productDAO.getProductById(variant.getProductId(),false) == null))

            return new ProductVariantResponse(false,VARIANT_NOT_FOUND,null);

        return new ProductVariantResponse(true,null,variant);
    }

    public ProductVariantResponse updateVariant(ProductVariant variant){

        if(variant == null)
            return new ProductVariantResponse(false,INVALID_VARIANT,null);

        if(variant.getId() == null || variant.getId() <= 0)
            return new ProductVariantResponse(false,INVALID_VARIANT_ID,null);

        ProductVariant existingVariant = this.productVariantDAO.getVariantById(variant.getId());

        if(existingVariant == null)
            return new ProductVariantResponse(false,VARIANT_NOT_FOUND,null);

        if(variant.getIsActive() == null)
            variant.setIsActive(existingVariant.getIsActive());

        String validationError = getVariantValidationError(variant);

        if(validationError != null)
            return new ProductVariantResponse(false,validationError,null);

        if(variant.getVersion() == null || !variant.getVersion().equals(existingVariant.getVersion()))
            return new ProductVariantResponse(false,"הגרסה השתנתה, יש לטעון אותה מחדש.",null);

        if(!VariantSelection.description(variant).equals(VariantSelection.description(existingVariant)))
            return new ProductVariantResponse(false,"לא ניתן לשנות את מפרט הזהב או יחידת המידה של גרסה קיימת. יש ליצור גרסה חדשה.",null);

        variant.setProductId(existingVariant.getProductId());

        Product parent = this.productDAO.getProductById(existingVariant.getProductId());

        if(parent == null || parent.getFixedDiamondsCount() == null)
            return new ProductVariantResponse(false,"יש להגדיר את מפרט המוצר.",null);

        int rowsAffected = this.productVariantDAO.updateVariant(variant);

        if(rowsAffected == -1)
            return new ProductVariantResponse(false,"כבר קיימת גרסה עם מק״ט או מפרט זהב זה.",null);

        if(rowsAffected == -2)
            return new ProductVariantResponse(false,VARIANT_UPDATE_FAILED,null);

        if(rowsAffected == 0)
            return new ProductVariantResponse(false,"הגרסה השתנתה או אינה קיימת יותר. יש לטעון אותה מחדש.",null);

        return getVariantById(variant.getId());
    }

    public BasicResponse removeVariantById(Long id){

        if(id == null || id <= 0)
            return new BasicResponse(false,INVALID_VARIANT_ID);

        ProductVariant variant = this.productVariantDAO.getVariantById(id);

        if(variant == null)
            return new BasicResponse(false,VARIANT_NOT_FOUND);

        int rowsAffected = this.productVariantDAO.removeVariantById(id);

        if(rowsAffected == 0)
            return new BasicResponse(false,VARIANT_DELETE_FAILED);

        return new BasicResponse(true,null);
    }

    private String getVariantValidationError(ProductVariant variant){

        if(variant.getIsActive() == null)
            variant.setIsActive(true);

        if(variant.getMadeToOrder() == null)
            variant.setMadeToOrder(false);

        if(variant.getSku() == null || !variant.getSku().trim().matches("[A-Za-z0-9_-]{1,64}"))
            return "מק״ט הגרסה אינו תקין.";

        variant.setSku(variant.getSku().trim().toUpperCase(Locale.ROOT));

        if(variant.getGoldPurity() == null)
            return "דרגת טוהר הזהב אינה תקינה.";

        if(variant.getGoldColor() == null)
            return "צבע הזהב אינו תקין.";

        if(variant.getSizeUnit() != null && !Integer.valueOf(0).equals(variant.getStockQuantity()))
            return "לגרסה בעלת מידות יש להגדיר מלאי לכל מידה.";

        if(Boolean.TRUE.equals(variant.getMadeToOrder()) &&
                (variant.getProductionDays() == null ||
                        variant.getProductionDays() < 1 ||
                        variant.getProductionDays() > 365))

            return "משך הייצור אינו תקין.";

        if(!Boolean.TRUE.equals(variant.getMadeToOrder()))
            variant.setProductionDays(null);

        if(variant.getPrice() == null ||
                variant.getPrice().compareTo(BigDecimal.ZERO) <= 0 ||
                variant.getPrice().compareTo(new BigDecimal("99999999.99")) > 0 ||
                variant.getPrice().stripTrailingZeros().scale() > 2)

            return INVALID_VARIANT_PRICE;

        if(variant.getStockQuantity() == null ||
                variant.getStockQuantity() < 0 ||
                variant.getStockQuantity() > 1000000)

            return INVALID_STOCK_QUANTITY;

        return null;
    }
}