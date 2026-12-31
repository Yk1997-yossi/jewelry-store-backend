package com.kriger.jewelrystorebackend.controllers;

import com.kriger.jewelrystorebackend.dtos.AddCartItemRequestDTO;
import com.kriger.jewelrystorebackend.dtos.UpdateCartItemQuantityRequestDTO;
import com.kriger.jewelrystorebackend.responses.BasicResponse;
import com.kriger.jewelrystorebackend.responses.ShoppingCartResponse;
import com.kriger.jewelrystorebackend.services.ShoppingCartService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import static com.kriger.jewelrystorebackend.errors.ShoppingCartErrors.INVALID_CART_ITEM;
import static com.kriger.jewelrystorebackend.errors.ShoppingCartErrors.INVALID_QUANTITY;

@RestController
@RequestMapping("/api/shoppingCart")
public class ShoppingCartController {

    private final ShoppingCartService shoppingCartService;

    public ShoppingCartController(ShoppingCartService shoppingCartService){
        this.shoppingCartService = shoppingCartService;
    }

    @GetMapping
    public ShoppingCartResponse getShoppingCart(Authentication authentication){

        String email = authentication.getName();

        return this.shoppingCartService.getShoppingCart(email);
    }

    @PostMapping("/items")
    public ShoppingCartResponse addCartItem(Authentication authentication,
                                            @RequestBody(required = false) AddCartItemRequestDTO request){

        if(request == null)
            return new ShoppingCartResponse(false,INVALID_CART_ITEM,null);

        String email = authentication.getName();

        return this.shoppingCartService.addCartItem(email,request);
    }

    @PutMapping("/items/{cartItemId}")
    public ShoppingCartResponse updateCartItemQuantity(Authentication authentication,
                                                       @PathVariable Long cartItemId,
                                                       @RequestBody(required = false) UpdateCartItemQuantityRequestDTO request){

        if(request == null)
            return new ShoppingCartResponse(false,INVALID_QUANTITY,null);

        String email = authentication.getName();

        return this.shoppingCartService.updateCartItemQuantity(email,cartItemId,request.getQuantity());
    }

    @DeleteMapping("/items/{cartItemId}")
    public BasicResponse removeCartItem(Authentication authentication,@PathVariable Long cartItemId){

        String email = authentication.getName();

        return this.shoppingCartService.removeCartItem(email,cartItemId);
    }

    @DeleteMapping
    public BasicResponse clearShoppingCart(Authentication authentication){

        String email = authentication.getName();

        return this.shoppingCartService.clearShoppingCart(email);
    }
}