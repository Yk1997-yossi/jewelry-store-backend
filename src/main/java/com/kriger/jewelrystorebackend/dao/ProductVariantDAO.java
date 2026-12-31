package com.kriger.jewelrystorebackend.dao;

import com.kriger.jewelrystorebackend.models.ProductVariant;
import com.kriger.jewelrystorebackend.models.Color;
import com.kriger.jewelrystorebackend.models.GoldPurity;
import com.kriger.jewelrystorebackend.models.SizeUnit;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

@Repository
public class ProductVariantDAO {

    private final DataSource dataSource;

    public ProductVariantDAO(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public int addVariant(ProductVariant variant){

        String sql = "INSERT INTO product_variants (" +
                "product_id,price,stock_quantity,sku,gold_purity," +
                "gold_color,size_unit,made_to_order,production_days," +
                "is_active,created_at,updated_at) " +
                "VALUES(?,?,?,?,?,?,?,?,?,?,NOW(),NOW())";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(
                    sql,Statement.RETURN_GENERATED_KEYS)){

            ps.setLong(1,variant.getProductId());
            ps.setBigDecimal(2,variant.getPrice());
            ps.setInt(3,variant.getStockQuantity());
            ps.setString(4,variant.getSku());
            ps.setInt(5,Integer.parseInt(variant.getGoldPurity().name().substring(1)));
            ps.setString(6,variant.getGoldColor()==null?null:variant.getGoldColor().name());
            ps.setString(7,variant.getSizeUnit()==null?null:variant.getSizeUnit().name());
            ps.setObject(8,variant.getMadeToOrder());
            ps.setObject(9,variant.getProductionDays());
            ps.setObject(10,variant.getIsActive());

            int rowsAffected = ps.executeUpdate();

            if(rowsAffected > 0){
                try(ResultSet rs = ps.getGeneratedKeys()){
                    if(rs.next())
                        variant.setId(rs.getLong(1));
                }
            }

            return rowsAffected;

        }catch(SQLException e){

            if(e.getErrorCode()==1062)
                return -1;

            e.printStackTrace();
            return 0;
        }
    }

    public List<ProductVariant> getVariantsByProductId(Long productId){

        List<ProductVariant> variantList = new ArrayList<>();

        String sql = "SELECT id,product_id,price,stock_quantity,sku," +
                "gold_purity,gold_color,size_unit,made_to_order," +
                "production_days,is_active,version,created_at,updated_at " +
                "FROM product_variants WHERE product_id = ?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setLong(1,productId);

            ResultSet rs = ps.executeQuery();

            while(rs.next()){
                ProductVariant variant = mapVariant(rs);
                variantList.add(variant);
            }

        }catch(SQLException e){
            e.printStackTrace();
            return null;
        }

        return variantList;
    }

    public ProductVariant getVariantById(Long id){

        ProductVariant variant = null;

        String sql = "SELECT id,product_id,price,stock_quantity,sku," +
                "gold_purity,gold_color,size_unit,made_to_order," +
                "production_days,is_active,version,created_at,updated_at " +
                "FROM product_variants WHERE id = ?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setLong(1,id);

            ResultSet rs = ps.executeQuery();

            if(rs.next()){
                variant = mapVariant(rs);
            }

        }catch(SQLException e){
            e.printStackTrace();
        }

        return variant;
    }

    public int updateVariant(ProductVariant variant){

        String sql = "UPDATE product_variants SET " +
                "price=?,stock_quantity=?,sku=?,gold_purity=?," +
                "gold_color=?,size_unit=?,made_to_order=?," +
                "production_days=?,is_active=?,updated_at=NOW()," +
                "version=version+1 WHERE id=? AND version=?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setBigDecimal(1,variant.getPrice());
            ps.setInt(2,variant.getStockQuantity());
            ps.setString(3,variant.getSku());
            ps.setInt(4,Integer.parseInt(variant.getGoldPurity().name().substring(1)));
            ps.setString(5,variant.getGoldColor()==null?null:variant.getGoldColor().name());
            ps.setString(6,variant.getSizeUnit()==null?null:variant.getSizeUnit().name());
            ps.setObject(7,variant.getMadeToOrder());
            ps.setObject(8,variant.getProductionDays());
            ps.setObject(9,variant.getIsActive());
            ps.setLong(10,variant.getId());
            ps.setLong(11,variant.getVersion());

            return ps.executeUpdate();

        }catch(SQLException e){

            if(e.getErrorCode()==1062)
                return -1;

            e.printStackTrace();
            return -2;
        }
    }

    public int removeVariantById(Long id){

        String sql = "UPDATE product_variants " +
                "SET is_active=0,version=version+1 WHERE id=?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setLong(1,id);

            return ps.executeUpdate();

        }catch(SQLException e){
            e.printStackTrace();
            return 0;
        }
    }

    public static ProductVariant mapVariant(ResultSet rs) throws SQLException{

        ProductVariant variant = new ProductVariant();

        variant.setId(rs.getLong("id"));
        variant.setProductId(rs.getLong("product_id"));
        variant.setPrice(rs.getBigDecimal("price"));
        variant.setStockQuantity(rs.getInt("stock_quantity"));
        variant.setSku(rs.getString("sku"));

        variant.setGoldPurity(
                GoldPurity.valueOf("K"+rs.getInt("gold_purity")));

        variant.setGoldColor(
                Color.valueOf(rs.getString("gold_color")));

        String sizeUnit = rs.getString("size_unit");

        if(sizeUnit != null)
            variant.setSizeUnit(SizeUnit.valueOf(sizeUnit));

        variant.setMadeToOrder(rs.getBoolean("made_to_order"));
        variant.setProductionDays(rs.getObject("production_days",Integer.class));
        variant.setIsActive(rs.getBoolean("is_active"));
        variant.setVersion(rs.getLong("version"));

        if(rs.getTimestamp("created_at") != null){
            variant.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        }

        if(rs.getTimestamp("updated_at") != null){
            variant.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
        }

        return variant;
    }
}