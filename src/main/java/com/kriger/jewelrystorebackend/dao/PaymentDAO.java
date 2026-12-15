package com.kriger.jewelrystorebackend.dao;

import org.springframework.stereotype.Repository;

import javax.sql.DataSource;

@Repository
public class PaymentDAO {
    private final DataSource dataSource;
    public PaymentDAO(DataSource dataSource){
        this.dataSource = dataSource;
    }
    public Long createPaymentAttempt(Long orderId){

    }
}
