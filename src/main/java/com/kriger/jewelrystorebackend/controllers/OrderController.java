package com.kriger.jewelrystorebackend.controllers;

import com.kriger.jewelrystorebackend.dtos.CreateOrderRequestDTO;
import com.kriger.jewelrystorebackend.responses.OrderResponse;
import com.kriger.jewelrystorebackend.services.OrderService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orderService;

    public OrderController(OrderService orderService){
        this.orderService = orderService;
    }

    @PostMapping
    public OrderResponse createOrder(Authentication authentication,@RequestBody CreateOrderRequestDTO request){
        String email = authentication.getName();
        return this.orderService.createOrder(email,request.getAddressId());
    }
}