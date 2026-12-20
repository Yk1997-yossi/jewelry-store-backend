package com.kriger.jewelrystorebackend.dao;
import com.kriger.jewelrystorebackend.models.Order;
import com.kriger.jewelrystorebackend.models.Payment;
import com.kriger.jewelrystorebackend.models.PaymentStatus;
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
import java.util.ArrayList;
import java.util.List;

@Repository
public class PaymentDAO {
    private final DataSource dataSource;

    public PaymentDAO(DataSource dataSource){
        this.dataSource = dataSource;
    }

    public Payment getPaymentById(Long paymentId){
        String sql = "SELECT id,order_id,transaction_id,amount,status,error_code,error_message,created_at,updated_at FROM payments WHERE id = ?";
        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){
            ps.setLong(1,paymentId);

            try(ResultSet rs = ps.executeQuery()){
                if(rs.next())
                    return mapPayment(rs);
            }
        }catch(SQLException e){
            throw new DataAccessResourceFailureException("Could not fetch payment by ID.",e);
        }
        return null;
    }

    public List<Payment> getPaymentsByOrderId(Long orderId){
        List<Payment> paymentList = new ArrayList<>();
        String sql = "SELECT id,order_id,transaction_id,amount,status,error_code,error_message,created_at,updated_at FROM payments WHERE order_id = ? ORDER BY id DESC";
        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){
            ps.setLong(1,orderId);
            try(ResultSet rs = ps.executeQuery()){
                while(rs.next())
                    paymentList.add(mapPayment(rs));
            }
        }catch(SQLException e){
            throw new DataAccessResourceFailureException("Could not fetch payments by order ID.",e);
        }
        return paymentList;
    }

    public Long getOrCreatePendingPayment(Long orderId,Long customerId){
        String orderSql = "SELECT total_price FROM orders WHERE id = ? AND customer_id = ? AND status = 'PENDING_PAYMENT' AND total_price > 0 FOR UPDATE";
        String pendingPaymentSql = "SELECT id FROM payments WHERE order_id = ? AND status = 'PENDING' ORDER BY id DESC LIMIT 1 FOR UPDATE";
        String insertPaymentSql = "INSERT INTO payments(order_id,amount,status) VALUES(?,?,?)";
        try(Connection connection = this.dataSource.getConnection()){
            connection.setAutoCommit(false);
            try{
                BigDecimal amount;
                try(PreparedStatement ps = connection.prepareStatement(orderSql)){
                    ps.setLong(1,orderId);
                    ps.setLong(2,customerId);
                    try(ResultSet rs = ps.executeQuery()){
                        amount = rs.next() ? rs.getBigDecimal("total_price") : null;
                    }
                }
                if(amount == null){
                    connection.commit();
                    return null;
                }
                Long paymentId = null;
                try(PreparedStatement ps = connection.prepareStatement(pendingPaymentSql)){
                    ps.setLong(1,orderId);
                    try(ResultSet rs = ps.executeQuery()){
                        if(rs.next())
                            paymentId = rs.getLong("id");
                    }
                }
                if(paymentId == null){
                    try(PreparedStatement ps = connection.prepareStatement(insertPaymentSql,Statement.RETURN_GENERATED_KEYS)){
                        ps.setLong(1,orderId);
                        ps.setBigDecimal(2,amount);
                        ps.setString(3,PaymentStatus.PENDING.name());
                        if(ps.executeUpdate() != 1)
                            throw new SQLException("Payment attempt was not inserted.");
                        try(ResultSet rs = ps.getGeneratedKeys()){
                            if(!rs.next())
                                throw new SQLException("Payment attempt ID was not generated.");
                            paymentId = rs.getLong(1);
                        }
                    }
                }
                connection.commit();
                return paymentId;
            }catch(SQLException | RuntimeException e){
                try{
                    connection.rollback();
                }catch(SQLException rollbackException){
                    e.addSuppressed(rollbackException);
                }
                throw e;
            }
        }catch(SQLException e){
            throw new DataAccessResourceFailureException("Could not get or create pending payment.",e);
        }
    }

    private Payment mapPayment(ResultSet rs) throws SQLException{
        Payment payment = new Payment();
        payment.setId(rs.getLong("id"));
        Order order = new Order();
        order.setId(rs.getLong("order_id"));
        payment.setOrder(order);
        payment.setTransactionId(rs.getString("transaction_id"));
        payment.setAmount(rs.getBigDecimal("amount"));
        String status = rs.getString("status");
        if(status != null)
            payment.setStatus(PaymentStatus.valueOf(status));
        payment.setErrorCode(rs.getString("error_code"));
        payment.setErrorMessage(rs.getString("error_message"));
        Timestamp createdAt = rs.getTimestamp("created_at");
        if(createdAt != null)
            payment.setCreatedAt(createdAt.toLocalDateTime());
        Timestamp updatedAt = rs.getTimestamp("updated_at");
        if(updatedAt != null)
            payment.setUpdatedAt(updatedAt.toLocalDateTime());
        return payment;
    }
}