package com.kriger.jewelrystorebackend.dtos;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class OrderDetailsDTO {
    private final Long id;
    private final BigDecimal totalPrice;
    private final String status;
    private final LocalDateTime createdAt;
    private final String shippingAddress;
    private final String shippingCompany;
    private final String trackingNumber;
    private final List<OrderItemResponseDTO> items;

    public OrderDetailsDTO(Long id,BigDecimal totalPrice,String status,LocalDateTime createdAt,String shippingAddress,String shippingCompany,String trackingNumber,List<OrderItemResponseDTO> items){
        this.id = id;
        this.totalPrice = totalPrice;
        this.status = status;
        this.createdAt = createdAt;
        this.shippingAddress = shippingAddress;
        this.shippingCompany = shippingCompany;
        this.trackingNumber = trackingNumber;
        this.items = items;
    }

    public Long getId(){ return id; }
    public BigDecimal getTotalPrice(){ return totalPrice; }
    public String getStatus(){ return status; }
    public LocalDateTime getCreatedAt(){ return createdAt; }
    public String getShippingAddress(){ return shippingAddress; }
    public String getShippingCompany(){ return shippingCompany; }
    public String getTrackingNumber(){ return trackingNumber; }
    public List<OrderItemResponseDTO> getItems(){ return items; }
}
