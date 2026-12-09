package com.kriger.jewelrystorebackend.dtos;

public class CreateOrderRequestDTO {
    private Long addressId;
    private String couponCode;

    public Long getAddressId(){
        return addressId;
    }

    public void setAddressId(Long addressId){
        this.addressId = addressId;
    }

    public String getCouponCode(){
        return couponCode;
    }

    public void setCouponCode(String couponCode){
        this.couponCode = couponCode;
    }
}
