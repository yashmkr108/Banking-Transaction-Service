package com.yash.banking_transaction_service.exceptions.user;

public class UserAlreadyExists extends RuntimeException{
    public UserAlreadyExists(){
        super("User already exists");
    }
}
