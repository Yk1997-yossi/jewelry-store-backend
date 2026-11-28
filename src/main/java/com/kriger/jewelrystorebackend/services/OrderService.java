package com.kriger.jewelrystorebackend.services;

import com.kriger.jewelrystorebackend.dao.AddressDAO;
import com.kriger.jewelrystorebackend.dao.CustomerDAO;
import com.kriger.jewelrystorebackend.dao.OrderDAO;
import com.kriger.jewelrystorebackend.dao.ProductDAO;
import com.kriger.jewelrystorebackend.dao.ShoppingCartDAO;
import com.kriger.jewelrystorebackend.models.Address;
import com.kriger.jewelrystorebackend.models.CartItem;
import com.kriger.jewelrystorebackend.models.Customer;
import com.kriger.jewelrystorebackend.models.Order;
import com.kriger.jewelrystorebackend.models.OrderItem;
import com.kriger.jewelrystorebackend.models.Product;
import com.kriger.jewelrystorebackend.models.ProductVariant;
import com.kriger.jewelrystorebackend.models.ShoppingCart;
import com.kriger.jewelrystorebackend.responses.ProductVariantResponse;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

import static com.kriger.jewelrystorebackend.errors.AddressErrors.ADDRESS_NOT_FOUND;
import static com.kriger.jewelrystorebackend.errors.CustomerErrors.CUSTOMER_NOT_FOUND;
import static com.kriger.jewelrystorebackend.errors.OrderErrors.*;

@Service
public class OrderService {
    private final OrderDAO orderDAO;
    private final CustomerDAO customerDAO;
    private final AddressDAO addressDAO;
    private final ShoppingCartDAO shoppingCartDAO;
    private final ProductDAO productDAO;

    public OrderService(OrderDAO orderDAO,CustomerDAO customerDAO,AddressDAO addressDAO,ShoppingCartDAO shoppingCartDAO,ProductDAO productDAO){
        this.orderDAO = orderDAO;
        this.customerDAO = customerDAO;
        this.addressDAO = addressDAO;
        this.shoppingCartDAO = shoppingCartDAO;
        this.productDAO = productDAO;
    }

    public ProductVariantResponse.OrderResponse createOrder(String email, Long addressId){
        Customer customer = this.customerDAO.getCustomerByEmail(email);
        if(customer == null)
            return new ProductVariantResponse.OrderResponse(false,CUSTOMER_NOT_FOUND,null);

        if(addressId == null || addressId <= 0)
            return new ProductVariantResponse.OrderResponse(false,ADDRESS_NOT_FOUND,null);

        Address address = this.addressDAO.getAddressByIdAndCustomerId(addressId,customer.getId());
        if(address == null)
            return new ProductVariantResponse.OrderResponse(false,ADDRESS_NOT_FOUND,null);

        ShoppingCart shoppingCart = this.shoppingCartDAO.getShoppingCartByCustomerId(customer.getId());
        if(shoppingCart == null || shoppingCart.getItems() == null || shoppingCart.getItems().isEmpty())
            return new ProductVariantResponse.OrderResponse(false,ORDER_CART_EMPTY,null);

        Order order = new Order();
        order.setCustomer(customer);
        order.setShippingAddress(buildShippingAddress(address));

        BigDecimal totalPrice = BigDecimal.ZERO;

        for(CartItem cartItem : shoppingCart.getItems()){
            if(cartItem == null || cartItem.getQuantity() <= 0)
                return new ProductVariantResponse.OrderResponse(false,INVALID_ORDER_ITEM,null);

            ProductVariant variant = cartItem.getVariant();
            if(variant == null || variant.getId() == null || variant.getProductId() == null || variant.getPrice() == null || variant.getPrice().signum() < 0)
                return new ProductVariantResponse.OrderResponse(false,INVALID_ORDER_ITEM,null);

            Product product = this.productDAO.getProductById(variant.getProductId());
            if(product == null || !Boolean.TRUE.equals(product.getIsActive()))
                return new ProductVariantResponse.OrderResponse(false,ORDER_PRODUCT_UNAVAILABLE,null);

            OrderItem orderItem = new OrderItem();
            orderItem.setVariant(variant);
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setMetalType(cartItem.getMetalType());
            orderItem.setSizeValue(cartItem.getSizeValue());
            orderItem.setSizeUnit(cartItem.getSizeUnit());
            orderItem.setPriceAtPurchase(variant.getPrice());

            order.getItems().add(orderItem);

            BigDecimal itemTotal = variant.getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity()));
            totalPrice = totalPrice.add(itemTotal);
        }

        order.setTotalPrice(totalPrice);

        Long orderId = this.orderDAO.createOrder(order);
        if(orderId == null)
            return new ProductVariantResponse.OrderResponse(false,ORDER_CREATE_FAILED,null);

        return new ProductVariantResponse.OrderResponse(true,null,orderId);
    }

    private String buildShippingAddress(Address address){
        String shippingAddress = address.getStreet() + " " + address.getHouseNumber();

        if(address.getApartment() != null && !address.getApartment().isBlank())
            shippingAddress += ", דירה " + address.getApartment();

        shippingAddress += ", " + address.getCity() + ", " + address.getZipCode();

        if(address.getDeliveryNotes() != null && !address.getDeliveryNotes().isBlank())
            shippingAddress += " | הערות למשלוח: " + address.getDeliveryNotes();

        return shippingAddress;
    }
}