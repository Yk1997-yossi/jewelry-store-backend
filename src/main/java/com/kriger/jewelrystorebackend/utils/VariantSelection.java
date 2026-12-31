package com.kriger.jewelrystorebackend.utils;

import com.kriger.jewelrystorebackend.models.ProductVariant;
import com.kriger.jewelrystorebackend.models.ProductVariantSize;
import java.math.BigDecimal;
import java.util.Objects;

public final class VariantSelection {

    private VariantSelection(){}

    public static String metal(ProductVariant variant){

        if(variant.getGoldPurity() == null)
            return null;

        return variant.getGoldPurity().name().substring(1)
                + "K_" + variant.getGoldColor();
    }

    public static boolean validOption(
            ProductVariant variant,ProductVariantSize size){

        if(variant == null ||
                variant.getGoldPurity() == null ||
                variant.getGoldColor() == null ||
                !Boolean.TRUE.equals(variant.getIsActive()))
            return false;

        if(variant.getSizeUnit() == null)
            return size == null;

        return size != null &&
                size.getId() != null &&
                Objects.equals(variant.getId(),size.getVariantId()) &&
                Boolean.TRUE.equals(size.getIsActive());
    }

    public static String sizeUnit(ProductVariant variant){

        return variant.getSizeUnit() == null ?
                null : variant.getSizeUnit().name();
    }

    public static boolean matchesSnapshot(
            ProductVariant variant,ProductVariantSize option,
            String metal,BigDecimal size,String unit){

        return validOption(variant,option) &&
                Objects.equals(metal,metal(variant)) &&
                sameDecimal(size,option == null ? null : option.getSizeValue()) &&
                Objects.equals(unit,sizeUnit(variant));
    }

    public static boolean available(
            ProductVariant variant,ProductVariantSize option,int quantity){

        if(!validOption(variant,option))
            return false;

        Integer stock = option == null ?
                variant.getStockQuantity() : option.getStockQuantity();

        return stock != null &&
                reserveQuantity(variant,quantity,stock) >= 0;
    }

    public static String description(ProductVariant v){

        return "goldPurity=" +
                (v.getGoldPurity() == null ?
                        null : v.getGoldPurity().name().substring(1)) +
                "; goldColor=" + v.getGoldColor() +
                "; sizeUnit=" + sizeUnit(v);
    }

    public static boolean sameDecimal(BigDecimal a,BigDecimal b){

        return a == null ?
                b == null : b != null && a.compareTo(b) == 0;
    }

    public static int reserveQuantity(
            ProductVariant variant,int requested,int currentStock){

        if(requested <= 0 || requested > 1000 || currentStock < 0)
            return -1;

        if(currentStock < requested &&
                !Boolean.TRUE.equals(variant.getMadeToOrder()))
            return -1;

        return Math.min(currentStock,requested);
    }
}