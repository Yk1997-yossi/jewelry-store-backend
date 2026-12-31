package com.kriger.jewelrystorebackend.dao;

import com.kriger.jewelrystorebackend.models.Order;
import com.kriger.jewelrystorebackend.models.OrderItem;
import com.kriger.jewelrystorebackend.models.ProductVariant;
import com.kriger.jewelrystorebackend.utils.ProductSpecification;
import com.kriger.jewelrystorebackend.utils.VariantSelection;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.HashMap;
import java.util.Map;
import java.util.Comparator;

@Repository
public class OrderDAO {

    private final DataSource dataSource;

    public OrderDAO(DataSource dataSource){
        this.dataSource = dataSource;
    }

    public ExistingOrder getOrderByRequestKey(Long customerId,String idempotencyKey){

        String sql = "SELECT id,checkout_address_id,checkout_coupon_code " +
                "FROM orders WHERE customer_id = ? AND idempotency_key = ?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setLong(1,customerId);
            ps.setString(2,idempotencyKey);

            try(ResultSet rs = ps.executeQuery()){
                if(rs.next()){
                    return new ExistingOrder(
                            rs.getLong("id"),
                            rs.getObject("checkout_address_id",Long.class),
                            rs.getString("checkout_coupon_code")
                    );
                }
            }

        }catch(SQLException e){
            System.err.println("Error fetching order by request key:");
            e.printStackTrace();
            throw new DataAccessResourceFailureException("Could not look up order.",e);
        }

