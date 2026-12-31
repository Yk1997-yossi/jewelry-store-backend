package com.kriger.jewelrystorebackend.controllers;

import com.kriger.jewelrystorebackend.dtos.CreateOrderRequestDTO;
import com.kriger.jewelrystorebackend.responses.BasicResponse;
import com.kriger.jewelrystorebackend.responses.OrderDetailsResponse;
import com.kriger.jewelrystorebackend.responses.OrderListResponse;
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

    @GetMapping
    public OrderListResponse getOrders(Authentication authentication){

        String email = authentication.getName();

        return this.orderService.getOrders(email);
    }

    @GetMapping("/{id}")
    public OrderDetailsResponse getOrderById(Authentication authentication,@PathVariable("id") Long id){

        String email = authentication.getName();

        return this.orderService.getOrderById(email,id);
    }

    @PostMapping
    public OrderResponse createOrder(Authentication authentication,
                                     @RequestHeader(value = "Idempotency-Key",required = false) String idempotencyKey,
                                     @RequestBody(required = false) CreateOrderRequestDTO request){

        if(request == null)
            return new OrderResponse(false,"פרטי ההזמנה אינם תקינים.",null);

        String email = authentication.getName();

        return this.orderService.createOrder(email,request.getAddressId(),idempotencyKey,request.getCouponCode());
    }

    @PostMapping("/{id}/cancel")
    public BasicResponse cancelOrder(Authentication authentication,@PathVariable("id") Long id){

        String email = authentication.getName();

        return this.orderService.cancelOrder(email,id);
    }
}