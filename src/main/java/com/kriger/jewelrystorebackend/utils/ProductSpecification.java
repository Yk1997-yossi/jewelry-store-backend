package com.kriger.jewelrystorebackend.utils;

import com.kriger.jewelrystorebackend.models.Product;
import com.kriger.jewelrystorebackend.models.DiamondColor;
import com.kriger.jewelrystorebackend.models.DiamondShape;
import java.math.BigDecimal;
import java.util.Objects;

public final class ProductSpecification {

    private ProductSpecification(){}

    public static String validate(Product product){

        Integer count = product.getFixedDiamondsCount();

        if(count == null || count < 0 || count > 10000)
            return "כמות היהלומים אינה תקינה.";

        product.setDiamondDetails(trim(product.getDiamondDetails()));
        product.setIncludesCertificate(Boolean.TRUE.equals(product.getIncludesCertificate()));
        product.setCertificateIssuer(trim(product.getCertificateIssuer()));

        if(product.getIncludesCertificate()){

            if(product.getCertificateIssuer() == null ||
                    !bounded(product.getCertificateIssuer(),150))
                return "יש להזין את שם מנפיק התעודה הגמולוגית.";

        }else{
            product.setCertificateIssuer(null);
        }

        if(!bounded(product.getDiamondDetails(),500))
            return "מפרט היהלומים אינו תקין.";

        if((product.getDiamondColor() == DiamondColor.FANCY ||
                product.getDiamondShape() == DiamondShape.OTHER) &&
                product.getDiamondDetails() == null)
            return "יש לפרט את צבע היהלום או את צורתו המיוחדת.";

        if(product.getGoldWeightGrams() != null &&
                !positive(product.getGoldWeightGrams()))
            return "משקל הזהב אינו תקין.";

        if(count == 0){

            if(product.getDiamondType() != null ||
                    product.getCenterDiamondWeight() != null ||
                    product.getDiamondShape() != null ||
                    product.getDiamondColor() != null ||
                    product.getDiamondClarity() != null ||
                    product.getDiamondDetails() != null ||
                    product.getDiamondCutGrade() != null ||
                    (product.getFixedDiamondsWeight() != null &&
                            product.getFixedDiamondsWeight().signum() != 0))
                return "לא ניתן להגדיר מפרט יהלומים למוצר ללא יהלומים.";

            product.setFixedDiamondsWeight(BigDecimal.ZERO);

            return null;
        }

        if(product.getDiamondType() == null)
            return "סוג היהלום אינו תקין.";

        if(!positive(product.getFixedDiamondsWeight()))
            return "משקל היהלומים אינו תקין.";

        if(product.getCenterDiamondWeight() != null &&
                (!positive(product.getCenterDiamondWeight()) ||
                        product.getCenterDiamondWeight()
                                .compareTo(product.getFixedDiamondsWeight()) > 0 ||
                        (count == 1 && product.getCenterDiamondWeight()
                                .compareTo(product.getFixedDiamondsWeight()) != 0)))
            return "משקל היהלום המרכזי אינו תקין.";

        return null;
    }

    private static boolean positive(BigDecimal number){
        return number != null &&
                number.signum() > 0 &&
                number.compareTo(new BigDecimal("9999.999")) <= 0 &&
                number.stripTrailingZeros().scale() <= 3;
    }

    private static boolean bounded(String value,int max){
        return value == null || value.length() <= max;
    }

    private static String trim(String s){
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String decimal(BigDecimal n){
        return n == null ? "null" : n.stripTrailingZeros().toPlainString();
    }

    public static boolean same(Product a,Product b){

        return Objects.equals(a.getFixedDiamondsCount(),b.getFixedDiamondsCount()) &&
                Objects.equals(a.getDiamondType(),b.getDiamondType()) &&
                VariantSelection.sameDecimal(a.getFixedDiamondsWeight(),b.getFixedDiamondsWeight()) &&
                VariantSelection.sameDecimal(a.getCenterDiamondWeight(),b.getCenterDiamondWeight()) &&
                Objects.equals(a.getDiamondShape(),b.getDiamondShape()) &&
                Objects.equals(a.getDiamondColor(),b.getDiamondColor()) &&
                Objects.equals(a.getDiamondClarity(),b.getDiamondClarity()) &&
                VariantSelection.sameDecimal(a.getGoldWeightGrams(),b.getGoldWeightGrams()) &&
                Objects.equals(a.getDiamondDetails(),b.getDiamondDetails()) &&
                Objects.equals(a.getDiamondCutGrade(),b.getDiamondCutGrade()) &&
                Objects.equals(a.getIncludesCertificate(),b.getIncludesCertificate()) &&
                Objects.equals(a.getCertificateIssuer(),b.getCertificateIssuer());
    }

    public static String description(Product p){

        return "diamondCount=" + p.getFixedDiamondsCount() +
                "; diamondType=" + p.getDiamondType() +
                "; totalCarat=" + decimal(p.getFixedDiamondsWeight()) +
                "; centerDiamondCarat=" + decimal(p.getCenterDiamondWeight()) +
                "; diamondShape=" + p.getDiamondShape() +
                "; diamondColor=" + p.getDiamondColor() +
                "; diamondClarity=" + p.getDiamondClarity() +
                "; goldWeightGrams=" + decimal(p.getGoldWeightGrams()) +
                "; diamondDetails=" + p.getDiamondDetails() +
                "; diamondCutGrade=" + p.getDiamondCutGrade() +
                "; includesCertificate=" + Boolean.TRUE.equals(p.getIncludesCertificate()) +
                "; certificateIssuer=" + p.getCertificateIssuer();
    }
}