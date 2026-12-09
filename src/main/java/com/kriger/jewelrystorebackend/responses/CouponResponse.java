package com.kriger.jewelrystorebackend.responses;

import com.kriger.jewelrystorebackend.models.Coupon;

public class CouponResponse extends BasicResponse{
    private Coupon coupon;

    public CouponResponse(boolean success,String errorMessage,Coupon coupon){
        super(success,errorMessage);
        this.coupon = coupon;
    }

    public Coupon getCoupon(){
        return coupon;
    }

    public void setCoupon(Coupon coupon){
        this.coupon = coupon;
    }
}