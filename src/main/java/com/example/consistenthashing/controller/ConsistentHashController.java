package com.example.consistenthashing.controller;

import com.example.consistenthashing.service.ConsistentHashRing;
import com.example.consistenthashing.service.ConsistentHashRing.NodeInfo;
import com.example.consistenthashing.service.ConsistentHashRing.ReplicaRouteResult;
import com.example.consistenthashing.service.ConsistentHashRing.RingSummary;
import com.example.consistenthashing.service.ConsistentHashRing.RouteResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ConsistentHashController {

    private final ConsistentHashRing ring;

    @PostMapping("/nodes")
    @ResponseStatus(HttpStatus.CREATED)
    public NodeInfo addNode(@RequestBody AddNodeRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request body must not be null");
        }
        return ring.addNode(request.nodeId(), request.virtualNodes());
    }

    @DeleteMapping("/nodes/{nodeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeNode(@PathVariable String nodeId) {
        ring.removeNode(nodeId);
    }

    @GetMapping("/nodes")
    public RingSummary getNodes() {
        return ring.getSummary();
    }

    @GetMapping("/route")
    public RouteResult routeKey(@RequestParam String key) {
        return ring.route(key);
    }

    @GetMapping("/route/replicas")
    public ReplicaRouteResult routeReplicas(
            @RequestParam String key,
            @RequestParam(defaultValue = "2") int count) {
        return ring.routeReplicas(key, count);
    }

    @PostMapping("/route/batch")
    public BatchRouteResponse routeBatch(@RequestBody BatchRouteRequest request) {
        if (request == null || request.keys() == null || request.keys().isEmpty()) {
            throw new IllegalArgumentException("keys must not be empty");
        }
        List<RouteResult> results = request.keys().stream()
                .map(ring::route)
                .toList();
        return new BatchRouteResponse(results);
    }

    public record AddNodeRequest(String nodeId, Integer virtualNodes) {
    }

    public record BatchRouteRequest(List<String> keys) {
    }

    public record BatchRouteResponse(List<RouteResult> routes) {
    }
}
