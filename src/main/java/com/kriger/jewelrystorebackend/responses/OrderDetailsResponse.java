package com.kriger.jewelrystorebackend.responses;

import com.kriger.jewelrystorebackend.dtos.OrderDetailsDTO;

public class OrderDetailsResponse extends BasicResponse {
    private final OrderDetailsDTO order;

    public OrderDetailsResponse(boolean success,String errorMessage,OrderDetailsDTO order){
        super(success,errorMessage);
        this.order = order;
    }

    public OrderDetailsDTO getOrder(){ return order; }
}
