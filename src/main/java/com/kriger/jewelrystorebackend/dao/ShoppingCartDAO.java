package com.kriger.jewelrystorebackend.dao;

import com.kriger.jewelrystorebackend.models.*;
import com.kriger.jewelrystorebackend.utils.VariantSelection;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

@Repository
public class ShoppingCartDAO {

    private final DataSource dataSource;

    public ShoppingCartDAO(DataSource dataSource){
        this.dataSource = dataSource;
    }

    private static final String ITEM_SELECT =
            "SELECT ci.id AS cart_item_id,ci.variant_size_id,ci.metal_type," +
                    "ci.size_value AS selected_value,ci.size_unit AS selected_unit,ci.quantity," +
                    "v.*,s.id AS selected_size_id,s.size_value AS option_value," +
                    "s.stock_quantity AS option_stock,s.is_active AS option_active," +
                    "s.version AS option_version " +
                    "FROM cart_items ci JOIN product_variants v ON ci.variant_id=v.id " +
                    "LEFT JOIN product_variant_sizes s " +
                    "ON s.id=ci.variant_size_id AND s.variant_id=ci.variant_id ";

    public int addShoppingCart(Long customerId){

        try(Connection c = dataSource.getConnection();
            PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO shopping_cart(customer_id) VALUES(?) " +
                            "ON DUPLICATE KEY UPDATE customer_id=customer_id")){

            ps.setLong(1,customerId);

            return ps.executeUpdate();

        }catch(SQLException e){
            e.printStackTrace();
            return 0;
        }
    }

    public ShoppingCart getShoppingCartByCustomerId(Long customerId){

        try(Connection c = dataSource.getConnection()){

            ShoppingCart cart = new ShoppingCart();

            try(PreparedStatement ps = c.prepareStatement(
                    "SELECT id,customer_id FROM shopping_cart WHERE customer_id=?")){

                ps.setLong(1,customerId);

                try(ResultSet rs = ps.executeQuery()){

                    if(!rs.next())
                        return null;

                    cart.setId(rs.getLong("id"));

                    Customer customer = new Customer();
                    customer.setId(rs.getLong("customer_id"));
                    cart.setCustomer(customer);
                }
            }

            cart.setItems(readItems(c,cart.getId()));

            return cart;

        }catch(SQLException e){
            e.printStackTrace();
            return null;
        }
    }

    public List<CartItem> getAllCartItemsByCartId(Long cartId){

        try(Connection c = dataSource.getConnection()){
            return readItems(c,cartId);

        }catch(SQLException e){
            e.printStackTrace();
            return null;
        }
    }

    private List<CartItem> readItems(Connection c,Long cartId)
            throws SQLException{

        List<CartItem> items = new ArrayList<>();

        try(PreparedStatement ps = c.prepareStatement(
                ITEM_SELECT + " WHERE ci.cart_id=? ORDER BY ci.id")){

            ps.setLong(1,cartId);

            try(ResultSet rs = ps.executeQuery()){

                while(rs.next())
                    items.add(mapItem(rs));
            }
        }

        return items;
    }

    private CartItem mapItem(ResultSet rs) throws SQLException{

        CartItem item = new CartItem();

        item.setId(rs.getLong("cart_item_id"));

        ProductVariant variant = ProductVariantDAO.mapVariant(rs);

        item.setVariant(variant);
        item.setVariantSizeId(rs.getObject("variant_size_id",Long.class));

        if(rs.getObject("selected_size_id",Long.class) != null){

            ProductVariantSize size = new ProductVariantSize();

            size.setId(rs.getLong("selected_size_id"));
            size.setVariantId(variant.getId());
            size.setSizeValue(rs.getBigDecimal("option_value"));
            size.setStockQuantity(rs.getInt("option_stock"));
            size.setIsActive(rs.getBoolean("option_active"));
            size.setVersion(rs.getLong("option_version"));

            item.setVariantSize(size);
        }

        item.setMetalType(rs.getString("metal_type"));
        item.setSizeValue(rs.getBigDecimal("selected_value"));
        item.setSizeUnit(rs.getString("selected_unit"));
        item.setQuantity(rs.getInt("quantity"));

        return item;
    }

    private boolean lockCart(Connection c,Long cartId) throws SQLException{

        try(PreparedStatement ps = c.prepareStatement(
                "SELECT id FROM shopping_cart WHERE id=? FOR UPDATE")){

            ps.setLong(1,cartId);

            try(ResultSet rs = ps.executeQuery()){
                return rs.next();
            }
        }
    }

    public int addCartItem(Long cartId,CartItem item){

        try(Connection c = dataSource.getConnection()){

            c.setAutoCommit(false);

            try{

                if(!lockCart(c,cartId)){
                    c.rollback();
                    return 0;
                }

                LockedInventory selected = LockedInventory.read(
                        c,item.getVariant().getId(),item.getVariantSizeId());

                if(selected == null ||
                        !VariantSelection.matchesSnapshot(
                                selected.variant,selected.size,
                                item.getMetalType(),item.getSizeValue(),
                                item.getSizeUnit())){

                    c.rollback();
                    return 0;
                }

                Long existing = null;
                long total = item.getQuantity();
                int lineQuantity = 0;

                try(PreparedStatement ps = c.prepareStatement(
                        "SELECT id,quantity,metal_type,size_value,size_unit " +
                                "FROM cart_items WHERE cart_id=? AND variant_id=? " +
                                "AND variant_size_id <=> ? ORDER BY id FOR UPDATE")){

                    ps.setLong(1,cartId);
                    ps.setLong(2,selected.variant.getId());
                    ps.setObject(3,item.getVariantSizeId(),Types.BIGINT);

                    try(ResultSet rs = ps.executeQuery()){

                        while(rs.next()){

                            total += rs.getInt("quantity");

                            if(!VariantSelection.matchesSnapshot(
                                    selected.variant,
                                    selected.size,
                                    rs.getString("metal_type"),
                                    rs.getBigDecimal("size_value"),
                                    rs.getString("size_unit"))){

                                c.rollback();
                                return 0;
                            }

                            if(existing == null){
                                existing = rs.getLong("id");
                                lineQuantity = rs.getInt("quantity");
                            }
                        }
                    }
                }

                if(total > 1000 || selected.reserve((int)total) < 0){

                    c.rollback();
                    return -1;
                }

                int rows;

                if(existing == null){

                    try(PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO cart_items" +
                                    "(cart_id,variant_id,variant_size_id,metal_type," +
                                    "size_value,size_unit,quantity) VALUES(?,?,?,?,?,?,?)")){

                        ps.setLong(1,cartId);
                        ps.setLong(2,selected.variant.getId());
                        ps.setObject(3,item.getVariantSizeId(),Types.BIGINT);
                        ps.setString(4,item.getMetalType());
                        ps.setBigDecimal(5,item.getSizeValue());
                        ps.setString(6,item.getSizeUnit());
                        ps.setInt(7,item.getQuantity());

                        rows = ps.executeUpdate();
                    }

                }else{

                    try(PreparedStatement ps = c.prepareStatement(
                            "UPDATE cart_items SET quantity=? WHERE id=? AND cart_id=?")){

                        ps.setInt(1,lineQuantity + item.getQuantity());
                        ps.setLong(2,existing);
                        ps.setLong(3,cartId);

                        rows = ps.executeUpdate();
                    }
                }

                c.commit();

                return rows;

            }catch(SQLException | RuntimeException e){
                c.rollback();
                throw e;
            }

        }catch(SQLException e){
            e.printStackTrace();
            return 0;
        }
    }

    public CartItem getCartItemByIdAndCartId(Long cartItemId,Long cartId){

        try(Connection c = dataSource.getConnection();
            PreparedStatement ps = c.prepareStatement(
                    ITEM_SELECT + " WHERE ci.id=? AND ci.cart_id=?")){

            ps.setLong(1,cartItemId);
            ps.setLong(2,cartId);

            try(ResultSet rs = ps.executeQuery()){
                return rs.next() ? mapItem(rs) : null;
            }

        }catch(SQLException e){
            e.printStackTrace();
            return null;
        }
    }

    public CartItem getMatchingCartItem(Long cartId,CartItem item){

        try(Connection c = dataSource.getConnection();
            PreparedStatement ps = c.prepareStatement(
                    ITEM_SELECT +
                            " WHERE ci.cart_id=? AND ci.variant_id=? " +
                            "AND ci.variant_size_id <=> ? AND ci.metal_type <=> ? " +
                            "AND ci.size_value <=> ? AND ci.size_unit <=> ? " +
                            "ORDER BY ci.id LIMIT 1")){

            ps.setLong(1,cartId);
            ps.setLong(2,item.getVariant().getId());
            ps.setObject(3,item.getVariantSizeId(),Types.BIGINT);
            ps.setString(4,item.getMetalType());
            ps.setBigDecimal(5,item.getSizeValue());
            ps.setString(6,item.getSizeUnit());

            try(ResultSet rs = ps.executeQuery()){
                return rs.next() ? mapItem(rs) : null;
            }

        }catch(SQLException e){
            e.printStackTrace();
            return null;
        }
    }

    public int updateCartItemQuantity(Long cartItemId,Long cartId,int quantity){

        if(quantity < 1 || quantity > 1000)
            return 0;

        try(Connection c = dataSource.getConnection()){

            c.setAutoCommit(false);

            try{

                if(!lockCart(c,cartId)){
                    c.rollback();
                    return 0;
                }

                Long variantId,sizeId;
                String metal,unit;
                java.math.BigDecimal value;

                try(PreparedStatement ps = c.prepareStatement(
                        "SELECT variant_id,variant_size_id,metal_type,size_value,size_unit " +
                                "FROM cart_items WHERE id=? AND cart_id=? FOR UPDATE")){

                    ps.setLong(1,cartItemId);
                    ps.setLong(2,cartId);

                    try(ResultSet rs = ps.executeQuery()){

                        if(!rs.next()){
                            c.rollback();
                            return 0;
                        }

                        variantId = rs.getLong("variant_id");
                        sizeId = rs.getObject("variant_size_id",Long.class);
                        metal = rs.getString("metal_type");
                        value = rs.getBigDecimal("size_value");
                        unit = rs.getString("size_unit");
                    }
                }

                LockedInventory selected = LockedInventory.read(c,variantId,sizeId);

                if(selected == null ||
                        !VariantSelection.matchesSnapshot(
                                selected.variant,selected.size,metal,value,unit)){

                    c.rollback();
                    return 0;
                }

                long total = quantity;

                try(PreparedStatement ps = c.prepareStatement(
                        "SELECT quantity FROM cart_items WHERE cart_id=? " +
                                "AND variant_id=? AND variant_size_id <=> ? " +
                                "AND id<>? FOR UPDATE")){

                    ps.setLong(1,cartId);
                    ps.setLong(2,variantId);
                    ps.setObject(3,sizeId,Types.BIGINT);
                    ps.setLong(4,cartItemId);

                    try(ResultSet rs = ps.executeQuery()){

                        while(rs.next())
                            total += rs.getInt(1);
                    }
                }

                if(total > 1000 || selected.reserve((int)total) < 0){

                    c.rollback();
                    return -1;
                }

                try(PreparedStatement ps = c.prepareStatement(
                        "UPDATE cart_items SET quantity=? WHERE id=? AND cart_id=?")){

                    ps.setInt(1,quantity);
                    ps.setLong(2,cartItemId);
                    ps.setLong(3,cartId);

                    int rows = ps.executeUpdate();

                    c.commit();

                    return rows;
                }

            }catch(SQLException | RuntimeException e){
                c.rollback();
                throw e;
            }

        }catch(SQLException e){
            e.printStackTrace();
            return 0;
        }
    }

    public int removeCartItemByIdAndCartId(Long cartItemId,Long cartId){
        return deleteItems(cartId,cartItemId);
    }

    public int clearCartByCartId(Long cartId){
        return deleteItems(cartId,null);
    }

    private int deleteItems(Long cartId,Long itemId){

        String sql = "DELETE FROM cart_items WHERE cart_id=?" +
                (itemId == null ? "" : " AND id=?");

        try(Connection c = dataSource.getConnection()){

            c.setAutoCommit(false);

            try{

                if(!lockCart(c,cartId)){
                    c.rollback();
                    return 0;
                }

                try(PreparedStatement ps = c.prepareStatement(sql)){

                    ps.setLong(1,cartId);

                    if(itemId != null)
                        ps.setLong(2,itemId);

                    int rows = ps.executeUpdate();

                    c.commit();

                    return rows;
                }

            }catch(SQLException | RuntimeException e){
                c.rollback();
                throw e;
            }

        }catch(SQLException e){
            e.printStackTrace();
            return 0;
        }
    }
}