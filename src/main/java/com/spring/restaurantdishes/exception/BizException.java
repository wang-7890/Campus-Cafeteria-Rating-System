package com.spring.restaurantdishes.exception;

public class BizException extends RuntimeException {
    private final int code;

    public BizException(String message,int code) {
        super(message);
        this.code = code;
    }
    public int getCode(){
        return code;
    }
}
