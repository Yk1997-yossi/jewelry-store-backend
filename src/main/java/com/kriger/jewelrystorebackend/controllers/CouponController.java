package com.kriger.jewelrystorebackend.controllers;

import com.kriger.jewelrystorebackend.models.Coupon;
import com.kriger.jewelrystorebackend.responses.CouponListResponse;
import com.kriger.jewelrystorebackend.responses.CouponResponse;
import com.kriger.jewelrystorebackend.services.CouponService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admins/coupons")
public class CouponController {
    private final CouponService couponService;

    public CouponController(CouponService couponService){
        this.couponService = couponService;
    }

    @GetMapping
    public CouponListResponse getAllCoupons(){
        return this.couponService.getAllCoupons();
    }

    @GetMapping("/{id}")
    public CouponResponse getCouponById(@PathVariable("id") Long id){
        return this.couponService.getCouponById(id);
    }

    @PostMapping
    public CouponResponse addCoupon(@RequestBody Coupon coupon){
        return this.couponService.addCoupon(coupon);
    }

    @PutMapping("/{id}")
    public CouponResponse updateCoupon(@PathVariable("id") Long id,@RequestBody Coupon coupon){
        return this.couponService.updateCoupon(id,coupon);
    }
}
