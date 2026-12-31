package com.kriger.jewelrystorebackend.services;

import com.kriger.jewelrystorebackend.dao.AddressDAO;
import com.kriger.jewelrystorebackend.dao.CustomerDAO;
import com.kriger.jewelrystorebackend.models.Address;
import com.kriger.jewelrystorebackend.models.Customer;
import com.kriger.jewelrystorebackend.responses.AddressListResponse;
import com.kriger.jewelrystorebackend.responses.AddressResponse;
import com.kriger.jewelrystorebackend.responses.BasicResponse;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static com.kriger.jewelrystorebackend.errors.AddressErrors.*;
import static com.kriger.jewelrystorebackend.errors.CustomerErrors.CUSTOMER_NOT_FOUND;

@Service
public class AddressService {

    private final AddressDAO addressDao;
    private final CustomerDAO customerDAO;

    public AddressService(AddressDAO addressDao,CustomerDAO customerDAO){
        this.addressDao = addressDao;
        this.customerDAO = customerDAO;
    }

    public AddressResponse addAddress(String email,Address address){

        Customer customer = this.customerDAO.getCustomerByEmail(email);

        if(customer == null)
            return new AddressResponse(false,CUSTOMER_NOT_FOUND,null);

        if(!isValidAddress(address))
            return new AddressResponse(false,INVALID_ADDRESS,null);

        int rowsAffected = this.addressDao.addAddress(customer.getId(),address);

        if(rowsAffected == 0)
            return new AddressResponse(false,ADDRESS_ADD_FAILED,null);

        return new AddressResponse(true,null,address);
    }

    public AddressListResponse getAllAddresses(String email){

        Customer customer = this.customerDAO.getCustomerByEmail(email);

        if(customer == null)
            return new AddressListResponse(false,CUSTOMER_NOT_FOUND,null);

        List<Address> addressList = this.addressDao.getAllAddressesByCustomerId(customer.getId());

        if(addressList == null)
            return new AddressListResponse(false,ADDRESS_FETCH_FAILED,null);

        return new AddressListResponse(true,null,addressList);
    }

    public AddressResponse getAddressById(String email,Long addressId){

        Customer customer = this.customerDAO.getCustomerByEmail(email);

        if(customer == null)
            return new AddressResponse(false,CUSTOMER_NOT_FOUND,null);

        if(addressId == null || addressId <= 0)
            return new AddressResponse(false,ADDRESS_NOT_FOUND,null);

        Address address = this.addressDao.getAddressByIdAndCustomerId(addressId,customer.getId());

        if(address == null)
            return new AddressResponse(false,ADDRESS_NOT_FOUND,null);

        return new AddressResponse(true,null,address);
    }

    public AddressResponse updateAddress(String email,Address address){

        Customer customer = this.customerDAO.getCustomerByEmail(email);

        if(customer == null)
            return new AddressResponse(false,CUSTOMER_NOT_FOUND,null);

        if(!isValidAddress(address))
            return new AddressResponse(false,INVALID_ADDRESS,null);

        if(address.getId() == null || address.getId() <= 0)
            return new AddressResponse(false,ADDRESS_NOT_FOUND,null);

        Address existingAddress = this.addressDao.getAddressByIdAndCustomerId(address.getId(),customer.getId());

        if(existingAddress == null)
            return new AddressResponse(false,ADDRESS_NOT_FOUND,null);

        int rowsAffected = this.addressDao.updateAddress(customer.getId(),address);

        if(rowsAffected == 0)
            return new AddressResponse(false,ADDRESS_UPDATE_FAILED,null);

        return new AddressResponse(true,null,address);
    }

    public BasicResponse removeAddress(String email,Long addressId){

        Customer customer = this.customerDAO.getCustomerByEmail(email);

        if(customer == null)
            return new BasicResponse(false,CUSTOMER_NOT_FOUND);

        if(addressId == null || addressId <= 0)
            return new BasicResponse(false,ADDRESS_NOT_FOUND);

        Address address = this.addressDao.getAddressByIdAndCustomerId(addressId,customer.getId());

        if(address == null)
            return new BasicResponse(false,ADDRESS_NOT_FOUND);

        int rowsAffected = this.addressDao.removeAddressByIdAndCustomerId(addressId,customer.getId());

        if(rowsAffected == 0)
            return new BasicResponse(false,ADDRESS_DELETE_FAILED);

        return new BasicResponse(true,null);
    }

    private boolean isValidAddress(Address address){

        if(address == null)
            return false;

        if(address.getCity() == null ||
                address.getCity().trim().isEmpty() ||
                address.getCity().trim().length() > 100)
            return false;

        if(address.getStreet() == null ||
                address.getStreet().trim().isEmpty() ||
                address.getStreet().trim().length() > 150)
            return false;

        if(address.getHouseNumber() == null ||
                address.getHouseNumber().trim().isEmpty() ||
                address.getHouseNumber().trim().length() > 20)
            return false;

        if(address.getZipCode() == null ||
                address.getZipCode().trim().isEmpty() ||
                address.getZipCode().trim().length() > 20)
            return false;

        if(address.getApartment() != null &&
                address.getApartment().trim().length() > 20)
            return false;

        if(address.getDeliveryNotes() != null &&
                address.getDeliveryNotes().getBytes(StandardCharsets.UTF_8).length > 65535)
            return false;

        address.setCity(address.getCity().trim());
        address.setStreet(address.getStreet().trim());
        address.setHouseNumber(address.getHouseNumber().trim());
        address.setZipCode(address.getZipCode().trim());

        if(address.getApartment() != null)
            address.setApartment(address.getApartment().trim());

        return true;
    }
}