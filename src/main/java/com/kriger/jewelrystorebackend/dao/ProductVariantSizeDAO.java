package com.kriger.jewelrystorebackend.dao;

import com.kriger.jewelrystorebackend.models.ProductVariantSize;
import org.springframework.stereotype.Repository;
import org.springframework.dao.DataAccessResourceFailureException;

import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

@Repository
public class ProductVariantSizeDAO {

    private final DataSource dataSource;

    public ProductVariantSizeDAO(DataSource dataSource){
        this.dataSource = dataSource;
    }

    public static ProductVariantSize map(ResultSet rs) throws SQLException{

        ProductVariantSize size = new ProductVariantSize();

        size.setId(rs.getLong("id"));
        size.setVariantId(rs.getLong("variant_id"));
        size.setSizeValue(rs.getBigDecimal("size_value"));
        size.setStockQuantity(rs.getInt("stock_quantity"));
        size.setIsActive(rs.getBoolean("is_active"));
        size.setVersion(rs.getLong("version"));

        return size;
    }

    public ProductVariantSize getById(Long id,Long variantId){

        try(Connection c = dataSource.getConnection();
            PreparedStatement ps = c.prepareStatement(
                    "SELECT * FROM product_variant_sizes WHERE id=? AND variant_id=?")){

            ps.setLong(1,id);
            ps.setLong(2,variantId);

            try(ResultSet rs = ps.executeQuery()){
                return rs.next()?map(rs):null;
            }

        }catch(SQLException e){
            throw new DataAccessResourceFailureException("Could not read size",e);
        }
    }

    public List<ProductVariantSize> getSizes(Long variantId,boolean includeInactive){

        List<ProductVariantSize> sizes = new ArrayList<>();

        String sql = "SELECT * FROM product_variant_sizes WHERE variant_id=?" +
                (includeInactive?"":" AND is_active=1") +
                " ORDER BY size_value,id";

        try(Connection c = dataSource.getConnection();
            PreparedStatement ps = c.prepareStatement(sql)){

            ps.setLong(1,variantId);

            try(ResultSet rs = ps.executeQuery()){
                while(rs.next())
                    sizes.add(map(rs));
            }

            return sizes;

        }catch(SQLException e){
            throw new DataAccessResourceFailureException("Could not list sizes",e);
        }
    }

    public boolean hasActiveSize(Long variantId){

        try(Connection c = dataSource.getConnection();
            PreparedStatement ps = c.prepareStatement(
                    "SELECT 1 FROM product_variant_sizes " +
                            "WHERE variant_id=? AND is_active=1 LIMIT 1")){

            ps.setLong(1,variantId);

            try(ResultSet rs = ps.executeQuery()){
                return rs.next();
            }

        }catch(SQLException e){
            throw new DataAccessResourceFailureException("Could not check sizes",e);
        }
    }

    public int addSize(ProductVariantSize size){

        String sql = "INSERT INTO product_variant_sizes" +
                "(variant_id,size_value,stock_quantity,is_active) VALUES(?,?,?,?)";

        try(Connection c = dataSource.getConnection()){

            c.setAutoCommit(false);

            try{

                try(PreparedStatement lock = c.prepareStatement(
                        "SELECT size_unit FROM product_variants WHERE id=? FOR UPDATE")){

                    lock.setLong(1,size.getVariantId());

                    try(ResultSet rs = lock.executeQuery()){

                        if(!rs.next() || rs.getString("size_unit")==null){
                            c.rollback();
                            return 0;
                        }
                    }
                }

                try(PreparedStatement ps = c.prepareStatement(
                        sql,Statement.RETURN_GENERATED_KEYS)){

                    ps.setLong(1,size.getVariantId());
                    ps.setBigDecimal(2,size.getSizeValue());
                    ps.setInt(3,size.getStockQuantity());
                    ps.setBoolean(4,size.getIsActive());

                    if(ps.executeUpdate()!=1){
                        c.rollback();
                        return 0;
                    }

                    try(ResultSet rs = ps.getGeneratedKeys()){

                        if(!rs.next())
                            throw new SQLException("Size ID not generated");

                        size.setId(rs.getLong(1));
                        size.setVersion(0L);
                    }
                }

                c.commit();

                return 1;

            }catch(SQLException | RuntimeException e){
                c.rollback();
                throw e;
            }

        }catch(SQLException e){
            return 0;
        }
    }

    public int updateSize(ProductVariantSize size){

        try(Connection c = dataSource.getConnection();
            PreparedStatement ps = c.prepareStatement(
                    "UPDATE product_variant_sizes SET " +
                            "stock_quantity=?,is_active=?,version=version+1 " +
                            "WHERE id=? AND variant_id=? AND version=?")){

            ps.setInt(1,size.getStockQuantity());
            ps.setBoolean(2,size.getIsActive());
            ps.setLong(3,size.getId());
            ps.setLong(4,size.getVariantId());
            ps.setLong(5,size.getVersion());

            return ps.executeUpdate();

        }catch(SQLException e){
            return 0;
        }
    }

    public int archiveSize(Long id,Long variantId){

        try(Connection c = dataSource.getConnection();
            PreparedStatement ps = c.prepareStatement(
                    "UPDATE product_variant_sizes SET " +
                            "is_active=0,version=version+1 " +
                            "WHERE id=? AND variant_id=?")){

            ps.setLong(1,id);
            ps.setLong(2,variantId);

            return ps.executeUpdate();

        }catch(SQLException e){
            return 0;
        }
    }
}