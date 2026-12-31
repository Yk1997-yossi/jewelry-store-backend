package com.kriger.jewelrystorebackend.dao;

import com.kriger.jewelrystorebackend.models.ProductVariant;
import com.kriger.jewelrystorebackend.models.Product;
import com.kriger.jewelrystorebackend.models.ProductVariantSize;
import com.kriger.jewelrystorebackend.utils.VariantSelection;
import java.sql.*;

final class LockedInventory {

    final ProductVariant variant;
    final ProductVariantSize size;
    final String productName;
    final Product product;

    private LockedInventory(ProductVariant variant,
                            ProductVariantSize size,
                            String productName,
                            Product product){

        this.variant = variant;
        this.size = size;
        this.productName = productName;
        this.product = product;
    }

    static LockedInventory read(Connection c,Long variantId,Long sizeId)
            throws SQLException{

        ProductVariant variant;
        String name;
        Product product = new Product();

        try(PreparedStatement ps = c.prepareStatement(
                "SELECT v.*,p.name AS product_name,p.is_active AS product_active," +
                        ProductDAO.SPEC_COLUMNS +
                        " FROM product_variants v JOIN products p " +
                        "ON p.id=v.product_id WHERE v.id=? FOR UPDATE")){

            ps.setLong(1,variantId);

            try(ResultSet rs = ps.executeQuery()){

                if(!rs.next() || !rs.getBoolean("product_active"))
                    return null;

                variant = ProductVariantDAO.mapVariant(rs);
                name = rs.getString("product_name");

                ProductDAO.mapSpecification(rs,product);

                if(product.getFixedDiamondsCount() == null)
                    return null;
            }
        }

        ProductVariantSize size = null;

        if(sizeId != null){

            try(PreparedStatement ps = c.prepareStatement(
                    "SELECT * FROM product_variant_sizes " +
                            "WHERE id=? AND variant_id=? FOR UPDATE")){

                ps.setLong(1,sizeId);
                ps.setLong(2,variantId);

                try(ResultSet rs = ps.executeQuery()){

                    if(!rs.next())
                        return null;

                    size = ProductVariantSizeDAO.map(rs);
                }
            }
        }

        if(!VariantSelection.validOption(variant,size))
            return null;

        return new LockedInventory(variant,size,name,product);
    }

    int stock(){
        return size == null ?
                variant.getStockQuantity() : size.getStockQuantity();
    }

    int reserve(int quantity){
        return VariantSelection.reserveQuantity(variant,quantity,stock());
    }

    boolean deduct(Connection c,int amount) throws SQLException{

        if(amount == 0)
            return true;

        String sql = size == null ?
                "UPDATE product_variants SET stock_quantity=stock_quantity-?," +
                        "version=version+1 WHERE id=? AND stock_quantity>=?" :

                "UPDATE product_variant_sizes SET stock_quantity=stock_quantity-?," +
                        "version=version+1 WHERE id=? AND stock_quantity>=?";

        try(PreparedStatement ps = c.prepareStatement(sql)){

            ps.setInt(1,amount);
            ps.setLong(2,size == null ? variant.getId() : size.getId());
            ps.setInt(3,amount);

            return ps.executeUpdate() == 1;
        }
    }
}