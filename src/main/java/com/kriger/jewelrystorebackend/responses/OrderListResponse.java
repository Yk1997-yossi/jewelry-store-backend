package com.kriger.jewelrystorebackend.responses;

import com.kriger.jewelrystorebackend.dtos.OrderDetailsDTO;

import java.util.List;

public class OrderListResponse extends BasicResponse {
    private final List<OrderDetailsDTO> orders;

    public OrderListResponse(boolean success,String errorMessage,List<OrderDetailsDTO> orders){
        super(success,errorMessage);
        this.orders = orders;
    }

    public List<OrderDetailsDTO> getOrders(){ return orders; }
}
