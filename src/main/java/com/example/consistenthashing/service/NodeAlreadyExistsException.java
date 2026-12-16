package com.example.consistenthashing.service;

public class NodeAlreadyExistsException extends RuntimeException {
    public NodeAlreadyExistsException(String nodeId) {
        super("Node already exists on ring: " + nodeId);
    }
}
