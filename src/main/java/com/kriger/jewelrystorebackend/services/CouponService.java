package com.kriger.jewelrystorebackend.services;

import com.kriger.jewelrystorebackend.dao.CouponDAO;
import com.kriger.jewelrystorebackend.models.Coupon;
import com.kriger.jewelrystorebackend.responses.CouponListResponse;
import com.kriger.jewelrystorebackend.responses.CouponResponse;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import static com.kriger.jewelrystorebackend.errors.CouponErrors.*;

@Service
public class CouponService {

    private final CouponDAO couponDAO;

    public CouponService(CouponDAO couponDAO){
        this.couponDAO = couponDAO;
    }

    public CouponListResponse getAllCoupons(){

        List<Coupon> coupons = this.couponDAO.getAllCoupons();

        if(coupons == null)
            return new CouponListResponse(false,COUPON_FETCH_FAILED,null);

        return new CouponListResponse(true,null,coupons);
    }

    public CouponResponse getCouponById(Long id){

        if(id == null || id <= 0)
            return new CouponResponse(false,INVALID_COUPON_ID,null);

        Coupon coupon = this.couponDAO.getCouponById(id);

        if(coupon == null)
            return new CouponResponse(false,COUPON_NOT_FOUND,null);

        return new CouponResponse(true,null,coupon);
    }

    public CouponResponse addCoupon(Coupon coupon){

        String errorMessage = validateCouponFields(coupon);

        if(errorMessage != null)
            return new CouponResponse(false,errorMessage,null);

        if(!isValidCouponDate(coupon.getValidFrom()) ||
                !isValidCouponDate(coupon.getValidUntil()))
            return new CouponResponse(false,"יש לבחור שעה תקינה וחד-משמעית לפי שעון ישראל.",null);

        coupon.setCode(normalizeCode(coupon.getCode()));
        coupon.setDiscountType(normalizeDiscountType(coupon.getDiscountType()));

        Coupon existingCoupon = this.couponDAO.getCouponByCode(coupon.getCode());

        if(existingCoupon != null)
            return new CouponResponse(false,COUPON_CODE_ALREADY_EXISTS,null);

        if(coupon.getIsActive() == null)
            coupon.setIsActive(true);

        int rowsAffected = this.couponDAO.addCoupon(coupon);

        if(rowsAffected == 0)
            return new CouponResponse(false,COUPON_ADD_FAILED,null);

        return new CouponResponse(true,null,coupon);
    }

    public CouponResponse updateCoupon(Long id,Coupon coupon){

        if(id == null || id <= 0)
            return new CouponResponse(false,INVALID_COUPON_ID,null);

        String errorMessage = validateCouponFields(coupon);

        if(errorMessage != null)
            return new CouponResponse(false,errorMessage,null);

        if(!isValidCouponDate(coupon.getValidFrom()) ||
                !isValidCouponDate(coupon.getValidUntil()))
            return new CouponResponse(false,"יש לבחור שעה תקינה וחד-משמעית לפי שעון ישראל.",null);

        Coupon existingCoupon = this.couponDAO.getCouponById(id);

        if(existingCoupon == null)
            return new CouponResponse(false,COUPON_NOT_FOUND,null);

        String code = normalizeCode(coupon.getCode());

        Coupon couponWithSameCode = this.couponDAO.getCouponByCode(code);

        if(couponWithSameCode != null && !id.equals(couponWithSameCode.getId()))
            return new CouponResponse(false,COUPON_CODE_ALREADY_EXISTS,null);

        existingCoupon.setCode(code);
        existingCoupon.setDiscountType(normalizeDiscountType(coupon.getDiscountType()));
        existingCoupon.setDiscountValue(coupon.getDiscountValue());
        existingCoupon.setValidFrom(coupon.getValidFrom());
        existingCoupon.setValidUntil(coupon.getValidUntil());

        if(coupon.getIsActive() != null)
            existingCoupon.setIsActive(coupon.getIsActive());

        int rowsAffected = this.couponDAO.updateCoupon(existingCoupon);

        if(rowsAffected == 0)
            return new CouponResponse(false,COUPON_UPDATE_FAILED,null);

        return getCouponById(id);
    }

