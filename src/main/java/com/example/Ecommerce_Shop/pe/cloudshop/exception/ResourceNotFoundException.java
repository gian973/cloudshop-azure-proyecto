package com.example.Ecommerce_Shop.pe.cloudshop.exception;

public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resource, Object identifier) {
        super(resource + " no encontrado: " + identifier);
    }
}
