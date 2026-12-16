package com.example.consistenthashing.service;

public class EmptyRingException extends RuntimeException {
    public EmptyRingException() {
        super("Consistent hash ring has no registered nodes");
    }
}