    public CouponResponse validateCoupon(String code){

        if(!isValidCouponCode(code))
            return new CouponResponse(false,INVALID_COUPON_CODE,null);

        Coupon coupon = this.couponDAO.getCouponByCode(normalizeCode(code));

        if(coupon == null)
            return new CouponResponse(false,COUPON_NOT_FOUND,null);

        String status = this.couponDAO.getCouponValidityStatus(
                coupon.getId(),coupon.getCode()
        );

        if("NOT_FOUND".equals(status))
            return new CouponResponse(false,COUPON_NOT_FOUND,null);

        if("INACTIVE".equals(status))
            return new CouponResponse(false,COUPON_INACTIVE,null);

        if("NOT_STARTED".equals(status))
            return new CouponResponse(false,COUPON_NOT_STARTED,null);

        if("EXPIRED".equals(status))
            return new CouponResponse(false,COUPON_EXPIRED,null);

        if(!"VALID".equals(status))
            return new CouponResponse(false,"לא ניתן לבדוק את תוקף הקופון.",null);

        String errorMessage = validateCouponFields(coupon);

        if(errorMessage != null)
            return new CouponResponse(false,errorMessage,null);

        return new CouponResponse(true,null,coupon);
    }

    public BigDecimal calculateDiscount(Coupon coupon,BigDecimal subtotal){

        if(subtotal == null || subtotal.signum() < 0)
            throw new IllegalArgumentException("Subtotal must be non-negative.");

        String errorMessage = validateCouponFields(coupon);

        if(errorMessage != null)
            throw new IllegalArgumentException(errorMessage);

        BigDecimal discount = coupon.getDiscountValue();

        if("PERCENT".equals(normalizeDiscountType(coupon.getDiscountType())))
            discount = subtotal.multiply(discount).movePointLeft(2);

        return discount.setScale(2,RoundingMode.HALF_UP).min(subtotal);
    }

    private String validateCouponFields(Coupon coupon){

        if(coupon == null || !isValidCouponCode(coupon.getCode()))
            return INVALID_COUPON_CODE;

        String discountType = normalizeDiscountType(coupon.getDiscountType());

        if(!"PERCENT".equals(discountType) && !"FIXED".equals(discountType))
            return INVALID_COUPON_DISCOUNT_TYPE;

        BigDecimal discountValue = coupon.getDiscountValue();

        if(discountValue == null || discountValue.signum() <= 0 ||
                discountValue.stripTrailingZeros().scale() > 2 ||
                discountValue.compareTo(new BigDecimal("99999999.99")) > 0)
            return INVALID_COUPON_DISCOUNT_VALUE;

        if("PERCENT".equals(discountType) && discountValue.compareTo(BigDecimal.valueOf(100)) > 0)
            return INVALID_COUPON_DISCOUNT_VALUE;

        if(coupon.getValidFrom() != null && coupon.getValidUntil() != null &&
                !coupon.getValidUntil().isAfter(coupon.getValidFrom()))
            return INVALID_COUPON_DATES;

        return null;
    }

    private boolean isValidCouponDate(LocalDateTime dateTime){

        if(dateTime == null)
            return true;

        return CouponDAO.COUPON_ZONE.getRules().getValidOffsets(dateTime).size() == 1;
    }

    private boolean isValidCouponCode(String code){

        return code != null && !code.isBlank() &&
                normalizeCode(code).length() <= 50;
    }

    private String normalizeCode(String code){

        return code.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeDiscountType(String discountType){

        return discountType == null ? null : discountType.trim().toUpperCase(Locale.ROOT);
    }
}