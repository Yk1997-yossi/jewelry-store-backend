package com.kriger.jewelrystorebackend.services;

import com.kriger.jewelrystorebackend.dao.CustomerDAO;
import com.kriger.jewelrystorebackend.dao.ProductDAO;
import com.kriger.jewelrystorebackend.dao.ProductVariantDAO;
import com.kriger.jewelrystorebackend.dao.ProductVariantSizeDAO;
import com.kriger.jewelrystorebackend.dao.ShoppingCartDAO;
import com.kriger.jewelrystorebackend.dtos.AddCartItemRequestDTO;
import com.kriger.jewelrystorebackend.models.CartItem;
import com.kriger.jewelrystorebackend.models.Customer;
import com.kriger.jewelrystorebackend.models.ProductVariant;
import com.kriger.jewelrystorebackend.models.ProductVariantSize;
import com.kriger.jewelrystorebackend.models.ShoppingCart;
import com.kriger.jewelrystorebackend.responses.BasicResponse;
import com.kriger.jewelrystorebackend.responses.ShoppingCartResponse;
import com.kriger.jewelrystorebackend.utils.VariantSelection;
import org.springframework.stereotype.Service;

import static com.kriger.jewelrystorebackend.errors.CustomerErrors.CUSTOMER_NOT_FOUND;
import static com.kriger.jewelrystorebackend.errors.ProductVariantErrors.VARIANT_NOT_FOUND;
import static com.kriger.jewelrystorebackend.errors.ShoppingCartErrors.*;

@Service
public class ShoppingCartService {

    private final ShoppingCartDAO shoppingCartDAO;
    private final CustomerDAO customerDAO;
    private final ProductVariantDAO productVariantDAO;
    private final ProductDAO productDAO;
    private final ProductVariantSizeDAO sizeDAO;

    public ShoppingCartService(ShoppingCartDAO shoppingCartDAO,CustomerDAO customerDAO,ProductVariantDAO productVariantDAO,ProductDAO productDAO,ProductVariantSizeDAO sizeDAO){
        this.shoppingCartDAO = shoppingCartDAO;
        this.customerDAO = customerDAO;
        this.productVariantDAO = productVariantDAO;
        this.productDAO = productDAO;
        this.sizeDAO = sizeDAO;
    }

    public ShoppingCartResponse getShoppingCart(String email){

        Customer customer = this.customerDAO.getCustomerByEmail(email);

        if(customer == null)
            return new ShoppingCartResponse(false,CUSTOMER_NOT_FOUND,null);

        ShoppingCart shoppingCart = this.shoppingCartDAO.getShoppingCartByCustomerId(customer.getId());

        if(shoppingCart == null){

            this.shoppingCartDAO.addShoppingCart(customer.getId());

            shoppingCart = this.shoppingCartDAO.getShoppingCartByCustomerId(customer.getId());

            if(shoppingCart == null)
                return new ShoppingCartResponse(false,SHOPPING_CART_CREATE_FAILED,null);
        }

        return new ShoppingCartResponse(true,null,shoppingCart);
    }

    public ShoppingCartResponse addCartItem(String email,AddCartItemRequestDTO request){

        Customer customer = this.customerDAO.getCustomerByEmail(email);

        if(customer == null)
            return new ShoppingCartResponse(false,CUSTOMER_NOT_FOUND,null);

        if(!isValidAddCartItemRequest(request))
            return new ShoppingCartResponse(false,INVALID_CART_ITEM,null);

        ProductVariant variant = this.productVariantDAO.getVariantById(request.getVariantId());

        if(variant == null)
            return new ShoppingCartResponse(false,VARIANT_NOT_FOUND,null);

        if(this.productDAO.getProductById(variant.getProductId(),false) == null ||
                !Boolean.TRUE.equals(variant.getIsActive()))

            return new ShoppingCartResponse(false,"המוצר אינו זמין.",null);

        ProductVariantSize option = null;

        if(request.getVariantSizeId() != null){

            option = this.sizeDAO.getById(request.getVariantSizeId(),variant.getId());

            if(option == null)
                return new ShoppingCartResponse(false,"המידה לא נמצאה.",null);
        }

        if(!VariantSelection.validOption(variant,option) ||
                (request.getMetalType() != null &&
                        !request.getMetalType().equals(VariantSelection.metal(variant))) ||
                (request.getSizeValue() != null &&
                        !VariantSelection.sameDecimal(request.getSizeValue(),option == null ? null : option.getSizeValue())) ||
                (request.getSizeUnit() != null &&
                        !request.getSizeUnit().equals(VariantSelection.sizeUnit(variant))))

            return new ShoppingCartResponse(false,"המידה שנבחרה אינה מתאימה לגרסת המוצר.",null);

        if(!VariantSelection.available(variant,option,request.getQuantity()))
            return new ShoppingCartResponse(false,VARIANT_OUT_OF_STOCK,null);

        CartItem cartItem = new CartItem();

        cartItem.setVariant(variant);
        cartItem.setQuantity(request.getQuantity());
        cartItem.setMetalType(VariantSelection.metal(variant));
        cartItem.setVariantSizeId(option == null ? null : option.getId());
        cartItem.setVariantSize(option);
        cartItem.setSizeValue(option == null ? null : option.getSizeValue());
        cartItem.setSizeUnit(VariantSelection.sizeUnit(variant));

        ShoppingCart shoppingCart = this.shoppingCartDAO.getShoppingCartByCustomerId(customer.getId());

        if(shoppingCart == null){

            this.shoppingCartDAO.addShoppingCart(customer.getId());

            shoppingCart = this.shoppingCartDAO.getShoppingCartByCustomerId(customer.getId());

            if(shoppingCart == null)
                return new ShoppingCartResponse(false,SHOPPING_CART_CREATE_FAILED,null);
        }

        int rowsAffected = this.shoppingCartDAO.addCartItem(shoppingCart.getId(),cartItem);

        if(rowsAffected == -1)
            return new ShoppingCartResponse(false,INSUFFICIENT_STOCK,null);

        if(rowsAffected == 0)
            return new ShoppingCartResponse(false,CART_ITEM_ADD_FAILED,null);

        shoppingCart = this.shoppingCartDAO.getShoppingCartByCustomerId(customer.getId());

        if(shoppingCart == null)
            return new ShoppingCartResponse(false,SHOPPING_CART_NOT_FOUND,null);

        return new ShoppingCartResponse(true,null,shoppingCart);
    }

