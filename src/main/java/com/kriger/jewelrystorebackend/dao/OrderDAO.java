package com.kriger.jewelrystorebackend.dao;

import com.kriger.jewelrystorebackend.models.Order;
import com.kriger.jewelrystorebackend.models.OrderItem;
import com.kriger.jewelrystorebackend.models.ProductVariant;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

@Repository
public class OrderDAO {
    private final DataSource dataSource;

    public OrderDAO(DataSource dataSource){
        this.dataSource = dataSource;
    }

    public ExistingOrder getOrderByRequestKey(Long customerId,String idempotencyKey){
        String sql = "SELECT id,checkout_address_id,checkout_coupon_code FROM orders WHERE customer_id = ? AND idempotency_key = ?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){
            ps.setLong(1,customerId);
            ps.setString(2,idempotencyKey);

            try(ResultSet rs = ps.executeQuery()){
                if(rs.next())
                    return new ExistingOrder(rs.getLong("id"),rs.getObject("checkout_address_id",Long.class),rs.getString("checkout_coupon_code"));
            }
        }catch(SQLException e){
            System.err.println("Error fetching order by request key:");
            e.printStackTrace();
            throw new DataAccessResourceFailureException("Could not look up order.",e);
        }

        return null;
    }

    public ExistingOrder createOrder(Order order,String idempotencyKey,Long addressId,String checkoutCouponCode){
        if(order == null || order.getItems() == null || order.getItems().isEmpty())
            return null;

        String addOrderSql = "INSERT INTO orders(customer_id,coupon_id,total_price,status,shipping_address,idempotency_key,checkout_address_id,checkout_coupon_code) VALUES(?,?,?,'PENDING_PAYMENT',?,?,?,?)";
        String reduceStockSql = "UPDATE product_variants SET stock_quantity = stock_quantity - ? WHERE id = ? AND stock_quantity >= ?";
        String addOrderItemSql = "INSERT INTO order_items(order_id,variant_id,quantity,metal_type,size_value,size_unit,engraving_text,special_notes,selling_price,goldsmith_cost) VALUES(?,?,?,?,?,?,?,?,?,?)";

        Long customerId = order.getCustomer().getId();
        boolean duplicateOrder = false;

        try(Connection connection = this.dataSource.getConnection()){
            connection.setAutoCommit(false);

            Long orderId;

            try{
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

                try(PreparedStatement stockPs = connection.prepareStatement(reduceStockSql);
                    PreparedStatement ps = connection.prepareStatement(addOrderItemSql)){
                    for(OrderItem item : order.getItems()){
                        if(item == null || item.getQuantity() == null || item.getQuantity() <= 0)
                            throw new SQLException("Invalid order item quantity.");

                        Long variantId = item.getVariant().getId();
                        int quantity = item.getQuantity();

                        stockPs.setInt(1,quantity);
                        stockPs.setLong(2,variantId);
                        stockPs.setInt(3,quantity);

                        if(stockPs.executeUpdate() != 1){
                            connection.rollback();
                            return null;
                        }

                        ps.setLong(1,orderId);
                        ps.setLong(2,variantId);
                        ps.setInt(3,quantity);
                        ps.setString(4,item.getMetalType());
                        ps.setBigDecimal(5,item.getSizeValue());
                        ps.setString(6,item.getSizeUnit());
                        ps.setString(7,item.getEngravingText());
                        ps.setString(8,item.getSpecialNotes());
                        ps.setBigDecimal(9,item.getPriceAtPurchase());
                        ps.setBigDecimal(10,item.getGoldsmithCost());

                        if(ps.executeUpdate() != 1)
                            throw new SQLException("Order item was not inserted.");
                    }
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
        String sql = "SELECT id,total_price,status,created_at FROM orders WHERE customer_id = ? ORDER BY created_at DESC,id DESC";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){
            ps.setLong(1,customerId);
            try(ResultSet rs = ps.executeQuery()){
                while(rs.next())
                    orders.add(mapOrder(rs));
            }
        }catch(SQLException e){
            throw new DataAccessResourceFailureException("Could not list customer orders.",e);
        }

        return orders;
    }

    public Order getOrderByIdAndCustomerId(Long orderId,Long customerId){
        String orderSql = "SELECT id,total_price,status,created_at,shipping_address,shipping_company,tracking_number FROM orders WHERE id = ? AND customer_id = ?";
        String itemsSql = "SELECT oi.id,oi.variant_id,oi.quantity,oi.metal_type,oi.size_value,oi.size_unit,oi.engraving_text,oi.special_notes,oi.selling_price FROM order_items oi JOIN orders o ON o.id = oi.order_id WHERE o.id = ? AND o.customer_id = ? ORDER BY oi.id";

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
                    item.setEngravingText(rs.getString("engraving_text"));
                    item.setSpecialNotes(rs.getString("special_notes"));
                    item.setPriceAtPurchase(rs.getBigDecimal("selling_price"));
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
        String sql = "SELECT id FROM orders WHERE status = 'PENDING_PAYMENT' AND idempotency_key IS NOT NULL AND created_at <= TIMESTAMPADD(MINUTE,?,CURRENT_TIMESTAMP) ORDER BY created_at,id LIMIT 100";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){
            ps.setInt(1,-expirationMinutes);
            try(ResultSet rs = ps.executeQuery()){
                while(rs.next())
                    orderIds.add(rs.getLong("id"));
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
        String cancelOrderSql = "UPDATE orders SET status = 'CANCELLED' WHERE id = ? AND status = 'PENDING_PAYMENT'" +
                (expirationMinutes == null ? " AND customer_id = ?" : " AND idempotency_key IS NOT NULL AND created_at <= TIMESTAMPADD(MINUTE,?,CURRENT_TIMESTAMP)");
        String restoreStockSql = "UPDATE product_variants pv JOIN (SELECT variant_id,SUM(quantity) AS total_quantity FROM order_items WHERE order_id = ? GROUP BY variant_id) oi ON oi.variant_id = pv.id SET pv.stock_quantity = pv.stock_quantity + oi.total_quantity";

        try(Connection connection = this.dataSource.getConnection()){
            connection.setAutoCommit(false);

            try(PreparedStatement cancelPs = connection.prepareStatement(cancelOrderSql);
                PreparedStatement stockPs = connection.prepareStatement(restoreStockSql)){
                cancelPs.setLong(1,orderId);
                if(expirationMinutes == null)
                    cancelPs.setLong(2,customerId);
                else
                    cancelPs.setInt(2,-expirationMinutes);

                if(cancelPs.executeUpdate() != 1){
                    connection.rollback();
                    return false;
                }

                stockPs.setLong(1,orderId);
                if(stockPs.executeUpdate() == 0){
                    connection.rollback();
                    return false;
                }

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
