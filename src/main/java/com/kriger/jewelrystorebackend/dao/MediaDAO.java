package com.kriger.jewelrystorebackend.dao;

import com.kriger.jewelrystorebackend.models.Media;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Repository
public class MediaDAO {

    private DataSource dataSource;

    public MediaDAO(DataSource dataSource){
        this.dataSource = dataSource;
    }

    public int addMedia(Media media){

        String sql = "INSERT INTO product_media(product_id,url,media_type,is_main,created_at) VALUES(?,?,?,?,NOW())";

        String clearMainSql = "UPDATE product_media SET is_main = false WHERE product_id = ? AND is_main = true";

        try(Connection connection = dataSource.getConnection()){

            connection.setAutoCommit(false);

            try(PreparedStatement ps = connection.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);
                PreparedStatement clearMainPs = connection.prepareStatement(clearMainSql)){

                if(!lockProduct(connection,media.getProductId())){
                    connection.rollback();
                    return 0;
                }

                if(media.isMain()){

                    clearMainPs.setLong(1,media.getProductId());
                    clearMainPs.executeUpdate();
                }

                ps.setLong(1,media.getProductId());
                ps.setString(2,media.getUrl());
                ps.setString(3,media.getMediaType());
                ps.setBoolean(4,media.isMain());

                int rowsAffected = ps.executeUpdate();

                if(rowsAffected != 1){
                    connection.rollback();
                    return 0;
                }

                try(ResultSet rs = ps.getGeneratedKeys()){

                    if(!rs.next()){
                        connection.rollback();
                        return 0;
                    }

                    media.setId(rs.getLong(1));
                }

                connection.commit();

                return rowsAffected;

            }catch(SQLException | RuntimeException e){

                try{
                    connection.rollback();
                }catch(SQLException rollbackException){
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }

        }catch(SQLException e){
            e.printStackTrace();
            return 0;
        }
    }

    public List<Media> getMediaListByProductId(Long productId){

        List<Media> mediaList = new ArrayList<>();

        String sql = "SELECT id,product_id,url,media_type,is_main,created_at FROM product_media WHERE product_id = ?";

        try(Connection connection = dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setLong(1,productId);

            ResultSet rs = ps.executeQuery();

            while(rs.next()){

                Media media = new Media();

                media.setId(rs.getLong("id"));
                media.setProductId(rs.getLong("product_id"));
                media.setUrl(rs.getString("url"));
                media.setMediaType(rs.getString("media_type"));
                media.setMain(rs.getBoolean("is_main"));
                media.setCreatedAt(rs.getTimestamp("created_at"));

                mediaList.add(media);
            }

        }catch(SQLException e){
            e.printStackTrace();
            return null;
        }

        return mediaList;
    }

    public List<Media> getMediaListByProductIds(List<Long> productIds){

        List<Media> mediaList = new ArrayList<>();

        if(productIds.isEmpty())
            return mediaList;

        String placeholders = String.join(",",Collections.nCopies(productIds.size(),"?"));

        String sql = "SELECT id,product_id,url,media_type,is_main,created_at " +
                "FROM product_media WHERE product_id IN (" + placeholders + ")";

        try(Connection connection = dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            for(int i = 0; i < productIds.size(); i++){
                ps.setLong(i+1,productIds.get(i));
            }

            try(ResultSet rs = ps.executeQuery()){

                while(rs.next()){

                    Media media = new Media();

                    media.setId(rs.getLong("id"));
                    media.setProductId(rs.getLong("product_id"));
                    media.setUrl(rs.getString("url"));
                    media.setMediaType(rs.getString("media_type"));
                    media.setMain(rs.getBoolean("is_main"));
                    media.setCreatedAt(rs.getTimestamp("created_at"));

                    mediaList.add(media);
                }
            }

        }catch(SQLException e){
            e.printStackTrace();
            return null;
        }

        return mediaList;
    }

    public Media getMediaById(Long mediaId){

        String sql = "SELECT id,product_id,url,media_type,is_main,created_at FROM product_media WHERE id = ?";

        try(Connection connection = dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setLong(1,mediaId);

            ResultSet rs = ps.executeQuery();

            if(rs.next()){

                Media media = new Media();

                media.setId(rs.getLong("id"));
                media.setProductId(rs.getLong("product_id"));
                media.setUrl(rs.getString("url"));
                media.setMediaType(rs.getString("media_type"));
                media.setMain(rs.getBoolean("is_main"));
                media.setCreatedAt(rs.getTimestamp("created_at"));

                return media;
            }

        }catch(SQLException e){
            e.printStackTrace();
        }

        return null;
    }

    public int removeMediaById(Long id){

        String sql = "DELETE FROM product_media WHERE id = ?";

        try(Connection connection = dataSource.getConnection();
            PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setLong(1,id);

            return ps.executeUpdate();

        }catch(SQLException e){
            e.printStackTrace();
            return 0;
        }
    }

    public int updateMedia(Media media){

        String sql = "UPDATE product_media SET url = ?,media_type = ?,is_main = ? WHERE id = ? AND product_id = ?";

        String clearMainSql = "UPDATE product_media SET is_main = false " +
                "WHERE product_id = ? AND is_main = true AND id <> ?";

        try(Connection connection = this.dataSource.getConnection()){

            connection.setAutoCommit(false);

            try(PreparedStatement ps = connection.prepareStatement(sql);
                PreparedStatement clearMainPs = connection.prepareStatement(clearMainSql)){

                if(!lockProduct(connection,media.getProductId())){
                    connection.rollback();
                    return 0;
                }

                if(media.isMain()){

                    clearMainPs.setLong(1,media.getProductId());
                    clearMainPs.setLong(2,media.getId());

                    clearMainPs.executeUpdate();
                }

                ps.setString(1,media.getUrl());
                ps.setString(2,media.getMediaType());
                ps.setBoolean(3,media.isMain());
                ps.setLong(4,media.getId());
                ps.setLong(5,media.getProductId());

                int rowsAffected = ps.executeUpdate();

                if(rowsAffected != 1){
                    connection.rollback();
                    return 0;
                }

                connection.commit();

                return rowsAffected;

            }catch(SQLException | RuntimeException e){

                try{
                    connection.rollback();
                }catch(SQLException rollbackException){
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }

        }catch(SQLException e){
            System.err.println("Error updating media:");
            e.printStackTrace();
            return 0;
        }
    }

    private boolean lockProduct(Connection connection,Long productId) throws SQLException{

        String sql = "SELECT id FROM products WHERE id = ? FOR UPDATE";

        try(PreparedStatement ps = connection.prepareStatement(sql)){

            ps.setLong(1,productId);

            try(ResultSet rs = ps.executeQuery()){
                return rs.next();
            }
        }
    }
}