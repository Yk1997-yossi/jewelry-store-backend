package com.kriger.jewelrystorebackend.controllers;

import com.kriger.jewelrystorebackend.models.ProductVariantSize;
import com.kriger.jewelrystorebackend.responses.BasicResponse;
import com.kriger.jewelrystorebackend.responses.ProductVariantSizeListResponse;
import com.kriger.jewelrystorebackend.responses.ProductVariantSizeResponse;
import com.kriger.jewelrystorebackend.services.ProductVariantSizeService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/productVariant/{variantId}/sizes")
public class ProductVariantSizeController {

    private final ProductVariantSizeService service;

    public ProductVariantSizeController(ProductVariantSizeService service){
        this.service = service;
    }

    @GetMapping
    public ProductVariantSizeListResponse list(@PathVariable Long variantId,Authentication auth){

        boolean admin = auth != null && auth.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));

        return this.service.list(variantId,admin);
    }

    @PostMapping
    public ProductVariantSizeResponse add(@PathVariable Long variantId,@RequestBody ProductVariantSize size){
        return this.service.add(variantId,size);
    }

    @PutMapping("/{id}")
    public ProductVariantSizeResponse update(@PathVariable Long variantId,@PathVariable Long id,@RequestBody ProductVariantSize size){
        return this.service.update(variantId,id,size);
    }

    @DeleteMapping("/{id}")
    public BasicResponse archive(@PathVariable Long variantId,@PathVariable Long id){
        return this.service.archive(variantId,id);
    }
}