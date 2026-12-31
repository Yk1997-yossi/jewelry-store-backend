package com.kriger.jewelrystorebackend.controllers;

import com.kriger.jewelrystorebackend.models.Media;
import com.kriger.jewelrystorebackend.responses.BasicResponse;
import com.kriger.jewelrystorebackend.responses.MediaListResponse;
import com.kriger.jewelrystorebackend.responses.MediaResponse;
import com.kriger.jewelrystorebackend.services.MediaService;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

@RestController
@RequestMapping("/api/media")
public class MediaController {

    private final MediaService mediaService;

    public MediaController(MediaService mediaService){
        this.mediaService = mediaService;
    }

    @PostMapping
    public MediaResponse addMedia(@RequestBody Media media){
        return this.mediaService.addMedia(media);
    }

    @PutMapping("/{id}")
    public MediaResponse updateMedia(@PathVariable Long id,@RequestBody Media media){
        return this.mediaService.updateMedia(id,media);
    }

    @GetMapping("/{id}")
    public MediaResponse getMediaById(@PathVariable Long id,Authentication authentication){
        return this.mediaService.getMediaById(id,isAdmin(authentication));
    }

    @GetMapping("/product/{productId}")
    public MediaListResponse getMediaListByProductId(@PathVariable Long productId,Authentication authentication){
        return this.mediaService.getMediaListByProductId(productId,isAdmin(authentication));
    }

    @DeleteMapping("/{id}")
    public BasicResponse removeMediaById(@PathVariable Long id){
        return this.mediaService.removeMediaById(id);
    }

    private boolean isAdmin(Authentication authentication){
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}