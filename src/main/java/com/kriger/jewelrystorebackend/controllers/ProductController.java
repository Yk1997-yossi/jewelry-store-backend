package com.kriger.jewelrystorebackend.controllers;

import com.kriger.jewelrystorebackend.models.Product;
import com.kriger.jewelrystorebackend.responses.BasicResponse;
import com.kriger.jewelrystorebackend.services.ProductService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService){
        this.productService = productService;
    }

    @GetMapping
    public BasicResponse getAllProducts(Authentication authentication){
        return this.productService.getAllProducts(isAdmin(authentication));
    }

    @GetMapping("/slug/{slug}")
    public BasicResponse getProductBySlug(@PathVariable String slug,Authentication authentication){
        return this.productService.getProductBySlug(slug,isAdmin(authentication));
    }

    @GetMapping("/{id}")
    public BasicResponse getProductById(@PathVariable Long id,Authentication authentication){
        return this.productService.getProductById(id,isAdmin(authentication));
    }

    @PostMapping
    public BasicResponse addProduct(@RequestBody Product product){
        return this.productService.addProduct(product);
    }

    @PutMapping("/{id}")
    public BasicResponse updateProduct(@PathVariable Long id,@RequestBody Product product){
        return this.productService.updateProduct(id,product);
    }

    @DeleteMapping("/{id}")
    public BasicResponse removeProductById(@PathVariable Long id){
        return this.productService.removeProductById(id);
    }

    private boolean isAdmin(Authentication authentication){
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}