package com.kriger.jewelrystorebackend.services;

import com.kriger.jewelrystorebackend.dao.AddressDAO;
import com.kriger.jewelrystorebackend.dao.CustomerDAO;
import com.kriger.jewelrystorebackend.dao.OrderDAO;
import com.kriger.jewelrystorebackend.dao.ProductDAO;
import com.kriger.jewelrystorebackend.dao.ShoppingCartDAO;
import com.kriger.jewelrystorebackend.dtos.OrderDetailsDTO;
import com.kriger.jewelrystorebackend.dtos.OrderItemResponseDTO;
import com.kriger.jewelrystorebackend.models.Address;
import com.kriger.jewelrystorebackend.models.CartItem;
import com.kriger.jewelrystorebackend.models.Customer;
import com.kriger.jewelrystorebackend.models.Coupon;
import com.kriger.jewelrystorebackend.models.Order;
import com.kriger.jewelrystorebackend.models.OrderItem;
import com.kriger.jewelrystorebackend.models.Product;
import com.kriger.jewelrystorebackend.models.ProductVariant;
import com.kriger.jewelrystorebackend.models.ShoppingCart;
import com.kriger.jewelrystorebackend.responses.BasicResponse;
import com.kriger.jewelrystorebackend.responses.CouponResponse;
import com.kriger.jewelrystorebackend.responses.OrderDetailsResponse;
import com.kriger.jewelrystorebackend.responses.OrderListResponse;
import com.kriger.jewelrystorebackend.responses.OrderResponse;
import com.kriger.jewelrystorebackend.utils.VariantSelection;
import com.kriger.jewelrystorebackend.utils.ProductSpecification;
import org.springframework.dao.DataAccessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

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
    private final CouponService couponService;

    @Value("${orders.expiration-minutes:0}")
    private int expirationMinutes;

    public OrderService(OrderDAO orderDAO,CustomerDAO customerDAO,AddressDAO addressDAO,ShoppingCartDAO shoppingCartDAO,ProductDAO productDAO,CouponService couponService){
        this.orderDAO = orderDAO;
        this.customerDAO = customerDAO;
        this.addressDAO = addressDAO;
        this.shoppingCartDAO = shoppingCartDAO;
        this.productDAO = productDAO;
        this.couponService = couponService;
    }

    public OrderResponse createOrder(String email,Long addressId,String idempotencyKey,String couponCode){

        if(idempotencyKey == null ||
                !idempotencyKey.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"))

            return new OrderResponse(false,INVALID_ORDER_REQUEST_KEY,null);

        idempotencyKey = idempotencyKey.toLowerCase(Locale.ROOT);

        String checkoutCouponCode = couponCode == null || couponCode.isBlank()
                ? null : couponCode.trim().toUpperCase(Locale.ROOT);

        if(addressId == null || addressId <= 0)
            return new OrderResponse(false,ADDRESS_NOT_FOUND,null);

        Customer customer = this.customerDAO.getCustomerByEmail(email);

        if(customer == null)
            return new OrderResponse(false,CUSTOMER_NOT_FOUND,null);

        try{

            OrderDAO.ExistingOrder existingOrder = this.orderDAO.getOrderByRequestKey(
                    customer.getId(),idempotencyKey
            );

            if(existingOrder != null)
                return buildExistingOrderResponse(existingOrder,addressId,checkoutCouponCode);

        }catch(DataAccessException e){
            return new OrderResponse(false,ORDER_CREATE_FAILED,null);
        }

        Address address = this.addressDAO.getAddressByIdAndCustomerId(addressId,customer.getId());

        if(address == null)
            return new OrderResponse(false,ADDRESS_NOT_FOUND,null);

        ShoppingCart shoppingCart = this.shoppingCartDAO.getShoppingCartByCustomerId(customer.getId());

        if(shoppingCart == null || shoppingCart.getItems() == null || shoppingCart.getItems().isEmpty()){

            try{

                OrderDAO.ExistingOrder existingOrder = this.orderDAO.getOrderByRequestKey(
                        customer.getId(),idempotencyKey
                );

                if(existingOrder != null)
                    return buildExistingOrderResponse(existingOrder,addressId,checkoutCouponCode);

            }catch(DataAccessException e){
                return new OrderResponse(false,ORDER_CREATE_FAILED,null);
            }

            return new OrderResponse(false,ORDER_CART_EMPTY,null);
        }

        Order order = new Order();

        order.setCustomer(customer);
        order.setShippingAddress(buildShippingAddress(address));

        BigDecimal totalPrice = BigDecimal.ZERO;

        for(CartItem cartItem : shoppingCart.getItems()){

            if(cartItem == null || cartItem.getQuantity() <= 0)
                return new OrderResponse(false,INVALID_ORDER_ITEM,null);

            ProductVariant variant = cartItem.getVariant();

            if(variant == null ||
                    variant.getId() == null ||
                    variant.getProductId() == null ||
                    variant.getPrice() == null ||
                    variant.getPrice().signum() < 0)

                return new OrderResponse(false,INVALID_ORDER_ITEM,null);

            Product product = this.productDAO.getProductById(variant.getProductId(),false);

            if(product == null || !Boolean.TRUE.equals(product.getIsActive()))
                return new OrderResponse(false,ORDER_PRODUCT_UNAVAILABLE,null);

            if(!VariantSelection.available(variant,cartItem.getVariantSize(),cartItem.getQuantity()) ||
                    !VariantSelection.matchesSnapshot(
                            variant,
                            cartItem.getVariantSize(),
                            cartItem.getMetalType(),
                            cartItem.getSizeValue(),
                            cartItem.getSizeUnit()))

                return new OrderResponse(false,ORDER_PRODUCT_UNAVAILABLE,null);

            OrderItem orderItem = new OrderItem();

            orderItem.setCartItemId(cartItem.getId());
            orderItem.setProductName(product.getName());
            orderItem.setVariantSku(variant.getSku());

            orderItem.setVariantSpecification(
                    ProductSpecification.description(product) +
                            "; " + VariantSelection.description(variant)
            );

            orderItem.setVariantSizeId(cartItem.getVariantSizeId());
            orderItem.setVariant(variant);
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setMetalType(cartItem.getMetalType());
            orderItem.setSizeValue(cartItem.getSizeValue());
            orderItem.setSizeUnit(cartItem.getSizeUnit());
            orderItem.setPriceAtPurchase(variant.getPrice());

            order.getItems().add(orderItem);

            BigDecimal itemTotal = variant.getPrice().multiply(
                    BigDecimal.valueOf(cartItem.getQuantity())
            );

            totalPrice = totalPrice.add(itemTotal);
        }

        if(checkoutCouponCode != null){

            CouponResponse couponResponse = this.couponService.validateCoupon(checkoutCouponCode);

            if(!couponResponse.isSuccess())
                return new OrderResponse(false,couponResponse.getErrorMessage(),null);

            Coupon coupon = couponResponse.getCoupon();

            BigDecimal discount = this.couponService.calculateDiscount(coupon,totalPrice);

            order.setCoupon(coupon);

            totalPrice = totalPrice.subtract(discount);
        }

        if(totalPrice.signum() <= 0)
            return new OrderResponse(false,ORDER_TOTAL_MUST_BE_POSITIVE,null);

        if(totalPrice.compareTo(new BigDecimal("99999999.99")) > 0)
            return new OrderResponse(false,"סכום ההזמנה גבוה מהסכום הנתמך במערכת.",null);

        order.setTotalPrice(totalPrice);

        try{

            OrderDAO.ExistingOrder savedOrder = this.orderDAO.createOrder(
                    order,
                    idempotencyKey,
                    addressId,
                    checkoutCouponCode,
                    shoppingCart.getId()
            );

            if(savedOrder == null)
                return new OrderResponse(false,ORDER_CREATE_FAILED,null);

            return buildExistingOrderResponse(savedOrder,addressId,checkoutCouponCode);

        }catch(DataAccessException e){
            return new OrderResponse(false,ORDER_CREATE_FAILED,null);
        }
    }

    public OrderListResponse getOrders(String email){

        Customer customer = this.customerDAO.getCustomerByEmail(email);

        if(customer == null)
            return new OrderListResponse(false,CUSTOMER_NOT_FOUND,null);

        try{

            List<OrderDetailsDTO> orders = new ArrayList<>();

            for(Order order : this.orderDAO.getOrdersByCustomerId(customer.getId())){

                orders.add(new OrderDetailsDTO(
                        order.getId(),
                        order.getTotalPrice(),
                        order.getStatus(),
                        order.getCreatedAt(),
                        null,null,null,null
                ));
            }

            return new OrderListResponse(true,null,orders);

        }catch(DataAccessException e){
            return new OrderListResponse(false,ORDER_READ_FAILED,null);
        }
    }

    public OrderDetailsResponse getOrderById(String email,Long orderId){

        if(orderId == null || orderId <= 0)
            return new OrderDetailsResponse(false,INVALID_ORDER_ID,null);

        Customer customer = this.customerDAO.getCustomerByEmail(email);

        if(customer == null)
            return new OrderDetailsResponse(false,CUSTOMER_NOT_FOUND,null);

        try{

            Order order = this.orderDAO.getOrderByIdAndCustomerId(orderId,customer.getId());

            if(order == null)
                return new OrderDetailsResponse(false,ORDER_NOT_FOUND,null);

            List<OrderItemResponseDTO> items = new ArrayList<>();

            for(OrderItem item : order.getItems()){

                OrderItemResponseDTO dto = new OrderItemResponseDTO(
                        item.getId(),
                        item.getVariant().getId(),
                        item.getQuantity(),
                        item.getMetalType(),
                        item.getSizeValue(),
                        item.getSizeUnit(),
                        item.getEngravingText(),
                        item.getSpecialNotes(),
                        item.getPriceAtPurchase()
                );

                dto.setProductName(item.getProductName());
                dto.setVariantSku(item.getVariantSku());
                dto.setVariantSpecification(item.getVariantSpecification());
                dto.setVariantSizeId(item.getVariantSizeId());
                dto.setStockReserved(item.getStockReserved());
                dto.setProductionDays(item.getProductionDays());

                items.add(dto);
            }

            OrderDetailsDTO details = new OrderDetailsDTO(
                    order.getId(),
                    order.getTotalPrice(),
                    order.getStatus(),
                    order.getCreatedAt(),
                    order.getShippingAddress(),
                    order.getShippingCompany(),
                    order.getTrackingNumber(),
                    items
            );

            return new OrderDetailsResponse(true,null,details);

        }catch(DataAccessException e){
            return new OrderDetailsResponse(false,ORDER_READ_FAILED,null);
        }
    }

    public BasicResponse cancelOrder(String email,Long orderId){

        if(orderId == null || orderId <= 0)
            return new BasicResponse(false,INVALID_ORDER_ID);

        Customer customer = this.customerDAO.getCustomerByEmail(email);

        if(customer == null)
            return new BasicResponse(false,CUSTOMER_NOT_FOUND);

        if(!this.orderDAO.cancelPendingOrder(orderId,customer.getId()))
            return new BasicResponse(false,ORDER_CANCEL_FAILED);

        return new BasicResponse(true,null);
    }

    @Scheduled(fixedDelay = 60000)
    public void cancelExpiredOrders(){

        if(expirationMinutes <= 0)
            return;

        for(Long orderId : this.orderDAO.getExpiredPendingOrderIds(expirationMinutes)){
            this.orderDAO.cancelExpiredOrder(orderId,expirationMinutes);
        }
    }

    private OrderResponse buildExistingOrderResponse(OrderDAO.ExistingOrder existingOrder,Long addressId,String couponCode){

        if(!addressId.equals(existingOrder.getAddressId()) ||
                !Objects.equals(couponCode,existingOrder.getCouponCode()))

            return new OrderResponse(false,ORDER_REQUEST_KEY_CONFLICT,null);

        return new OrderResponse(true,null,existingOrder.getOrderId());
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