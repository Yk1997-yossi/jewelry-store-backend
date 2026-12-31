package com.kriger.jewelrystorebackend.dao;

import com.kriger.jewelrystorebackend.models.Category;
import com.kriger.jewelrystorebackend.models.Product;
import com.kriger.jewelrystorebackend.models.DiamondType;
import com.kriger.jewelrystorebackend.models.DiamondColor;
import com.kriger.jewelrystorebackend.models.DiamondClarity;
import com.kriger.jewelrystorebackend.models.DiamondShape;
import com.kriger.jewelrystorebackend.models.DiamondCutGrade;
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
public class ProductDAO {

    private final DataSource dataSource;

    static final String SPEC_COLUMNS =
            "p.fixed_diamonds_count,p.diamond_type,p.fixed_diamonds_weight," +
                    "p.center_diamond_weight,p.diamond_shape,p.diamond_color," +
                    "p.diamond_clarity,p.gold_weight_grams,p.diamond_details," +
                    "p.diamond_cut_grade,p.includes_certificate,p.certificate_issuer";

    private static final String PUBLIC_FILTER =
            " AND p.is_active=1 AND p.fixed_diamonds_count IS NOT NULL" +
                    " AND EXISTS (SELECT 1 FROM product_variants v " +
                    "WHERE v.product_id=p.id AND v.is_active=1 AND v.gold_purity IS NOT NULL" +
                    " AND (v.size_unit IS NULL OR EXISTS " +
                    "(SELECT 1 FROM product_variant_sizes sz " +
                    "WHERE sz.variant_id=v.id AND sz.is_active=1)))";

    public ProductDAO(DataSource dataSource){
        this.dataSource = dataSource;
    }

    public List<Product> getAllProducts(){
        return getAllProducts(true);
    }

    public List<Product> getAllProducts(boolean includeInactive){

        List<Product> productList = new ArrayList<>();

        String sql = "SELECT " +
                "p.id,p.category_id,p.base_sku,p.name,p.slug," +
                "p.description,p.seo_title,p.seo_description," +
                "p.is_active," + SPEC_COLUMNS + ",p.created_at,p.updated_at," +
                "c.name AS category_name,c.slug AS category_slug " +
                "FROM products p JOIN categories c ON p.category_id = c.id" +
                " WHERE 1=1" +
                (includeInactive ? "" : PUBLIC_FILTER) +
                " ORDER BY p.id DESC";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ResultSet rs = ps.executeQuery();

            while(rs.next()){

                Category category = new Category();
                category.setId(rs.getLong("category_id"));
                category.setName(rs.getString("category_name"));
                category.setSlug(rs.getString("category_slug"));

                Product product = new Product();
                product.setId(rs.getLong("id"));
                product.setBaseSku(rs.getString("base_sku"));
                product.setName(rs.getString("name"));
                product.setSlug(rs.getString("slug"));
                product.setDescription(rs.getString("description"));
                product.setSeoTitle(rs.getString("seo_title"));
                product.setSeoDescription(rs.getString("seo_description"));
                product.setIsActive(rs.getBoolean("is_active"));

                mapSpecification(rs,product);

                product.setCategory(category);

                if(rs.getTimestamp("created_at") != null)
                    product.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());

                if(rs.getTimestamp("updated_at") != null)
                    product.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());

