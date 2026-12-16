package com.example.consistenthashing.service;

import com.example.consistenthashing.config.ConsistentHashProperties;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import org.springframework.stereotype.Service;

@Service
public class ConsistentHashRing {

    private final NavigableMap<Long, String> ring = new TreeMap<>();
    private final Map<String, List<Long>> nodeVirtualHashes = new ConcurrentHashMap<>();
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final int defaultVirtualNodes;

    public ConsistentHashRing(ConsistentHashProperties properties) {
        if (properties.getDefaultVirtualNodes() <= 0) {
            throw new IllegalArgumentException("defaultVirtualNodes must be positive");
        }
        this.defaultVirtualNodes = properties.getDefaultVirtualNodes();
    }

    public NodeInfo addNode(String nodeId, Integer virtualNodes) {
        String normalizedId = validateNodeId(nodeId);
        int vNodes = virtualNodes != null ? virtualNodes : defaultVirtualNodes;
        if (vNodes <= 0) {
            throw new IllegalArgumentException("virtualNodes must be positive");
        }

        lock.writeLock().lock();
        try {
            if (nodeVirtualHashes.containsKey(normalizedId)) {
                throw new NodeAlreadyExistsException(normalizedId);
            }
            List<Long> hashes = new ArrayList<>(vNodes);
            for (int i = 0; i < vNodes; i++) {
                long hash = findAvailableSlot(normalizedId, i);
                ring.put(hash, normalizedId);
                hashes.add(hash);
            }
            nodeVirtualHashes.put(normalizedId, List.copyOf(hashes));
            return new NodeInfo(normalizedId, vNodes);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void removeNode(String nodeId) {
        String normalizedId = validateNodeId(nodeId);
        lock.writeLock().lock();
        try {
            List<Long> hashes = nodeVirtualHashes.remove(normalizedId);
            if (hashes == null) {
                throw new NodeNotFoundException(normalizedId);
            }
            for (Long hash : hashes) {
                ring.remove(hash);
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    public RouteResult route(String key) {
        validateKey(key);
        long keyHash = HashFunctions.hash(key);

        lock.readLock().lock();
        try {
            if (ring.isEmpty()) {
                throw new EmptyRingException();
            }
            Map.Entry<Long, String> entry = ring.ceilingEntry(keyHash);
            if (entry == null) {
                entry = ring.firstEntry();
            }
            return new RouteResult(key, keyHash, entry.getValue());
        } finally {
            lock.readLock().unlock();
        }
    }

    public ReplicaRouteResult routeReplicas(String key, int count) {
        validateKey(key);
        if (count <= 0) {
            throw new IllegalArgumentException("count must be positive");
        }
        long keyHash = HashFunctions.hash(key);

        lock.readLock().lock();
        try {
            if (ring.isEmpty()) {
                throw new EmptyRingException();
            }
            int targetCount = Math.min(count, nodeVirtualHashes.size());
            Set<String> selected = new LinkedHashSet<>(targetCount);

            collectClockwise(ring.tailMap(keyHash, true), selected, targetCount);
            if (selected.size() < targetCount) {
                collectClockwise(ring.headMap(keyHash, false), selected, targetCount);
            }

            return new ReplicaRouteResult(key, keyHash, List.copyOf(selected));
        } finally {
            lock.readLock().unlock();
        }
    }

    public RingSummary getSummary() {
        lock.readLock().lock();
        try {
            List<NodeInfo> nodes = nodeVirtualHashes.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .map(e -> new NodeInfo(e.getKey(), e.getValue().size()))
                    .toList();
            return new RingSummary(nodes.size(), ring.size(), nodes);
        } finally {
            lock.readLock().unlock();
        }
    }

    private void collectClockwise(NavigableMap<Long, String> slice, Set<String> selected, int targetCount) {
        for (String nodeId : slice.values()) {
            selected.add(nodeId);
            if (selected.size() >= targetCount) {
                return;
            }
        }
    }

    private long findAvailableSlot(String nodeId, int virtualIndex) {
        String candidate = nodeId + "#" + virtualIndex;
        long hash = HashFunctions.hash(candidate);
        int salt = 0;
        while (ring.containsKey(hash)) {
            salt++;
            hash = HashFunctions.hash(candidate + ":" + salt);
        }
        return hash;
    }

    private static String validateNodeId(String nodeId) {
        if (nodeId == null || nodeId.isBlank()) {
            throw new IllegalArgumentException("nodeId must not be blank");
        }
        return nodeId.trim();
    }

    private static void validateKey(String key) {
        if (key == null || key.isEmpty()) {
            throw new IllegalArgumentException("key must not be empty");
        }
    }

    public record NodeInfo(String nodeId, int virtualNodes) {
    }

    public record RouteResult(String key, long hash, String nodeId) {
    }

    public record ReplicaRouteResult(String key, long hash, List<String> nodes) {
    }

    public record RingSummary(
            int totalPhysicalNodes,
            int totalVirtualNodes,
            List<NodeInfo> nodes) {
    }
}
