package com.kriger.jewelrystorebackend.dtos;

public class CreateOrderRequestDTO {
    private Long addressId;

    public Long getAddressId(){
        return addressId;
    }

    public void setAddressId(Long addressId){
        this.addressId = addressId;
    }
}