                productList.add(product);
            }

        }catch(SQLException e){
            System.err.println("Error fetching products from database:");
            e.printStackTrace();
            return null;
        }

        return productList;
    }

    public Product getProductById(Long id){
        return getProductById(id,true);
    }

    public Product getProductById(Long id,boolean includeInactive){
        return findProduct(id,null,includeInactive);
    }

    public Product getProductBySlug(String slug,boolean includeInactive){
        return findProduct(null,slug,includeInactive);
    }

    private Product findProduct(Long id,String slug,boolean includeInactive){

        Product product = null;

        String sql = "SELECT " +
                "p.id AS product_id,p.category_id,p.base_sku," +
                "p.name AS product_name,p.slug AS product_slug," +
                "p.description,p.seo_title,p.seo_description,p.is_active," +
                SPEC_COLUMNS + "," +
                "p.created_at,p.updated_at,c.name AS category_name," +
                "c.slug AS category_slug " +
                "FROM products p JOIN categories c ON p.category_id = c.id " +
                (id == null ? "WHERE p.slug = ?" : "WHERE p.id = ?") +
                (includeInactive ? "" : PUBLIC_FILTER);

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            if(id == null)
                ps.setString(1,slug);
            else
                ps.setLong(1,id);

            ResultSet rs = ps.executeQuery();

            if(rs.next()){

                Category category = new Category();
                category.setId(rs.getLong("category_id"));
                category.setName(rs.getString("category_name"));
                category.setSlug(rs.getString("category_slug"));

                product = new Product();
                product.setId(rs.getLong("product_id"));
                product.setBaseSku(rs.getString("base_sku"));
                product.setName(rs.getString("product_name"));
                product.setSlug(rs.getString("product_slug"));
                product.setDescription(rs.getString("description"));
                product.setSeoTitle(rs.getString("seo_title"));
                product.setSeoDescription(rs.getString("seo_description"));
                product.setIsActive(rs.getBoolean("is_active"));

                mapSpecification(rs,product);

                product.setCategory(category);

                if(rs.getTimestamp("created_at") != null)
                    product.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());

                if(rs.getTimestamp("updated_at") != null)
                    product.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
            }

        }catch(SQLException e){
            System.err.println("Error fetching product by ID:");
            e.printStackTrace();
        }

        return product;
    }

    public boolean isBaseSkuExists(String baseSku){

        String sql = "SELECT id FROM products WHERE base_sku = ?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setString(1,baseSku);
            ResultSet rs = ps.executeQuery();

            return rs.next();

        }catch(SQLException e){
            System.err.println("Error checking product base SKU:");
            e.printStackTrace();
            return false;
        }
    }

    public boolean isSlugExists(String slug){

        String sql = "SELECT id FROM products WHERE slug = ?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setString(1,slug);
            ResultSet rs = ps.executeQuery();

            return rs.next();

        }catch(SQLException e){
            System.err.println("Error checking product slug:");
            e.printStackTrace();
            return false;
        }
    }

    public int addProduct(Product product){

        String sql = "INSERT INTO products(" +
                "category_id,base_sku,name,slug,description,is_active," +
                "fixed_diamonds_count,diamond_type,fixed_diamonds_weight," +
                "center_diamond_weight,diamond_shape,diamond_color," +
                "diamond_clarity,gold_weight_grams,diamond_details," +
                "diamond_cut_grade,includes_certificate,certificate_issuer," +
                "seo_title,seo_description" +
                ") VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(
                    sql,Statement.RETURN_GENERATED_KEYS)){

            ps.setLong(1,product.getCategory().getId());
            ps.setString(2,product.getBaseSku());
            ps.setString(3,product.getName());
            ps.setString(4,product.getSlug());
            ps.setString(5,product.getDescription());
            ps.setBoolean(6,product.getIsActive());

            bindSpecification(ps,7,product);

            ps.setString(19,product.getSeoTitle());
            ps.setString(20,product.getSeoDescription());

            int rowsAffected = ps.executeUpdate();

            if(rowsAffected > 0){
                try(ResultSet rs = ps.getGeneratedKeys()){
                    if(rs.next())
                        product.setId(rs.getLong(1));
                }
            }

            return rowsAffected;

        }catch(SQLException e){
            System.err.println("Error adding product:");
            e.printStackTrace();
            return 0;
        }
    }

    public int removeProductById(Long id){

        String sql = "UPDATE products SET is_active = 0 WHERE id = ?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setLong(1,id);

            return ps.executeUpdate();

        }catch(SQLException e){
            System.err.println("Error deleting product:");
            e.printStackTrace();
            return 0;
        }
    }

    public int updateProduct(Product product){

        String sql = "UPDATE products SET " +
                "category_id=?,base_sku=?,name=?,slug=?,description=?,is_active=?," +
                "fixed_diamonds_count=?,diamond_type=?,fixed_diamonds_weight=?," +
                "center_diamond_weight=?,diamond_shape=?,diamond_color=?," +
                "diamond_clarity=?,gold_weight_grams=?,diamond_details=?," +
                "diamond_cut_grade=?,includes_certificate=?,certificate_issuer=?," +
                "seo_title=?,seo_description=? WHERE id=?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setLong(1,product.getCategory().getId());
            ps.setString(2,product.getBaseSku());
            ps.setString(3,product.getName());
            ps.setString(4,product.getSlug());
            ps.setString(5,product.getDescription());
            ps.setBoolean(6,product.getIsActive());

            bindSpecification(ps,7,product);

            ps.setString(19,product.getSeoTitle());
            ps.setString(20,product.getSeoDescription());
            ps.setLong(21,product.getId());

            return ps.executeUpdate();

        }catch(SQLException e){
            e.printStackTrace();
            return 0;
        }
    }

    static void mapSpecification(ResultSet rs,Product p) throws SQLException{

        p.setFixedDiamondsCount(rs.getObject("fixed_diamonds_count",Integer.class));

        String diamondType = rs.getString("diamond_type");
        if(diamondType != null)
            p.setDiamondType(DiamondType.valueOf(diamondType));

        p.setFixedDiamondsWeight(rs.getBigDecimal("fixed_diamonds_weight"));
        p.setCenterDiamondWeight(rs.getBigDecimal("center_diamond_weight"));

        String diamondShape = rs.getString("diamond_shape");
        if(diamondShape != null)
            p.setDiamondShape(DiamondShape.valueOf(diamondShape));

        String diamondColor = rs.getString("diamond_color");
        if(diamondColor != null)
            p.setDiamondColor(DiamondColor.valueOf(diamondColor));

        String diamondClarity = rs.getString("diamond_clarity");
        if(diamondClarity != null)
            p.setDiamondClarity(DiamondClarity.valueOf(diamondClarity));

        p.setGoldWeightGrams(rs.getBigDecimal("gold_weight_grams"));
        p.setDiamondDetails(rs.getString("diamond_details"));

        String diamondCutGrade = rs.getString("diamond_cut_grade");
        if(diamondCutGrade != null)
            p.setDiamondCutGrade(DiamondCutGrade.valueOf(diamondCutGrade));

        p.setIncludesCertificate(rs.getBoolean("includes_certificate"));
        p.setCertificateIssuer(rs.getString("certificate_issuer"));
    }

    private static void bindSpecification(
            PreparedStatement ps,int index,Product p) throws SQLException{

        ps.setObject(index++,p.getFixedDiamondsCount());
        ps.setString(index++,p.getDiamondType()==null?null:p.getDiamondType().name());
        ps.setBigDecimal(index++,p.getFixedDiamondsWeight());
        ps.setBigDecimal(index++,p.getCenterDiamondWeight());
        ps.setString(index++,p.getDiamondShape()==null?null:p.getDiamondShape().name());
        ps.setString(index++,p.getDiamondColor()==null?null:p.getDiamondColor().name());
        ps.setString(index++,p.getDiamondClarity()==null?null:p.getDiamondClarity().name());
        ps.setBigDecimal(index++,p.getGoldWeightGrams());
        ps.setString(index++,p.getDiamondDetails());
        ps.setString(index++,p.getDiamondCutGrade()==null?null:p.getDiamondCutGrade().name());
        ps.setBoolean(index++,Boolean.TRUE.equals(p.getIncludesCertificate()));
        ps.setString(index,p.getCertificateIssuer());
    }

    public boolean isBaseSkuUsedByAnotherProduct(
            String baseSku,Long id) throws SQLException{

        String sql = "SELECT id FROM products WHERE base_sku = ? AND id <> ?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setString(1,baseSku);
            ps.setLong(2,id);

            try(ResultSet rs = ps.executeQuery()){
                return rs.next();
            }
        }
    }

    public boolean isSlugUsedByAnotherProduct(
            String slug,Long id) throws SQLException{

        String sql = "SELECT id FROM products WHERE slug = ? AND id <> ?";

        try(Connection connection = this.dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setString(1,slug);
            ps.setLong(2,id);

            try(ResultSet rs = ps.executeQuery()){
                return rs.next();
            }
        }
    }
}