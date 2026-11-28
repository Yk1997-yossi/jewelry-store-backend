package com.kriger.jewelrystorebackend.dao;

import com.kriger.jewelrystorebackend.models.Order;
import com.kriger.jewelrystorebackend.models.OrderItem;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;

@Repository
public class OrderDAO {
    private final DataSource dataSource;

    public OrderDAO(DataSource dataSource){
        this.dataSource = dataSource;
    }

    public Long createOrder(Order order){
        if(order == null || order.getItems() == null || order.getItems().isEmpty())
            return null;

        String addOrderSql = "INSERT INTO orders(customer_id,coupon_id,total_price,status,shipping_address) VALUES(?,?,?,'PENDING_PAYMENT',?)";
        String reduceStockSql = "UPDATE product_variants SET stock_quantity = stock_quantity - ? WHERE id = ? AND stock_quantity >= ?";
        String addOrderItemSql = "INSERT INTO order_items(order_id,variant_id,quantity,metal_type,size_value,size_unit,engraving_text,special_notes,selling_price,goldsmith_cost) VALUES(?,?,?,?,?,?,?,?,?,?)";

        try(Connection connection = this.dataSource.getConnection()){
            connection.setAutoCommit(false);

            Long orderId;

            try{
                try(PreparedStatement ps = connection.prepareStatement(addOrderSql,Statement.RETURN_GENERATED_KEYS)){
                    ps.setLong(1,order.getCustomer().getId());

                    if(order.getCoupon() == null)
                        ps.setNull(2,Types.BIGINT);
                    else
                        ps.setLong(2,order.getCoupon().getId());

                    ps.setBigDecimal(3,order.getTotalPrice());
                    ps.setString(4,order.getShippingAddress());

                    if(ps.executeUpdate() != 1)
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
                    e.addSuppressed(rollbackException);
                }
                throw e;
            }

            order.setId(orderId);
            order.setStatus("PENDING_PAYMENT");
            return orderId;
        }catch(SQLException e){
            System.err.println("Error creating order:");
            e.printStackTrace();
            return null;
        }
    }
}