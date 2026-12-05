package com.kriger.jewelrystorebackend.dao;

import com.kriger.jewelrystorebackend.models.Order;
import com.kriger.jewelrystorebackend.models.OrderItem;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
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
        String sql = "SELECT id,checkout_address_id FROM orders WHERE customer_id = ? AND idempotency_key = ?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){
            ps.setLong(1,customerId);
            ps.setString(2,idempotencyKey);

            try(ResultSet rs = ps.executeQuery()){
                if(rs.next())
                    return new ExistingOrder(rs.getLong("id"),rs.getObject("checkout_address_id",Long.class));
            }
        }catch(SQLException e){
            System.err.println("Error fetching order by request key:");
            e.printStackTrace();
            throw new DataAccessResourceFailureException("Could not look up order.",e);
        }

        return null;
    }

    public ExistingOrder createOrder(Order order,String idempotencyKey,Long addressId){
        if(order == null || order.getItems() == null || order.getItems().isEmpty())
            return null;

        String addOrderSql = "INSERT INTO orders(customer_id,coupon_id,total_price,status,shipping_address,idempotency_key,checkout_address_id) VALUES(?,?,?,'PENDING_PAYMENT',?,?,?)";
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
            return new ExistingOrder(orderId,addressId);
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

        public ExistingOrder(Long orderId,Long addressId){
            this.orderId = orderId;
            this.addressId = addressId;
        }

        public Long getOrderId(){
            return orderId;
        }

        public Long getAddressId(){
            return addressId;
        }
    }
}
