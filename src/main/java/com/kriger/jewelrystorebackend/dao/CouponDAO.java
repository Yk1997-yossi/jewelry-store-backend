package com.kriger.jewelrystorebackend.dao;

import com.kriger.jewelrystorebackend.models.Coupon;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Repository
public class CouponDAO {

    public static final ZoneId COUPON_ZONE = ZoneId.of("Asia/Jerusalem");

    private final DataSource dataSource;

    public CouponDAO(DataSource dataSource){
        this.dataSource = dataSource;
    }

    public Coupon getCouponByCode(String code){

        String sql = "SELECT id,code,discount_type,discount_value,valid_from,valid_until,is_active,created_at,updated_at FROM coupons WHERE code = ?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setString(1,code);

            try(ResultSet rs = ps.executeQuery()){
                if(rs.next())
                    return mapCoupon(rs);
            }

        }catch(SQLException e){
            System.err.println("Error fetching coupon by code:");
            e.printStackTrace();
        }

        return null;
    }

    public Coupon getCouponById(Long id){

        String sql = "SELECT id,code,discount_type,discount_value,valid_from,valid_until,is_active,created_at,updated_at FROM coupons WHERE id = ?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setLong(1,id);

            try(ResultSet rs = ps.executeQuery()){
                if(rs.next())
                    return mapCoupon(rs);
            }

        }catch(SQLException e){
            System.err.println("Error fetching coupon by ID:");
            e.printStackTrace();
        }

        return null;
    }

    public List<Coupon> getAllCoupons(){

        List<Coupon> couponList = new ArrayList<>();

        String sql = "SELECT id,code,discount_type,discount_value,valid_from,valid_until,is_active,created_at,updated_at FROM coupons ORDER BY id DESC";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql);
            ResultSet rs = ps.executeQuery()){

            while(rs.next())
                couponList.add(mapCoupon(rs));

        }catch(SQLException e){
            System.err.println("Error fetching coupons from database:");
            e.printStackTrace();
            return null;
        }

        return couponList;
    }

    public int addCoupon(Coupon coupon){

        String sql = "INSERT INTO coupons(code,discount_type,discount_value,valid_from,valid_until,is_active) VALUES(?,?,?,?,?,COALESCE(?,DEFAULT(is_active)))";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){

            ps.setString(1,coupon.getCode());
            ps.setString(2,coupon.getDiscountType());
            ps.setBigDecimal(3,coupon.getDiscountValue());
            ps.setTimestamp(4,toTimestamp(coupon.getValidFrom()));
            ps.setTimestamp(5,toTimestamp(coupon.getValidUntil()));

            if(coupon.getIsActive() == null)
                ps.setNull(6,Types.BOOLEAN);
            else
                ps.setBoolean(6,coupon.getIsActive());

            int rowsAffected = ps.executeUpdate();

            if(rowsAffected > 0){
                try(ResultSet rs = ps.getGeneratedKeys()){
                    if(rs.next())
                        coupon.setId(rs.getLong(1));
                }
            }

            return rowsAffected;

        }catch(SQLException e){
            System.err.println("Error adding coupon:");
            e.printStackTrace();
            return 0;
        }
    }

    public int updateCoupon(Coupon coupon){

        String sql = "UPDATE coupons SET code = ?,discount_type = ?,discount_value = ?,valid_from = ?,valid_until = ?,is_active = ? WHERE id = ?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setString(1,coupon.getCode());
            ps.setString(2,coupon.getDiscountType());
            ps.setBigDecimal(3,coupon.getDiscountValue());
            ps.setTimestamp(4,toTimestamp(coupon.getValidFrom()));
            ps.setTimestamp(5,toTimestamp(coupon.getValidUntil()));

            if(coupon.getIsActive() == null)
                ps.setNull(6,Types.BOOLEAN);
            else
                ps.setBoolean(6,coupon.getIsActive());

            ps.setLong(7,coupon.getId());

            return ps.executeUpdate();

        }catch(SQLException e){
            System.err.println("Error updating coupon:");
            e.printStackTrace();
            return 0;
        }
    }

    public String getCouponValidityStatus(Long id,String code){

        String sql = "SELECT CASE " +
                "WHEN is_active IS NULL OR is_active = 0 THEN 'INACTIVE' " +
                "WHEN valid_from IS NOT NULL AND valid_from > CURRENT_TIMESTAMP THEN 'NOT_STARTED' " +
                "WHEN valid_until IS NOT NULL AND valid_until <= CURRENT_TIMESTAMP THEN 'EXPIRED' " +
                "ELSE 'VALID' END AS coupon_status " +
                "FROM coupons WHERE id = ? AND code = ?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setLong(1,id);
            ps.setString(2,code);

            try(ResultSet rs = ps.executeQuery()){

                if(rs.next())
                    return rs.getString("coupon_status");
            }

        }catch(SQLException e){
            e.printStackTrace();
            return "DATABASE_ERROR";
        }

        return "NOT_FOUND";
    }

    private Coupon mapCoupon(ResultSet rs) throws SQLException{

        Coupon coupon = new Coupon();

        coupon.setId(rs.getLong("id"));
        coupon.setCode(rs.getString("code"));
        coupon.setDiscountType(rs.getString("discount_type"));
        coupon.setDiscountValue(rs.getBigDecimal("discount_value"));

        boolean isActive = rs.getBoolean("is_active");

        coupon.setIsActive(rs.wasNull() ? null : isActive);

        coupon.setValidFrom(toLocalDateTime(rs.getTimestamp("valid_from")));
        coupon.setValidUntil(toLocalDateTime(rs.getTimestamp("valid_until")));
        coupon.setCreatedAt(toLocalDateTime(rs.getTimestamp("created_at")));
        coupon.setUpdatedAt(toLocalDateTime(rs.getTimestamp("updated_at")));

        return coupon;
    }

    private Timestamp toTimestamp(LocalDateTime dateTime){

        if(dateTime == null)
            return null;

        return Timestamp.from(dateTime.atZone(COUPON_ZONE).toInstant());
    }

    private LocalDateTime toLocalDateTime(Timestamp timestamp){

        if(timestamp == null)
            return null;

        return LocalDateTime.ofInstant(timestamp.toInstant(),COUPON_ZONE);
    }
}