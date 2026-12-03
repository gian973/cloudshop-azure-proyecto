package com.example.Ecommerce_Shop.pe.cloudshop.exception;

public class InsufficientStockException extends BusinessException {

    public InsufficientStockException(String productName) {
        super("Stock insuficiente para el producto: " + productName);
    }
}
