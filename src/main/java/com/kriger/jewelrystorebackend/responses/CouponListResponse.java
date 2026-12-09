package com.kriger.jewelrystorebackend.responses;

import com.kriger.jewelrystorebackend.models.Coupon;

import java.util.List;

public class CouponListResponse extends BasicResponse{
    private List<Coupon> couponList;

    public CouponListResponse(boolean success,String errorMessage,List<Coupon> couponList){
        super(success,errorMessage);
        this.couponList = couponList;
    }

    public List<Coupon> getCouponList(){
        return couponList;
    }

    public void setCouponList(List<Coupon> couponList){
        this.couponList = couponList;
    }
}