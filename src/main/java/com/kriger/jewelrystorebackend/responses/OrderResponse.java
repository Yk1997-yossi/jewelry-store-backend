package com.kriger.jewelrystorebackend.responses;

public class OrderResponse extends BasicResponse {
    private Long orderId;

    public OrderResponse(boolean success,String errorMessage,Long orderId){
        super(success,errorMessage);
        this.orderId = orderId;
    }

    public Long getOrderId(){
        return orderId;
    }

    public void setOrderId(Long orderId){
        this.orderId = orderId;
    }
}