    public ShoppingCartResponse updateCartItemQuantity(String email,Long cartItemId,int quantity){

        Customer customer = this.customerDAO.getCustomerByEmail(email);

        if(customer == null)
            return new ShoppingCartResponse(false,CUSTOMER_NOT_FOUND,null);

        if(cartItemId == null || cartItemId <= 0)
            return new ShoppingCartResponse(false,CART_ITEM_NOT_FOUND,null);

        if(quantity <= 0 || quantity > 1000)
            return new ShoppingCartResponse(false,INVALID_QUANTITY,null);

        ShoppingCart shoppingCart = this.shoppingCartDAO.getShoppingCartByCustomerId(customer.getId());

        if(shoppingCart == null)
            return new ShoppingCartResponse(false,SHOPPING_CART_NOT_FOUND,null);

        CartItem cartItem = this.shoppingCartDAO.getCartItemByIdAndCartId(
                cartItemId,
                shoppingCart.getId()
        );

        if(cartItem == null)
            return new ShoppingCartResponse(false,CART_ITEM_NOT_FOUND,null);

        ProductVariant variant = this.productVariantDAO.getVariantById(
                cartItem.getVariant().getId()
        );

        if(variant == null)
            return new ShoppingCartResponse(false,VARIANT_NOT_FOUND,null);

        if(this.productDAO.getProductById(variant.getProductId(),false) == null ||
                !VariantSelection.available(variant,cartItem.getVariantSize(),quantity) ||
                !VariantSelection.matchesSnapshot(
                        variant,
                        cartItem.getVariantSize(),
                        cartItem.getMetalType(),
                        cartItem.getSizeValue(),
                        cartItem.getSizeUnit()))

            return new ShoppingCartResponse(false,INSUFFICIENT_STOCK,null);

        int rowsAffected = this.shoppingCartDAO.updateCartItemQuantity(
                cartItemId,
                shoppingCart.getId(),
                quantity
        );

        if(rowsAffected == -1)
            return new ShoppingCartResponse(false,INSUFFICIENT_STOCK,null);

        if(rowsAffected == 0)
            return new ShoppingCartResponse(false,CART_ITEM_UPDATE_FAILED,null);

        shoppingCart = this.shoppingCartDAO.getShoppingCartByCustomerId(customer.getId());

        if(shoppingCart == null)
            return new ShoppingCartResponse(false,SHOPPING_CART_NOT_FOUND,null);

        return new ShoppingCartResponse(true,null,shoppingCart);
    }

    public BasicResponse removeCartItem(String email,Long cartItemId){

        Customer customer = this.customerDAO.getCustomerByEmail(email);

        if(customer == null)
            return new BasicResponse(false,CUSTOMER_NOT_FOUND);

        if(cartItemId == null || cartItemId <= 0)
            return new BasicResponse(false,CART_ITEM_NOT_FOUND);

        ShoppingCart shoppingCart = this.shoppingCartDAO.getShoppingCartByCustomerId(customer.getId());

        if(shoppingCart == null)
            return new BasicResponse(false,SHOPPING_CART_NOT_FOUND);

        CartItem cartItem = this.shoppingCartDAO.getCartItemByIdAndCartId(
                cartItemId,
                shoppingCart.getId()
        );

        if(cartItem == null)
            return new BasicResponse(false,CART_ITEM_NOT_FOUND);

        int rowsAffected = this.shoppingCartDAO.removeCartItemByIdAndCartId(
                cartItemId,
                shoppingCart.getId()
        );

        if(rowsAffected == 0)
            return new BasicResponse(false,CART_ITEM_REMOVE_FAILED);

        return new BasicResponse(true,null);
    }

    public BasicResponse clearShoppingCart(String email){

        Customer customer = this.customerDAO.getCustomerByEmail(email);

        if(customer == null)
            return new BasicResponse(false,CUSTOMER_NOT_FOUND);

        ShoppingCart shoppingCart = this.shoppingCartDAO.getShoppingCartByCustomerId(customer.getId());

        if(shoppingCart == null)
            return new BasicResponse(false,SHOPPING_CART_NOT_FOUND);

        if(shoppingCart.getItems() == null || shoppingCart.getItems().isEmpty())
            return new BasicResponse(true,null);

        int rowsAffected = this.shoppingCartDAO.clearCartByCartId(shoppingCart.getId());

        if(rowsAffected == 0)
            return new BasicResponse(false,SHOPPING_CART_CLEAR_FAILED);

        return new BasicResponse(true,null);
    }

    private boolean isValidAddCartItemRequest(AddCartItemRequestDTO request){

        if(request == null)
            return false;

        if(request.getVariantId() == null || request.getVariantId() <= 0 ||
                (request.getVariantSizeId() != null && request.getVariantSizeId() <= 0))

            return false;

        if(request.getQuantity() <= 0 || request.getQuantity() > 1000)
            return false;

        return true;
    }
}