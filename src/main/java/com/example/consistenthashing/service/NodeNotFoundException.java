package com.example.consistenthashing.service;

public class NodeNotFoundException extends RuntimeException {
    public NodeNotFoundException(String nodeId) {
        super("Node not found on ring: " + nodeId);
    }
}