        return null;
    }

    public ExistingOrder createOrder(Order order,String idempotencyKey,Long addressId,String checkoutCouponCode,Long cartId){

        if(order == null || order.getItems() == null || order.getItems().isEmpty())
            return null;

        String addOrderSql = "INSERT INTO orders(customer_id,coupon_id,total_price,status," +
                "shipping_address,idempotency_key,checkout_address_id,checkout_coupon_code) " +
                "VALUES(?,?,?,'PENDING_PAYMENT',?,?,?,?)";

        String addOrderItemSql = "INSERT INTO order_items(order_id,variant_id,quantity," +
                "metal_type,size_value,size_unit,selling_price,goldsmith_cost,product_name," +
                "variant_sku,variant_specification,stock_reserved,production_days,variant_size_id) " +
                "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)";

        String lockCartSql = "SELECT id FROM shopping_cart " +
                "WHERE id=? AND customer_id=? FOR UPDATE";

        String existingOrderSql = "SELECT id,checkout_address_id,checkout_coupon_code " +
                "FROM orders WHERE customer_id=? AND idempotency_key=? FOR UPDATE";

        String cartItemsSql = "SELECT id,variant_id,quantity,metal_type,size_value,size_unit,variant_size_id " +
                "FROM cart_items WHERE cart_id=? FOR UPDATE";

        String couponSql = "SELECT code,discount_type,discount_value,is_active," +
                "(valid_from IS NULL OR valid_from <= CURRENT_TIMESTAMP) AS has_started," +
                "(valid_until IS NULL OR valid_until > CURRENT_TIMESTAMP) AS not_expired " +
                "FROM coupons WHERE id=? FOR UPDATE";

        String clearCartSql = "DELETE FROM cart_items WHERE cart_id=?";

        Long customerId = order.getCustomer().getId();

        boolean duplicateOrder = false;

        try(Connection connection = this.dataSource.getConnection()){

            connection.setAutoCommit(false);

            Long orderId;

            try{

                try(PreparedStatement ps = connection.prepareStatement(lockCartSql)){

                    ps.setLong(1,cartId);
                    ps.setLong(2,customerId);

                    try(ResultSet rs = ps.executeQuery()){
                        if(!rs.next()){
                            connection.rollback();
                            return null;
                        }
                    }
                }

                try(PreparedStatement ps = connection.prepareStatement(existingOrderSql)){

                    ps.setLong(1,customerId);
                    ps.setString(2,idempotencyKey);

                    try(ResultSet rs = ps.executeQuery()){
                        if(rs.next()){

                            ExistingOrder existing = new ExistingOrder(
                                    rs.getLong("id"),
                                    rs.getObject("checkout_address_id",Long.class),
                                    rs.getString("checkout_coupon_code")
                            );

                            connection.commit();
                            return existing;
                        }
                    }
                }

                Map<Long,OrderItem> expected = new HashMap<>();

                for(OrderItem item : order.getItems()){
                    expected.put(item.getCartItemId(),item);
                }

                try(PreparedStatement ps = connection.prepareStatement(cartItemsSql)){

                    ps.setLong(1,cartId);

                    try(ResultSet rs = ps.executeQuery()){

                        while(rs.next()){

                            OrderItem item = expected.remove(rs.getLong("id"));

                            if(item == null ||
                                    !item.getVariant().getId().equals(rs.getLong("variant_id")) ||
                                    item.getQuantity() != rs.getInt("quantity") ||
                                    !Objects.equals(item.getVariantSizeId(),rs.getObject("variant_size_id",Long.class)) ||
                                    !Objects.equals(item.getMetalType(),rs.getString("metal_type")) ||
                                    !sameDecimal(item.getSizeValue(),rs.getBigDecimal("size_value")) ||
                                    !Objects.equals(item.getSizeUnit(),rs.getString("size_unit"))){

                                connection.rollback();
                                return null;
                            }
                        }
                    }
                }

                if(!expected.isEmpty()){
                    connection.rollback();
                    return null;
                }

                if(order.getCoupon() != null){

                    try(PreparedStatement ps = connection.prepareStatement(couponSql)){

                        ps.setLong(1,order.getCoupon().getId());

                        try(ResultSet rs = ps.executeQuery()){

                            if(!rs.next() ||
                                    !rs.getBoolean("is_active") ||
                                    !Objects.equals(order.getCoupon().getCode(),rs.getString("code")) ||
                                    !Objects.equals(order.getCoupon().getDiscountType(),rs.getString("discount_type")) ||
                                    !sameDecimal(order.getCoupon().getDiscountValue(),rs.getBigDecimal("discount_value")) ||
                                    !rs.getBoolean("has_started") ||
                                    !rs.getBoolean("not_expired")){

                                connection.rollback();
                                return null;
                            }
                        }
                    }
                }

                try(PreparedStatement ps = connection.prepareStatement(addOrderSql,Statement.RETURN_GENERATED_KEYS)){

                    ps.setLong(1,customerId);

                    if(order.getCoupon() == null)
                        ps.setNull(2,Types.BIGINT);
                    else
                        ps.setLong(2,order.getCoupon().getId());

                    ps.setBigDecimal(3,order.getTotalPrice());
                    ps.setString(4,order.getShippingAddress());
                    ps.setString(5,idempotencyKey);
                    ps.setLong(6,addressId);
                    ps.setString(7,checkoutCouponCode);

                    int rowsAffected;

                    try{
                        rowsAffected = ps.executeUpdate();

                    }catch(SQLException e){
                        duplicateOrder = e.getErrorCode() == 1062;
                        throw e;
                    }

                    if(rowsAffected != 1)
                        throw new SQLException("Order was not inserted.");

                    try(ResultSet rs = ps.getGeneratedKeys()){

                        if(!rs.next())
                            throw new SQLException("Order ID was not generated.");

                        orderId = rs.getLong(1);
                    }
                }

                try(PreparedStatement ps = connection.prepareStatement(addOrderItemSql)){

                    order.getItems().sort(
                            Comparator.comparing((OrderItem item) -> item.getVariant().getId())
                                    .thenComparing(OrderItem::getVariantSizeId,
                                            Comparator.nullsFirst(Comparator.naturalOrder()))
                    );

                    for(OrderItem item : order.getItems()){

                        if(item == null || item.getQuantity() == null || item.getQuantity() <= 0)
                            throw new SQLException("Invalid order item quantity.");

                        Long variantId = item.getVariant().getId();

                        int quantity = item.getQuantity();

                        LockedInventory selected = LockedInventory.read(
                                connection,variantId,item.getVariantSizeId()
                        );

                        if(selected == null ||
                                !sameDecimal(item.getPriceAtPurchase(),selected.variant.getPrice()) ||
                                !Objects.equals(item.getVariantSku(),selected.variant.getSku()) ||
                                !Objects.equals(item.getVariantSpecification(),
                                        ProductSpecification.description(selected.product) +
                                                "; " + VariantSelection.description(selected.variant)) ||
                                !Objects.equals(item.getVariant().getMadeToOrder(),selected.variant.getMadeToOrder()) ||
                                !Objects.equals(item.getVariant().getProductionDays(),selected.variant.getProductionDays()) ||
                                !Objects.equals(item.getProductName(),selected.productName) ||
                                !VariantSelection.matchesSnapshot(
                                        selected.variant,
                                        selected.size,
                                        item.getMetalType(),
                                        item.getSizeValue(),
                                        item.getSizeUnit())){

                            connection.rollback();
                            return null;
                        }

                        int reserve = selected.reserve(quantity);

                        if(reserve < 0 || !selected.deduct(connection,reserve)){
                            connection.rollback();
                            return null;
                        }

                        item.setStockReserved(reserve);

                        item.setProductionDays(
                                reserve < quantity ? selected.variant.getProductionDays() : 0
                        );

                        ps.setLong(1,orderId);
                        ps.setLong(2,variantId);
                        ps.setInt(3,quantity);
                        ps.setString(4,item.getMetalType());
                        ps.setBigDecimal(5,item.getSizeValue());
                        ps.setString(6,item.getSizeUnit());
                        ps.setBigDecimal(7,item.getPriceAtPurchase());
                        ps.setBigDecimal(8,item.getGoldsmithCost());
                        ps.setString(9,item.getProductName());
                        ps.setString(10,item.getVariantSku());
                        ps.setString(11,item.getVariantSpecification());
                        ps.setInt(12,item.getStockReserved());
                        ps.setInt(13,item.getProductionDays());
                        ps.setObject(14,item.getVariantSizeId(),Types.BIGINT);

                        if(ps.executeUpdate() != 1)
                            throw new SQLException("Order item was not inserted.");
                    }
                }

                try(PreparedStatement ps = connection.prepareStatement(clearCartSql)){

                    ps.setLong(1,cartId);

                    if(ps.executeUpdate() != order.getItems().size())
                        throw new SQLException("Cart changed.");
                }

                connection.commit();

            }catch(SQLException | RuntimeException e){

                try{
                    connection.rollback();

                }catch(SQLException rollbackException){
                    duplicateOrder = false;
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }

            order.setId(orderId);
            order.setStatus("PENDING_PAYMENT");

            return new ExistingOrder(orderId,addressId,checkoutCouponCode);

        }catch(SQLException e){

            if(duplicateOrder){

                ExistingOrder existingOrder = this.getOrderByRequestKey(customerId,idempotencyKey);

                if(existingOrder != null)
                    return existingOrder;
            }

            System.err.println("Error creating order:");
            e.printStackTrace();

            return null;
        }
    }

    public List<Order> getOrdersByCustomerId(Long customerId){

        List<Order> orders = new ArrayList<>();

        String sql = "SELECT id,total_price,status,created_at FROM orders " +
                "WHERE customer_id = ? ORDER BY created_at DESC,id DESC";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setLong(1,customerId);

            try(ResultSet rs = ps.executeQuery()){

                while(rs.next()){
                    orders.add(mapOrder(rs));
                }
            }

        }catch(SQLException e){
            throw new DataAccessResourceFailureException("Could not list customer orders.",e);
        }

        return orders;
    }

    public Order getOrderByIdAndCustomerId(Long orderId,Long customerId){

        String orderSql = "SELECT id,total_price,status,created_at,shipping_address," +
                "shipping_company,tracking_number FROM orders WHERE id = ? AND customer_id = ?";

        String itemsSql = "SELECT oi.id,oi.variant_id,oi.quantity,oi.metal_type,oi.size_value," +
                "oi.size_unit,oi.engraving_text,oi.special_notes,oi.selling_price,oi.product_name," +
                "oi.variant_sku,oi.variant_specification,oi.stock_reserved,oi.production_days,oi.variant_size_id " +
                "FROM order_items oi JOIN orders o ON o.id = oi.order_id " +
                "WHERE o.id = ? AND o.customer_id = ? ORDER BY oi.id";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(orderSql);
            PreparedStatement itemsPs = connection.prepareStatement(itemsSql)){

            ps.setLong(1,orderId);
            ps.setLong(2,customerId);

            Order order;

            try(ResultSet rs = ps.executeQuery()){

                if(!rs.next())
                    return null;

                order = mapOrder(rs);

                order.setShippingAddress(rs.getString("shipping_address"));
                order.setShippingCompany(rs.getString("shipping_company"));
                order.setTrackingNumber(rs.getString("tracking_number"));
            }

            itemsPs.setLong(1,orderId);
            itemsPs.setLong(2,customerId);

            try(ResultSet rs = itemsPs.executeQuery()){

                while(rs.next()){

                    ProductVariant variant = new ProductVariant();
                    variant.setId(rs.getLong("variant_id"));

                    OrderItem item = new OrderItem();

                    item.setId(rs.getLong("id"));
                    item.setVariant(variant);
                    item.setQuantity(rs.getInt("quantity"));
                    item.setMetalType(rs.getString("metal_type"));
                    item.setSizeValue(rs.getBigDecimal("size_value"));
                    item.setSizeUnit(rs.getString("size_unit"));
                    item.setProductName(rs.getString("product_name"));
                    item.setVariantSku(rs.getString("variant_sku"));
                    item.setVariantSpecification(rs.getString("variant_specification"));
                    item.setStockReserved(rs.getInt("stock_reserved"));
                    item.setProductionDays(rs.getObject("production_days",Integer.class));
                    item.setVariantSizeId(rs.getObject("variant_size_id",Long.class));
                    item.setPriceAtPurchase(rs.getBigDecimal("selling_price"));
                    item.setEngravingText(rs.getString("engraving_text"));
                    item.setSpecialNotes(rs.getString("special_notes"));

                    order.getItems().add(item);
                }
            }

            return order;

        }catch(SQLException e){
            throw new DataAccessResourceFailureException("Could not fetch customer order.",e);
        }
    }

    private Order mapOrder(ResultSet rs) throws SQLException{

        Order order = new Order();

        order.setId(rs.getLong("id"));
        order.setTotalPrice(rs.getBigDecimal("total_price"));
        order.setStatus(rs.getString("status"));

        Timestamp createdAt = rs.getTimestamp("created_at");

        if(createdAt != null)
            order.setCreatedAt(createdAt.toLocalDateTime());

        return order;
    }

    public List<Long> getExpiredPendingOrderIds(int expirationMinutes){

        List<Long> orderIds = new ArrayList<>();

        String sql = "SELECT id FROM orders WHERE status = 'PENDING_PAYMENT' " +
                "AND idempotency_key IS NOT NULL " +
                "AND created_at <= TIMESTAMPADD(MINUTE,?,CURRENT_TIMESTAMP) " +
                "ORDER BY created_at,id LIMIT 100";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setInt(1,-expirationMinutes);

            try(ResultSet rs = ps.executeQuery()){

                while(rs.next()){
                    orderIds.add(rs.getLong("id"));
                }
            }

        }catch(SQLException e){
            e.printStackTrace();
        }

        return orderIds;
    }

    public boolean cancelPendingOrder(Long orderId,Long customerId){

        if(customerId == null)
            return false;

        return cancelPendingOrder(orderId,customerId,null);
    }

    public boolean cancelExpiredOrder(Long orderId,int expirationMinutes){

        if(expirationMinutes <= 0)
            return false;

        return cancelPendingOrder(orderId,null,expirationMinutes);
    }

    private boolean cancelPendingOrder(Long orderId,Long customerId,Integer expirationMinutes){

        String cancelOrderSql = "UPDATE orders SET status = 'CANCELLED' " +
                "WHERE id = ? AND status = 'PENDING_PAYMENT' " +
                "AND NOT EXISTS (SELECT 1 FROM payments " +
                "WHERE payments.order_id=orders.id AND payments.status='SUCCESS')" +
                (expirationMinutes == null
                        ? " AND customer_id = ?"
                        : " AND idempotency_key IS NOT NULL AND created_at <= TIMESTAMPADD(MINUTE,?,CURRENT_TIMESTAMP)");

        String cancelPaymentSql = "UPDATE payments SET status = 'FAILED'," +
                "error_code = 'ORDER_CANCELLED'," +
                "error_message = 'Order was cancelled before payment completion.' " +
                "WHERE order_id = ? AND status = 'PENDING'";

        String restoreStockSql = "UPDATE product_variants pv JOIN " +
                "(SELECT variant_id,SUM(stock_reserved) AS total_quantity FROM order_items " +
                "WHERE order_id = ? AND stock_reserved > 0 AND variant_size_id IS NULL " +
                "GROUP BY variant_id) oi ON oi.variant_id = pv.id " +
                "SET pv.stock_quantity = pv.stock_quantity + oi.total_quantity,pv.version=pv.version+1";

        String restoreSizeSql = "UPDATE product_variant_sizes s JOIN " +
                "(SELECT variant_size_id,SUM(stock_reserved) AS total_quantity FROM order_items " +
                "WHERE order_id=? AND stock_reserved>0 AND variant_size_id IS NOT NULL " +
                "GROUP BY variant_size_id) oi ON oi.variant_size_id=s.id " +
                "SET s.stock_quantity=s.stock_quantity+oi.total_quantity,s.version=s.version+1";

        try(Connection connection = this.dataSource.getConnection()){

            connection.setAutoCommit(false);

            try(PreparedStatement cancelPs = connection.prepareStatement(cancelOrderSql);
                PreparedStatement paymentPs = connection.prepareStatement(cancelPaymentSql);
                PreparedStatement stockPs = connection.prepareStatement(restoreStockSql);
                PreparedStatement sizePs = connection.prepareStatement(restoreSizeSql)){

                cancelPs.setLong(1,orderId);

                if(expirationMinutes != null)
                    cancelPs.setInt(2,-expirationMinutes);

                else if(customerId != null)
                    cancelPs.setLong(2,customerId);

                if(cancelPs.executeUpdate() != 1){
                    connection.rollback();
                    return false;
                }

                paymentPs.setLong(1,orderId);
                paymentPs.executeUpdate();

                stockPs.setLong(1,orderId);
                stockPs.executeUpdate();

                sizePs.setLong(1,orderId);
                sizePs.executeUpdate();

                connection.commit();

                return true;

            }catch(SQLException e){

                try{
                    connection.rollback();

                }catch(SQLException rollbackException){
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }

        }catch(SQLException e){

            System.err.println("Error cancelling order:");
            e.printStackTrace();

            return false;
        }
    }

    private boolean sameDecimal(BigDecimal a,BigDecimal b){
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    public static class ExistingOrder {

        private final Long orderId;
        private final Long addressId;
        private final String couponCode;

        public ExistingOrder(Long orderId,Long addressId,String couponCode){
            this.orderId = orderId;
            this.addressId = addressId;
            this.couponCode = couponCode;
        }

        public Long getOrderId(){
            return orderId;
        }

        public Long getAddressId(){
            return addressId;
        }

        public String getCouponCode(){
            return couponCode;
        }
    }
}